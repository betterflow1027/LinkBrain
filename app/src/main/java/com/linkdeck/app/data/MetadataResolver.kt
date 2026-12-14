package com.linkdeck.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit

/**
 * 폰에서 직접 HTTP 로 리다이렉트를 따라가 최종 주소 / 제목 / 설명을 뽑는다.
 * share.google, search.app 처럼 제목이 비어 있는 짧은 링크를 채우는 데 쓰인다.
 *
 * 빠르게 답을 얻는 순서:
 *  1) 유튜브·X 는 oEmbed JSON 한 번(수백 바이트)으로 제목을 받는다.
 *  2) 그 밖에는 HTML 을 `</head>` 까지만 읽어 og:title 을 뽑는다(본문 수백 KB 를 받지 않는다).
 *  3) 네이버 블로그 PC 주소는 모바일 주소로 바꿔 읽는다(PC 주소는 제목 없는 껍데기다).
 *  4) Threads 는 일반 브라우저 UA 로는 "Threads" 껍데기만 오므로, Meta 링크 미리보기
 *     크롤러(`facebookexternalhit`) UA 로 글 주소를 한 번 더 읽어 본문·글쓴이·og:image 를 받는다(1.8.2).
 *  5) Threads `/share/...` 공유 주소는 글쓴이·글 번호가 없어 크롤러가 리다이렉트를 따라가 준 뒤에야
 *     글 주소를 알 수 있다. 크롤러도 막히면(429) 실제 브라우저(WebView)로 한 번 더 따라간다(1.8.4).
 *  6) 인스타그램도 같은 이유로 크롤러 UA 로 읽는다. 일반 UA 에게는 빈 껍데기만 오고,
 *     크롤러에게는 og:title(본문)·og:url(게시물 주소)·og:image 가 온다(1.8.7).
 *  7) 로그인 벽·차단/오류 화면에 튕기면(1.8.8) 벽이 쿼리에 담아 보낸 실제 목적지
 *     (`url`·`continue`·`redirect_uri` …)를 꺼내 그 주소로 브라우저를 연다. 그래도 안 되면
 *     로그인 주소 대신 목적지 주소만 남기고 제목은 비운다.
 * 사이트별 규칙은 [MetadataHeuristics] 에 있어 JVM 테스트로 확인한다.
 */
class MetadataResolver(context: Context) {

    data class Metadata(
        val title: String,
        val description: String,
        val finalUrl: String,
        val reachable: Boolean,
        /** 제목을 oEmbed 로 받았는지(HTML 을 읽지 않았다) */
        val viaOEmbed: Boolean = false,
        /** og:image·twitter:image 또는 유튜브 썸네일 주소. 못 찾으면 빈 문자열. */
        val imageUrl: String = "",
    )

    private class HtmlPage(val finalUrl: String, val doc: Document, val head: String = "")

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .cache(Cache(File(context.cacheDir, "linkdeck-http"), 8L * 1024 * 1024))
        .build()

    private val webBrowser = WebViewResolver(context)

    suspend fun resolve(url: String): Metadata? = withContext(Dispatchers.IO) {
        val normalized = UrlUtils.normalize(url)

        // 1) oEmbed: 유튜브·X 는 HTML 보다 훨씬 작고 정확하다.
        MetadataHeuristics.oEmbed(normalized)?.let { request ->
            fetchOEmbed(request, normalized)?.let { return@withContext it }
            // oEmbed 가 빈 본문·미디어만 준 경우: fxtwitter JSON 으로 한 번 더.
            if (request.kind == MetadataHeuristics.OEmbedKind.X) {
                fetchFxTwitter(normalized)?.let { return@withContext it }
            }
        }

        // 2) Threads: `/@글쓴이/post/번호` 는 바로, `/share/...` 공유 주소는 크롤러가 리다이렉트를
        //    따라가 준 뒤에야 글 주소를 알 수 있다. 둘 다 크롤러 UA 로 먼저 읽어 본다(1.8.2·1.8.4).
        if (MetadataHeuristics.isThreadsShareUrl(normalized)) {
            resolveThreads(normalized)?.let { return@withContext it }
            // 크롤러에게도 429(요청 제한)·껍데기만 오면 실제 브라우저로 글 주소까지 따라간다.
            resolveThreadsViaBrowser(normalized)?.let { return@withContext it }
            // 여기서 풀리지 않았으면 아래 일반 경로도 같은 이유로 막힌다. 한 번 더 두드리지 않고 끝낸다.
            return@withContext null
        }
        MetadataHeuristics.threadsCanonicalUrl(normalized).takeIf { it.isNotBlank() }?.let { threadsUrl ->
            resolveThreads(threadsUrl)?.let { return@withContext it }
        }

        // 2-2) Instagram(1.8.7): 일반 브라우저 UA 에게는 `<title>Instagram</title>` 빈 껍데기만 오고,
        //      Meta 크롤러 UA 에게는 og:title(본문)·og:url(게시물 주소)·og:image 가 온다.
        //      `/share/...` 공유 주소도 크롤러가 리다이렉트를 따라가 주고 og:url 에 게시물 주소를 담아 준다.
        //      크롤러가 막히면 아래 일반 경로로 내려가 WebView 폴백을 그대로 쓴다.
        if (MetadataHeuristics.isInstagramHost(UrlUtils.domainOf(normalized))) {
            resolveInstagram(normalized)?.let { return@withContext it }
        }

        // 3) HTML 앞부분만 읽는다. 네이버 블로그는 모바일 주소로 바꿔서.
        val fetchUrl = MetadataHeuristics.fetchUrlFor(normalized)
        val page = fetchHtml(fetchUrl)

        // 3-1) Threads: 일반 UA 로는 <title>Threads</title> 껍데기라 본문·og:image 가 비어 있다.
        //      share.google 같은 짧은 주소가 threads.com 으로 풀렸으면 크롤러 UA 로 다시 읽는다(1.8.2).
        val threadsUrl = MetadataHeuristics.threadsCanonicalUrl(page?.finalUrl.orEmpty())
        if (threadsUrl.isNotBlank()) {
            resolveThreads(threadsUrl)?.let { return@withContext it }
        }

        val htmlTitle = page?.let { titleOf(it.doc, it.finalUrl, normalized) }.orEmpty()

        // 4) 로그인 벽에 튕겼으면 벽이 쿼리에 담아 보낸 실제 목적지를 꺼낸다(1.8.8).
        //    `naver.me/…` → 스마트스토어 → `nid.naver.com/nidlogin.login?url=…` 같은 사슬이 그렇다.
        val restoredTarget = MetadataHeuristics.destinationUrl(page?.finalUrl.orEmpty())

        // 5) 짧은 주소·자바스크립트 전용 페이지·로그인 벽/오류 화면은 실제 브라우저로 한 번 더 열어 본다.
        //    목적지를 복원했으면 로그인 화면 대신 그 목적지로 연다.
        if (
            page == null ||
            MetadataHeuristics.needsBrowser(normalized, page.finalUrl, htmlTitle) ||
            restoredTarget != null
        ) {
            resolveWithBrowser(
                url = restoredTarget ?: normalized,
                fallbackDescription = page?.let { descriptionOf(it.doc) }.orEmpty(),
            )?.let {
                return@withContext it
            }
            // 브라우저로도 목적지를 열지 못했어도 로그인 주소·가짜 제목은 남기지 않는다.
            // 실제 목적지 주소만 남기고 제목은 비워 둔다.
            if (restoredTarget != null) {
                return@withContext Metadata("", "", restoredTarget, reachable = true)
            }
        }

        if (page == null) return@withContext Metadata("", "", fetchUrl, false)
        Metadata(
            title = htmlTitle,
            description = descriptionOf(page.doc),
            finalUrl = page.finalUrl,
            reachable = true,
            imageUrl = imageOf(page.doc, page.finalUrl, normalized),
        )
    }

    /**
     * Threads 글을 Meta 의 링크 미리보기 크롤러 UA 로 읽는다(1.8.2).
     *
     * `threads.com` 은 일반 브라우저 UA 에게 `<title>Threads</title>` 껍데기와 빈 og 태그를 주지만,
     * `facebookexternalhit/1.1` 에게는 `<title>` 에 글 전체 본문, `og:title` 에 글쓴이,
     * `og:image` 에 실제 글 이미지를 담아 준다. Threads 가 자기 글을 링크 미리보기로 보여 줄 때
     * 쓰는 경로와 같은 것이라 따로 키나 로그인이 필요 없다.
     *
     * 1.8.4: `/share/...` 공유 주소도 받는다. 크롤러가 리다이렉트를 따라 `/@글쓴이/post/번호` 로
     * 넘어가면 [Metadata.finalUrl] 에 그 **짧은 글 주소**를 담아, 저장된 `url` 이 글 주소로 바뀌고
     * 같은 글을 두 번 넣어도 한 줄로 합쳐지게 한다.
     *
     * OkHttp 디스크 캐시가 껍데기 응답을 다시 주지 않도록 이 요청만 네트워크로 강제한다.
     */
    private fun resolveThreads(threadsUrl: String): Metadata? {
        val page = fetchHtml(threadsUrl, META_CRAWLER_UA, forceNetwork = true) ?: return null
        val data = MetadataHeuristics.parseThreadsHtml(page.head, page.finalUrl) ?: return null
        val canonical = MetadataHeuristics.threadsCanonicalUrl(page.finalUrl)
            .ifBlank { MetadataHeuristics.threadsCanonicalUrl(threadsUrl) }
            .ifBlank { page.finalUrl }
        return Metadata(
            title = data.title.take(300),
            description = data.description.take(500),
            finalUrl = canonical,
            reachable = true,
            viaOEmbed = false,
            imageUrl = data.imageUrl,
        )
    }

    /**
     * 인스타그램 게시물·릴스·공유 주소를 Meta 의 링크 미리보기 크롤러 UA 로 읽는다(1.8.7).
     *
     * `instagram.com` 은 일반 브라우저 UA 에게 자바스크립트로 그리는 빈 껍데기만 주지만,
     * `facebookexternalhit/1.1` 에게는 `og:title`·`og:description`·`og:image`·`og:url` 을 담아 준다.
     * `/share/BAkJ3NgEym` 같은 공유 주소는 크롤러가 리다이렉트를 따라가고, `og:url` 에 글쓴이가 붙은
     * 실제 게시물 주소(`instagram.com/youtubejocoding/reel/DgzsFBqOtEP/`)가 들어온다. 그 주소를
     * [Metadata.finalUrl] 로 돌려주면 저장된 `url` 이 게시물 주소로 바뀌어 같은 게시물이 한 줄로 합쳐진다.
     *
     * OkHttp 디스크 캐시가 일반 UA 로 받아 둔 껍데기를 다시 주지 않도록 이 요청만 네트워크로 강제한다.
     */
    private fun resolveInstagram(url: String): Metadata? {
        val page = fetchHtml(url, META_CRAWLER_UA, forceNetwork = true) ?: return null
        val data = MetadataHeuristics.parseInstagramHtml(page.head, page.finalUrl) ?: return null
        return Metadata(
            title = data.title.take(300),
            description = data.description.take(500),
            finalUrl = data.canonicalUrl.ifBlank { page.finalUrl },
            reachable = true,
            viaOEmbed = false,
            imageUrl = data.imageUrl,
        )
    }

    /**
     * Threads `/share/...` 공유 주소를 실제 브라우저(WebView)로 열어, 리다이렉트가 끝난 주소에서
     * 글쓴이·글 번호를 얻는다(1.8.4). Threads 가 크롤러에게도 429 를 돌려줄 때만 쓰는 마지막 수단이다.
     *
     * 글 주소를 얻으면 그 주소로 크롤러 UA 를 한 번 더 보내 본문·og:image 를 받고,
     * 그것도 막히면 브라우저가 읽은 제목·이미지로라도 채운다(빈 카드보다 낫다).
     */
    private suspend fun resolveThreadsViaBrowser(shareUrl: String): Metadata? {
        val web = webBrowser.resolve(shareUrl) ?: return null
        val canonical = MetadataHeuristics.threadsCanonicalUrl(web.finalUrl)
        if (canonical.isBlank()) return null
        resolveThreads(canonical)?.let { return it }
        val title = web.title.trim()
        if (title.isEmpty() || MetadataHeuristics.isPlaceholderTitle(title, canonical)) return null
        return Metadata(
            title = title.take(300),
            description = web.description.take(500),
            finalUrl = canonical,
            reachable = true,
            viaOEmbed = false,
            imageUrl = web.imageUrl,
        )
    }

    /**
     * 오프스크린 WebView 로 최종 주소·제목을 읽는다. 쓸 만한 제목이 없으면 null.
     *
     * 1.8.8: 브라우저에서도 로그인 벽으로 튕겼으면 쿼리에서 실제 목적지를 꺼내, 로그인 주소 대신
     * 그 주소를 [Metadata.finalUrl] 로 삼고 제목은 비운다(가짜 제목을 저장하지 않는다).
     */
    private suspend fun resolveWithBrowser(url: String, fallbackDescription: String): Metadata? {
        val web = webBrowser.resolve(url) ?: return null
        val restored = MetadataHeuristics.destinationUrl(web.finalUrl)
        val finalUrl = restored ?: web.finalUrl
        val title = web.title.trim()
        val usableTitle = title.isNotEmpty() && !MetadataHeuristics.isPlaceholderTitle(title, finalUrl)
        // 제목도 목적지도 쓸 만한 것이 없으면 이번 시도는 실패로 돌린다.
        if (!usableTitle && restored == null) return null
        return Metadata(
            title = if (usableTitle) title.take(300) else "",
            description = if (usableTitle) {
                web.description.ifBlank { fallbackDescription }.take(500)
            } else {
                // 로그인 화면의 설명은 목적지와 상관없다.
                fallbackDescription.take(500)
            },
            finalUrl = finalUrl,
            reachable = true,
            viaOEmbed = false,
            imageUrl = web.imageUrl.ifBlank {
                MetadataHeuristics.offlineThumbnail(url, finalUrl)
            },
        )
    }

    // ------------------------------------------------------------ X fxtwitter

    /**
     * publish.twitter.com oEmbed 가 실패했을 때 쓰는 fxtwitter JSON.
     * 트윗 본문·글쓴이 아이디·사진/영상 썸네일을 돌려준다.
     */
    private fun fetchFxTwitter(url: String): Metadata? {
        val endpoint = MetadataHeuristics.fxTwitterEndpoint(url) ?: return null
        val request = try {
            Request.Builder()
                .url(endpoint)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build()
        } catch (t: Throwable) {
            return null
        }
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                val data = MetadataHeuristics.parseFxTwitter(body) ?: return null
                Metadata(
                    title = data.title,
                    description = data.description,
                    finalUrl = url,
                    reachable = true,
                    viaOEmbed = true,
                    imageUrl = data.imageUrl,
                )
            }
        } catch (t: Throwable) {
            null
        }
    }

    // ------------------------------------------------------------ oEmbed

    private fun fetchOEmbed(request: MetadataHeuristics.OEmbedRequest, originalUrl: String): Metadata? {
        val httpRequest = try {
            Request.Builder()
                .url(request.endpoint)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build()
        } catch (t: Throwable) {
            return null
        }
        return try {
            client.newCall(httpRequest).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                val parsed = MetadataHeuristics.parseOEmbed(body, request.kind) ?: return null
                // 유튜브는 oEmbed 의 thumbnail_url 을 쓰고, 없으면 기본 썸네일 주소로 채운다.
                val image = parsed.imageUrl.ifBlank { MetadataHeuristics.youtubeThumbnail(originalUrl) }
                Metadata(
                    title = parsed.title,
                    description = parsed.description,
                    finalUrl = originalUrl,
                    reachable = true,
                    viaOEmbed = true,
                    imageUrl = image,
                )
            }
        } catch (t: Throwable) {
            null
        }
    }

    // ------------------------------------------------------------ HTML

    private fun fetchHtml(
        url: String,
        userAgent: String = USER_AGENT,
        forceNetwork: Boolean = false,
    ): HtmlPage? {
        val request = try {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
            if (forceNetwork) builder.cacheControl(okhttp3.CacheControl.FORCE_NETWORK)
            builder
                .header(
                    "Accept",
                    "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                )
                .header("Accept-Language", "ko-KR,ko;q=0.9,en-US;q=0.8,en;q=0.7")
                .build()
        } catch (t: Throwable) {
            return null
        }

        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val finalUrl = response.request.url.toString()
                val body = response.body ?: return null
                val mime = body.contentType()?.toString().orEmpty()
                if (mime.isNotEmpty() && !mime.contains("html", ignoreCase = true)) {
                    return HtmlPage(finalUrl, Document.createShell(finalUrl))
                }
                if (body.contentLength() == 0L) return HtmlPage(finalUrl, Document.createShell(finalUrl))
                val bytes = readHead(body.byteStream(), MAX_HEAD_BYTES)
                if (bytes.isEmpty()) return HtmlPage(finalUrl, Document.createShell(finalUrl))
                // 문자셋은 jsoup 이 <meta charset>·BOM 을 보고 고른다(예전 EUC-KR 블로그 대비).
                val doc = Jsoup.parse(ByteArrayInputStream(bytes), null, finalUrl)
                // Threads head 는 항상 UTF-8 이라 원문 그대로 넘겨도 된다(다른 사이트에서는 쓰지 않음).
                HtmlPage(finalUrl, doc, String(bytes, Charsets.UTF_8))
            }
        } catch (t: Throwable) {
            null
        }
    }

    /** 스트림을 `</head>` 가 끝나는 지점(또는 [max] 바이트)까지만 읽는다. */
    private fun readHead(stream: InputStream, max: Int): ByteArray {
        val buffer = ByteArray(max)
        var total = 0
        while (total < max) {
            val read = try {
                stream.read(buffer, total, minOf(16 * 1024, max - total))
            } catch (t: Throwable) {
                break
            }
            if (read <= 0) break
            total += read
            val scanFrom = maxOf(0, total - read - 8)
            val end = MetadataHeuristics.findHeadEnd(buffer, scanFrom, total)
            if (end > 0) return buffer.copyOf(end)
        }
        return buffer.copyOf(total)
    }

    private fun titleOf(doc: Document, finalUrl: String, originalUrl: String): String {
        val host = UrlUtils.domainOf(finalUrl)
        val og = doc.selectFirst("meta[property=og:title]")?.attr("content")
        val twitter = doc.selectFirst("meta[name=twitter:title]")?.attr("content")
        val documentTitle = doc.title()
        val candidates = if (MetadataHeuristics.isXHost(host)) {
            // X 는 og:title 이 "이름 (@아이디) on X" 라서 트윗 본문을 먼저 찾는다.
            listOf(MetadataHeuristics.xTextFromDocumentTitle(documentTitle), og, twitter, documentTitle)
        } else {
            listOf(og, twitter, documentTitle)
        }
        return candidates
            .mapNotNull { it?.trim() }
            .firstOrNull {
                it.isNotEmpty() &&
                    !MetadataHeuristics.isPlaceholderTitle(it, finalUrl) &&
                    !MetadataHeuristics.isUrlLike(it)
            }
            .orEmpty()
            .clean()
            .take(300)
    }

    /**
     * 대표 이미지: 유튜브는 영상 썸네일이 가장 정확해서 먼저 쓰고,
     * 그 밖에는 og:image → twitter:image → link[rel=image_src] 순으로 고른다.
     */
    private fun imageOf(doc: Document, finalUrl: String, originalUrl: String): String {
        MetadataHeuristics.youtubeThumbnail(finalUrl).takeIf { it.isNotBlank() }?.let { return it }
        val candidates = listOf(
            doc.selectFirst("meta[property=og:image:secure_url]")?.attr("content"),
            doc.selectFirst("meta[property=og:image]")?.attr("content"),
            doc.selectFirst("meta[name=twitter:image]")?.attr("content"),
            doc.selectFirst("meta[name=twitter:image:src]")?.attr("content"),
            doc.selectFirst("link[rel=image_src]")?.attr("href"),
        ).filter { !it.isNullOrBlank() }
        val picked = MetadataHeuristics.pickImageUrl(candidates, finalUrl)
        if (picked.isNotBlank()) return picked
        // jsoup 이 못 집은 태그(깨진 head)는 정규식으로 한 번 더 훑는다.
        return MetadataHeuristics.extractImageUrl(doc.head().html(), finalUrl)
            .ifBlank { MetadataHeuristics.youtubeThumbnail(originalUrl) }
    }

    private fun descriptionOf(doc: Document): String {
        val og = doc.selectFirst("meta[property=og:description]")?.attr("content")
        val meta = doc.selectFirst("meta[name=description]")?.attr("content")
        val twitter = doc.selectFirst("meta[name=twitter:description]")?.attr("content")
        return sequenceOf(og, meta, twitter)
            .mapNotNull { it?.trim() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
            .clean()
            .take(500)
    }

    private fun String.clean(): String = this
        .replace(Regex("\\s+"), " ")
        .replace("\u200b", "")
        .replace("\u00a0", " ")
        .trim()

    companion object {
        /** head 를 찾을 때 읽는 최대 바이트. 넘으면 그만큼만 파싱한다. */
        private const val MAX_HEAD_BYTES = 192 * 1024

        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/126.0.0.0 Mobile Safari/537.36"

        /** Meta(페이스북·인스타그램·Threads)의 링크 미리보기 크롤러. 이 UA 에게만 og 태그가 온다. */
        private const val META_CRAWLER_UA = "facebookexternalhit/1.1"
    }
}
