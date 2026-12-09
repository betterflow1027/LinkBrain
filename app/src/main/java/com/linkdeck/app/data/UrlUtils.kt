package com.linkdeck.app.data

import android.net.Uri

/**
 * URL 문자열 다루기: 정규화, 도메인 추출, 공유 텍스트·.txt 임포트에서 URL 뽑기.
 * 공유로 받은 링크와 .txt 파일에서 가져온 링크가 같은 규칙으로 정규화되도록 여기 한 곳에서 처리한다.
 */
object UrlUtils {

    private val URL_REGEX = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

    private val TRACKING_PARAMS = setOf(
        "si", "s", "a", "pp", "rdt_cid", "share_id", "igshid", "trk", "ref",
        "ref_src", "ref_url", "referrer", "medium", "campaign",
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "utm_id", "utm_name", "utm_reader", "utm_brand", "utm_social",
        "gclid", "fbclid", "msclkid", "yclid", "dclid", "twclid",
        "isfromsearchaddview", "recommendtrackingcode", "proxyreferer",
        "trackingcode", "where", "query",
        "sca_esv", "sxsrf", "ved", "usg", "sa", "ei", "iflsig", "oq", "gs_lcp",
        "newwindow", "client", "hs", "biw", "bih", "dpr", "uact", "sourceid",
    )

    private val KEEP_PARAMS = setOf(
        "q", "id", "no", "v", "list", "url", "blogid", "logno", "tl",
        "page", "board", "document_srl", "mid", "wr_id", "idx",
    )

    /** 공유된 글에서 첫 번째 http(s) 주소를 찾는다. */
    fun findFirstUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        return URL_REGEX.find(text)?.value
    }

    fun normalize(raw: String): String {
        val trimmed = raw.trim().trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}', '"', '\'', '\u3001', '\u3002')
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return trimmed
        val hostRaw = uri.host ?: return trimmed
        val scheme = (uri.scheme ?: "https").lowercase()
        var host = hostRaw.lowercase()
        if (host.startsWith("www.")) host = host.removePrefix("www.")
        val stripped = host.removePrefix("m.")
        if (stripped == "blog.naver.com" || stripped == "youtube.com") host = stripped

        var path = uri.path ?: ""
        if (path.length > 1) path = path.trimEnd('/')

        val builder = Uri.Builder().scheme(scheme).authority(host).path(path)
        for (name in uri.queryParameterNames) {
            val key = name.lowercase()
            if (key in KEEP_PARAMS) {
                uri.getQueryParameters(name).forEach { builder.appendQueryParameter(name, it) }
            } else if (key in TRACKING_PARAMS || key.startsWith("utm_") || key.startsWith("pk_") || key.startsWith("mtm_")) {
                // 버린다
            } else {
                uri.getQueryParameters(name).forEach { builder.appendQueryParameter(name, it) }
            }
        }
        return builder.build().toString()
    }

    fun domainOf(url: String): String {
        val host = runCatching { Uri.parse(url).host }.getOrNull().orEmpty().lowercase()
        return host.removePrefix("www.")
    }

    /** 카드에 보여줄 짧은 주소: 도메인 + 경로(쿼리 제외), 너무 길면 자른다. */
    fun prettyUrl(url: String, maxLength: Int = 72): String {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return url
        val host = domainOf(url)
        var path = uri.path.orEmpty()
        if (path == "/" || path.isBlank()) return host
        path = runCatching { Uri.decode(path) }.getOrDefault(path)
        val query = uri.query
        val suffix = if (!query.isNullOrBlank()) {
            val keys = query.split('&').mapNotNull { it.substringBefore('=').takeIf { k -> k.isNotBlank() } }
            if (keys.isEmpty()) "" else "?" + keys.take(3).joinToString("&") { "$it=…" }
        } else ""
        val pretty = host + path + suffix
        return if (pretty.length > maxLength) pretty.take(maxLength - 1) + "…" else pretty
    }

    /** 카드 뱃지에 쓸 출처 이름을 짧게 정리한다. */
    fun sourceFromUrl(url: String): String {
        val host = domainOf(url)
        return when {
            host.endsWith("news.hada.io") -> "GeekNews"
            host.endsWith("youtube.com") || host.endsWith("youtu.be") -> "YouTube"
            host.endsWith("github.com") || host.endsWith("github.blog") -> "GitHub"
            host == "x.com" || host.endsWith(".x.com") || host.endsWith("twitter.com") -> "X"
            host.endsWith("threads.com") || host.endsWith("threads.net") -> "Threads"
            host.endsWith("brunch.co.kr") -> "브런치"
            host.endsWith("blog.naver.com") -> "네이버 블로그"
            host.endsWith("tistory.com") -> "티스토리"
            host.endsWith("reddit.com") || host.endsWith("redd.it") -> "Reddit"
            host.endsWith("wikidocs.net") -> "WikiDocs"
            host.endsWith("pytorch.kr") -> "파이토치 한국"
            host.contains("google.") -> "Google 검색"
            else -> "기타"
        }
    }

    /** `출처: ○○` 표기를 표준 출처 이름으로 바꾼다. 모르는 이름이면 null. */
    fun sourceFromLabel(label: String?): String? {
        val low = label?.trim()?.lowercase().orEmpty()
        if (low.isEmpty()) return null
        return when {
            low.contains("geeknews") || low.contains("hada.io") -> "GeekNews"
            low.contains("youtube") || low.contains("유튜브") -> "YouTube"
            low.contains("github") -> "GitHub"
            low.contains("위키독스") || low.contains("wikidocs") -> "WikiDocs"
            low.contains("파이토치") || low.contains("pytorch") -> "파이토치 한국"
            low.contains("브런치") || low.contains("brunch") -> "브런치"
            low.contains("naver blog") || low.contains("네이버 블로그") -> "네이버 블로그"
            low.contains("티스토리") || low.contains("tistory") -> "티스토리"
            low.contains("reddit") -> "Reddit"
            low.contains("threads") -> "Threads"
            low == "x" || low == "twitter" || low == "x (twitter)" || low == "x.com" -> "X"
            else -> null
        }
    }

    fun categoryFor(source: String, host: String, title: String): String {
        if (source == "YouTube") return "영상"
        if (source in setOf("X", "Threads", "Reddit")) return "커뮤니티·SNS"
        if (listOf("dcinside.com", "arca.live", "clien.net", "ppomppu.co.kr", "theqoo.net", "ruliweb.com")
                .any { host == it || host.endsWith("." + it) }
        ) return "커뮤니티·SNS"
        if (source in setOf("GitHub", "WikiDocs", "파이토치 한국", "GeekNews")) return "개발·오픈소스"
        if (source in setOf("브런치", "네이버 블로그", "티스토리")) return "아티클·블로그"
        if (listOf("medium.com", "velog.io", "yozm.wishket.com", "gpters.org", "techtaek.com", "notion.site", "substack.com")
                .any { host == it || host.endsWith("." + it) }
        ) return "아티클·블로그"
        val low = title.lowercase()
        if (low.isNotBlank()) {
            if (listOf("ai", "에이전트", "agent", "llm", "gpt", "claude", "클로드", "프롬프트", "모델", "인공지능").any { low.contains(it) }) {
                return "AI·에이전트"
            }
            if (listOf("오픈소스", "코드", "개발", "api", "sql", "docker", "라이브러리").any { low.contains(it) }) {
                return "개발·오픈소스"
            }
        }
        return "기타"
    }

    /** 공유 시 함께 오는 제목이 URL 이거나 사이트 이름뿐인지 걸러 낸다. */
    fun sanitizeSharedTitle(subject: String?, url: String?): String {
        val raw = subject?.trim().orEmpty()
        if (raw.isBlank()) return ""
        if (url != null && raw.contains(url)) return ""
        if (raw.startsWith("http")) return ""
        return raw.replace(Regex("\\s+"), " ").take(200)
    }
}
