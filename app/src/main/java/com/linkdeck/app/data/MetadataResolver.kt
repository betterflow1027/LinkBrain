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

    private class HtmlPage(val finalUrl: String, val doc: Document)

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .cache(Cache(File(context.cacheDir, "linkdeck-http"), 8L * 1024 * 1024))
        .build()

    suspend fun resolve(url: String): Metadata? = withContext(Dispatchers.IO) {
        val normalized = UrlUtils.normalize(url)

        // 1) oEmbed: 유튜브·X 는 HTML 보다 훨씬 작고 정확하다.
        MetadataHeuristics.oEmbed(normalized)?.let { request ->
            fetchOEmbed(request, normalized)?.let { return@withContext it }
        }

        // 2) HTML 앞부분만 읽는다. 네이버 블로그는 모바일 주소로 바꿔서.
        val fetchUrl = MetadataHeuristics.fetchUrlFor(normalized)
        val page = fetchHtml(fetchUrl)
            ?: return@withContext Metadata("", "", fetchUrl, false)

        val title = titleOf(page.doc, page.finalUrl, normalized)
        val description = descriptionOf(page.doc)
        val image = imageOf(page.doc, page.finalUrl, normalized)
        Metadata(title, description, page.finalUrl, true, imageUrl = image)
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

    private fun fetchHtml(url: String): HtmlPage? {
        val request = try {
            Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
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
                HtmlPage(finalUrl, doc)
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
    }
}
