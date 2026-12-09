package com.linkdeck.app.data

import java.net.URLEncoder

/**
 * 제목·설명을 뽑을 때 쓰는 판단 로직만 모아 둔 곳.
 *
 * 네트워크도 안드로이드도 쓰지 않는다. 그래서 [MetadataResolver] 가 실제로 요청을 보내기 전에
 * "무엇을 물어볼지", "받은 제목이 진짜 제목인지" 를 폰 없이 JVM 테스트로 확인할 수 있다.
 */
object MetadataHeuristics {

    enum class OEmbedKind { YOUTUBE, X }

    /** oEmbed 로 물어볼 주소. 짧은 JSON 한 번이면 제목이 나와서 HTML 을 통째로 읽는 것보다 훨씬 빠르다. */
    data class OEmbedRequest(val kind: OEmbedKind, val endpoint: String)

    /**
     * 이런 제목은 페이지가 준 진짜 제목이 아니라 껍데기(로그인·차단·리다이렉트)다.
     * 껍데기를 제목으로 저장하면 나중에 진짜 제목을 받아도 남아 있으므로 걸러 낸다.
     */
    private val PLACEHOLDER_TITLES = setOf(
        "google", "google 검색", "redirecting", "redirecting…", "redirecting...",
        "just a moment...", "just a moment", "attention required! | cloudflare",
        "access denied", "403 forbidden", "404 not found", "page not found", "not found",
        "잠시만 기다려 주세요...", "잠시만 기다려 주세요", "잠시만요", "잠시 후 다시 시도해 주세요",
        "페이지를 찾을 수 없습니다", "접근이 제한되었습니다",
        "share.google", "before you continue", "before you continue to google", "bot verification",
        "robot check", "verify you are human", "are you a robot?", "captcha",
        "enable javascript", "javascript is disabled", "enable javascript and cookies to continue",
        "cloudflare", "service unavailable", "500 internal server error",
        "youtube", "네이버 블로그", "naver blog", "x", "twitter", "x (twitter)",
        "instagram", "인스타그램", "threads", "로그인", "login", "sign in", "signin",
        "카카오톡", "kakaotalk",
    )

    /** 제목 자리에 딸려 오는 대화 표시. */
    private val CHAT_MARKERS = listOf(
        "카카오톡", "kakaotalk", "카톡", "님과의 대화", "님과 카카오톡", "대화 내용",
        "대화를 공유", "메시지를 공유", "보낸 메시지",
    )

    /** 리다이렉트만 하는 짧은 주소. 최종 주소가 여기 그대로 남으면 저장해도 쓸모가 없다. */
    private val REDIRECT_WRAPPER_HOSTS = setOf(
        "share.google", "search.app", "t.co", "l.instagram.com", "l.facebook.com",
        "bit.ly", "bitly.com", "tinyurl.com", "goo.gl", "lnk.to", "link.naver.com",
    )

    private val X_HOSTS = setOf("x.com", "twitter.com", "mobile.twitter.com", "www.twitter.com")

    // ------------------------------------------------------------ 제목 판정

    /** 페이지가 준 제목이 껍데기인지. [baseUrl] 은 최종 주소. */
    fun isPlaceholderTitle(title: String, baseUrl: String): Boolean {
        val t = title.trim().lowercase()
        if (t.isEmpty()) return true
        if (t in PLACEHOLDER_TITLES) return true
        val host = UrlUtils.domainOf(baseUrl)
        if (host.isNotEmpty() && (t == host || t == "www.$host")) return true
        if (t.length <= 2) return true
        if (t.contains("just a moment")) return true
        if (t.contains("access denied")) return true
        if (t.contains("로그인이 필요")) return true
        if (t.contains("enable javascript")) return true
        // "Instagram" · "Instagram • ..." 같은 로그인 껍데기
        if (t.startsWith("instagram") && t.length < 40) return true
        if (t.endsWith("• instagram") || t.endsWith("- instagram")) return true
        return false
    }

    /** 제목 자리에 주소가 그대로 들어온 경우. */
    fun isUrlLike(title: String): Boolean {
        val t = title.trim()
        if (t.startsWith("http://", ignoreCase = true) || t.startsWith("https://", ignoreCase = true)) return true
        if (t.length > 120) return false
        return t.matches(Regex("""^(?:www\.)?[a-z0-9-]+(?:\.[a-z0-9-]+)+/?$""", RegexOption.IGNORE_CASE))
    }

    /** 제목이 대화 본문·메모처럼 생겼는지(웹페이지 제목이 아님). */
    fun isChatterLike(title: String): Boolean {
        val t = title.trim()
        if (t.isEmpty()) return false
        if (t.contains('\n') || t.contains('\r')) return true
        val low = t.lowercase()
        if (CHAT_MARKERS.any { low.contains(it) }) return true
        if (t.count { it == '…' } >= 2) return true
        return false
    }

    /**
     * 지금 저장된 제목을 새로 받은 제목으로 바꿀지.
     *
     * - 아직 웹에서 한 번도 받지 않은 링크(`fetchedAt == 0`)는 저장된 제목이 대화 글·임시값이므로 바꾼다.
     * - 저장된 제목이 비었거나 껍데기·주소·대화 글이면 바꾼다.
     * - 그 밖에 이미 웹에서 받아 둔 제목은 그대로 둔다(사용자가 보던 제목이 갑자기 바뀌지 않게).
     */
    fun shouldReplaceTitle(
        existing: String,
        fetchedAt: Long,
        metadataTitle: String,
        finalUrl: String,
    ): Boolean {
        val fetched = metadataTitle.trim()
        if (fetched.isEmpty()) return false
        if (isPlaceholderTitle(fetched, finalUrl) || isUrlLike(fetched)) return false
        val current = existing.trim()
        if (current.isEmpty()) return true
        if (fetchedAt == 0L) return true
        if (isPlaceholderTitle(current, finalUrl) || isUrlLike(current)) return true
        if (isChatterLike(current)) return true
        return false
    }

    // ------------------------------------------------------------ 사이트별 처리

    /**
     * 네이버 블로그 PC 주소(`blog.naver.com/...)` 는 제목 없는 껍데기 HTML 만 돌려준다.
     * 같은 글의 모바일 주소(`m.blog.naver.com/...`)에는 og:title 이 들어 있으므로 바꿔서 읽는다.
     */
    fun fetchUrlFor(url: String): String {
        val host = UrlUtils.domainOf(url)
        if (host == "m.blog.naver.com") return url
        if (host != "blog.naver.com") return url
        val rest = url.substringAfter("://", "")
        val path = rest.substringAfter('/', "").substringBefore('?').substringBefore('#').trimEnd('/')
        val segments = path.split('/').filter { it.isNotBlank() }
        val isPostView = segments.firstOrNull()?.equals("PostView.naver", ignoreCase = true) == true

        if (isPostView || segments.isEmpty()) {
            val blogId = queryParam(url, "blogId")
            val logNo = queryParam(url, "logNo")
            if (!blogId.isNullOrBlank()) {
                val query = StringBuilder("blogId=").append(blogId)
                if (!logNo.isNullOrBlank()) query.append("&logNo=").append(logNo)
                return "https://m.blog.naver.com/PostView.naver?$query"
            }
            if (segments.isEmpty()) return url
        }
        if (segments.size >= 2 && segments[1].isNotEmpty() && segments[1].all { it.isDigit() }) {
            return "https://m.blog.naver.com/${segments[0]}/${segments[1]}"
        }
        if (segments.size == 1) return "https://m.blog.naver.com/${segments[0]}"
        return url
    }

    /**
     * X(트위터) 호스트인지.
     */
    fun isXHost(host: String): Boolean = host.lowercase().removePrefix("www.") in X_HOSTS

    /** 제목을 oEmbed 로 먼저 물어볼 주소. 대상이 아니면 null. */
    fun oEmbed(url: String): OEmbedRequest? {
        YouTubeUrl.videoId(url)?.let { id ->
            val target = "https://www.youtube.com/watch?v=$id"
            return OEmbedRequest(
                OEmbedKind.YOUTUBE,
                "https://www.youtube.com/oembed?url=${encode(target)}&format=json",
            )
        }
        val host = UrlUtils.domainOf(url)
        if (isXHost(host) && xStatusId(url) != null) {
            return OEmbedRequest(
                OEmbedKind.X,
                "https://publish.twitter.com/oembed?url=${encode(url)}&omit_script=1&dnt=true",
            )
        }
        return null
    }

    /** oEmbed JSON 에서 (제목, 설명) 을 뽑는다. 쓸 만한 값이 없으면 null. */
    fun parseOEmbed(json: String, kind: OEmbedKind): Pair<String, String>? {
        val root = MiniJson.parse(json) as? Map<*, *> ?: return null
        return when (kind) {
            OEmbedKind.YOUTUBE -> {
                val title = tidy(MiniJson.str(root, "title").orEmpty())
                if (title.isBlank()) null else title.take(300) to ""
            }
            OEmbedKind.X -> {
                val text = xTextFromHtml(MiniJson.str(root, "html").orEmpty())
                if (text.isBlank()) null else text.take(280) to ""
            }
        }
    }

    /**
     * X(트위터) HTML 의 `<title>` 은 `jack on X: "트윗 본문" / X` 형태다.
     * 페이지 제목 전체보다 트윗 본문만 남기는 편이 카드에서 읽기 좋다.
     */
    fun xTextFromDocumentTitle(documentTitle: String): String {
        val t = tidy(documentTitle)
        if (t.isBlank()) return ""
        val match = Regex("""^.{0,80}? on (?:X|Twitter):\s*["“](.+)["”]\s*/\s*(?:X|Twitter)$""").find(t)
        if (match != null) return tidy(match.groupValues[1]).take(280)
        return ""
    }

    /** 리다이렉트만 하는 짧은 주소인지. */
    fun isRedirectWrapper(url: String): Boolean {
        val host = UrlUtils.domainOf(url)
        if (host.isEmpty()) return false
        return host in REDIRECT_WRAPPER_HOSTS || host.endsWith(".t.co") || host.endsWith(".bit.ly")
    }

    // ------------------------------------------------------------ HTML 앞부분만 읽기

    /**
     * `</head>` 가 끝난 위치를 찾는다. 제목·og 태그는 head 안에 있으므로
     * 본문이 아무리 커도 여기까지만 읽으면 된다. 못 찾으면 -1.
     */
    fun findHeadEnd(bytes: ByteArray, from: Int = 0, to: Int = bytes.size): Int {
        val end = minOf(to, bytes.size)
        var i = maxOf(0, from)
        while (i + 7 <= end) {
            if (bytes[i] == '<'.code.toByte() && bytes[i + 1] == '/'.code.toByte()) {
                val c2 = lower(bytes[i + 2])
                val c3 = lower(bytes[i + 3])
                val c4 = lower(bytes[i + 4])
                val c5 = lower(bytes[i + 5])
                if (c2 == 'h' && c3 == 'e' && c4 == 'a' && c5 == 'd') {
                    var j = i + 6
                    val stop = minOf(end, i + 9)
                    while (j < stop) {
                        val b = bytes[j]
                        if (b == '>'.code.toByte()) return j + 1
                        if (b != ' '.code.toByte() && b != '\t'.code.toByte() && b != '/'.code.toByte()) break
                        j++
                    }
                }
            }
            i++
        }
        return -1
    }

    // ------------------------------------------------------------ 내부

    private fun xStatusId(url: String): String? {
        val path = url.substringAfter("://", "").substringAfter('/', "")
        val segments = path.substringBefore('?').substringBefore('#').split('/').filter { it.isNotBlank() }
        val index = segments.indexOfFirst { it == "status" || it == "statuses" }
        if (index < 0) return null
        return segments.getOrNull(index + 1)?.takeIf { id -> id.isNotEmpty() && id.all { it.isDigit() } }
    }

    private fun xTextFromHtml(html: String): String {
        if (html.isBlank()) return ""
        val paragraph = Regex("<p[^>]*>(.*?)</p>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1) ?: return ""
        var text = paragraph
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<[^>]+>"), "")
        text = decodeNamedEntities(text)
        text = CaptionText.decodeEntities(text)
        val cut = listOf(text.indexOf("&mdash;"), text.indexOf("—")).filter { it > 0 }.minOrNull()
        if (cut != null) text = text.substring(0, cut)
        return tidy(text)
    }

    private fun decodeNamedEntities(text: String): String {
        if (!text.contains('&')) return text
        return text
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
            .replace("&rsquo;", "’")
            .replace("&lsquo;", "‘")
            .replace("&ldquo;", "“")
            .replace("&rdquo;", "”")
    }

    private fun tidy(text: String): String = text
        .replace(Regex("\\s+"), " ")
        .replace("\u200b", "")
        .trim()

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun queryParam(url: String, name: String): String? {
        val query = url.substringAfter('?', "").substringBefore('#')
        if (query.isEmpty()) return null
        return query.split('&')
            .firstOrNull { it.substringBefore('=').equals(name, ignoreCase = true) }
            ?.substringAfter('=', "")
            ?.takeIf { it.isNotBlank() }
    }

    private fun lower(byte: Byte): Char = (byte.toInt() and 0xFF).toChar().lowercaseChar()
}
