package com.linkdeck.app.data

import java.net.URLDecoder

/**
 * URL 문자열 다루기: 정규화, 도메인 추출, 공유 텍스트·.txt 임포트에서 URL 뽑기.
 * 공유로 받은 링크와 .txt 파일에서 가져온 링크가 같은 규칙으로 정규화되도록 여기 한 곳에서 처리한다.
 *
 * android.net.Uri 에 기대지 않고 문자열로 직접 처리한다. 덕분에 같은 코드를 폰 없이
 * JVM 테스트(tests/Harness.kt)에서 그대로 돌려 볼 수 있다.
 */
object UrlUtils {

    private val URL_REGEX = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

    /**
     * 주소에서 떼어 내는 공유·추적 파라미터. 이 목록에 없고 [KEEP_PARAMS] 에도 없으면 그대로 둔다.
     * (모르는 파라미터를 지우면 게시판 글 번호처럼 글이 달라지는 값까지 날아가므로 '아는 것만 지운다')
     */
    private val TRACKING_PARAMS = setOf(
        // SNS·광고 공유 흔적
        "si", "igsh", "igshid", "mibextid", "fbclid", "gclid", "gclsrc", "dclid", "msclkid",
        "yclid", "twclid", "ttclid", "wbraid", "gbraid", "rdt_cid", "share_id", "shareid",
        "spm", "scm",
        // Threads·인스타그램 공유 흔적 (`share.google` → threads.com 리다이렉트가 붙이는 shem 등)
        "shem", "xmt",
        // 유입 경로 표시
        "ref", "ref_src", "ref_url", "referrer", "referer", "medium", "campaign",
        "trk", "trk_info", "trkinfo", "isfromsearchaddview", "recommendtrackingcode",
        "proxyreferer", "trackingcode",
        // 검색엔진 결과 추적 (네이버·다음의 query/where 는 검색어라 건드리지 않는다)
        "sxsrf", "ved", "sca_esv", "usg", "sa", "ei", "iflsig", "oq", "gs_lcp", "newwindow",
        "client", "hs", "biw", "bih", "dpr", "uact", "sourceid",
        // 네이버·다음 유입 표시
        "n_media", "n_query", "n_rank", "n_ad_group", "n_ad", "n_keyword", "se", "napm",
        "notrackingcode", "widgettypecall", "sm",
    )

    /** 추적 성격의 접두사. `utm_source`·`pk_campaign`·`mtm_source` 처럼 이름이 계속 늘어나는 것들. */
    private val TRACKING_PREFIXES = listOf("utm_", "pk_", "mtm_", "hsa_", "trk_", "mkt_tok")

    /** 내용을 바꾸는 값이라 추적 목록과 겹쳐도 남겨야 하는 파라미터. */
    private val KEEP_PARAMS = setOf(
        "q", "id", "no", "v", "list", "url", "blogid", "logno", "tl", "t", "start", "index",
        "page", "board", "document_srl", "mid", "wr_id", "idx",
    )

    /** 공유된 글에서 첫 번째 http(s) 주소를 찾는다. */
    fun findFirstUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        return URL_REGEX.find(text)?.value
    }

    /**
     * 진짜 주소만 남긴다.
     *  - 앞뒤에 붙은 문장부호·공백을 떼고, 스킴·호스트를 소문자로 맞춘다.
     *  - `www.` 와 모바일용 `m.`(네이버 블로그·유튜브·트위터)를 떼어 같은 글은 같은 주소가 되게 한다.
     *  - 공유·추적 파라미터를 떼고, `#해시` 는 버린다.
     */
    fun normalize(raw: String): String {
        val trimmed = raw.trim().trimEnd(*TRAILING_PUNCTUATION)
        val parts = parse(trimmed) ?: return trimmed

        var host = parts.host.lowercase()
        if (host.startsWith("www.")) host = host.removePrefix("www.")
        val bare = host.removePrefix("m.")
        if (bare == "blog.naver.com" || bare == "youtube.com" || bare == "twitter.com") host = bare

        var path = parts.path
        if (path.length > 1) path = path.trimEnd('/')
        val kept = parts.params
            .filter { keepParam(it.first, host) }
            .map { it.second }
        // `https://example.com/` 와 `https://example.com` 은 같은 주소다.
        if (path == "/" && kept.isEmpty()) path = ""

        val builder = StringBuilder()
        builder.append(parts.scheme).append("://").append(host)
        if (parts.port.isNotBlank() && parts.port != "80" && parts.port != "443") {
            builder.append(':').append(parts.port)
        }
        builder.append(path)
        if (kept.isNotEmpty()) builder.append('?').append(kept.joinToString("&"))
        return builder.toString()
    }

    /** 정규화된 주소의 호스트(소문자, `www.` 제외). */
    fun domainOf(url: String): String {
        val host = parse(url)?.host?.lowercase().orEmpty()
        return host.removePrefix("www.")
    }

    /** 카드에 보여줄 짧은 주소: 도메인 + 경로(쿼리 제외), 너무 길면 자른다. */
    fun prettyUrl(url: String, maxLength: Int = 72): String {
        val parts = parse(url) ?: return url
        val host = domainOf(url)
        var path = parts.path
        if (path == "/" || path.isBlank()) return host
        path = runCatching { URLDecoder.decode(path, "UTF-8") }.getOrDefault(path)
        val keys = parts.params.map { it.first }.filter { it.isNotBlank() }
        val suffix = if (keys.isEmpty()) {
            ""
        } else {
            "?" + keys.take(3).joinToString("&") { "$it=…" }
        }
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
            host.endsWith("instagram.com") -> "Instagram"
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
            low.contains("naver blog") || low.contains("네이버 블로그") || low.contains("naverblog") -> "네이버 블로그"
            low.contains("티스토리") || low.contains("tistory") -> "티스토리"
            low.contains("reddit") -> "Reddit"
            low.contains("threads") -> "Threads"
            low.contains("instagram") || low.contains("인스타") -> "Instagram"
            low == "x" || low == "twitter" || low == "x (twitter)" || low == "x.com" -> "X"
            else -> null
        }
    }

    fun categoryFor(source: String, host: String, title: String): String {
        if (source == "YouTube") return "영상"
        if (source in setOf("X", "Threads", "Instagram", "Reddit")) return "커뮤니티·SNS"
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

    /**
     * 공유할 때 함께 오는 제목(subject)이 진짜 제목인지 걸러 낸다.
     * 카카오톡 대화를 공유하면 대화 본문이 subject 로 오는데, 그걸 제목으로 저장하면
     * 나중에 진짜 페이지 제목을 받아도 덮어쓰지 못하고 카드에 대화 글이 남는다.
     * 확실한 제목일 때만 돌려주고, 애매하면 빈 값으로 두어 페이지에서 제목을 받게 한다.
     */
    fun sanitizeSharedTitle(subject: String?, url: String?): String {
        val raw = subject?.trim().orEmpty()
        if (raw.isBlank()) return ""
        if (raw.contains('\n') || raw.contains('\r')) return ""   // 여러 줄 = 대화 본문
        if (url != null && raw.contains(url)) return ""
        if (raw.startsWith("http", ignoreCase = true)) return ""
        // 주소만 온 경우 (예: youtu.be, m.blog.naver.com)
        if (DOMAIN_ONLY_RE.matches(raw)) return ""
        // 카카오톡 대화를 공유하면 대화 본문이 제목 자리에 온다. 그건 제목이 아니다.
        if (MetadataHeuristics.isChatterLike(raw)) return ""
        // "YouTube", "네이버 블로그" 처럼 사이트 이름만 온 경우도 제목이 아니다.
        if (MetadataHeuristics.isPlaceholderTitle(raw, url.orEmpty())) return ""
        val collapsed = raw.replace(Regex("\\s+"), " ").trim()
        if (collapsed.length <= 1) return ""
        return collapsed.take(200)
    }

    // ------------------------------------------------------------ 내부

    private class Parsed(
        val scheme: String,
        val host: String,
        val port: String,
        val path: String,
        /** (소문자로 푼 이름, 원래 `이름=값` 조각) */
        val params: List<Pair<String, String>>,
        val fragment: String,
    )

    private fun parse(raw: String): Parsed? {
        val value = raw.trim()
        val schemeEnd = value.indexOf("://")
        if (schemeEnd <= 0) return null
        val scheme = value.substring(0, schemeEnd).lowercase()
        if (scheme != "http" && scheme != "https") return null

        var rest = value.substring(schemeEnd + 3)
        val hash = rest.indexOf('#')
        val fragment = if (hash >= 0) rest.substring(hash + 1) else ""
        if (hash >= 0) rest = rest.substring(0, hash)

        val queryAt = rest.indexOf('?')
        val query = if (queryAt >= 0) rest.substring(queryAt + 1) else ""
        if (queryAt >= 0) rest = rest.substring(0, queryAt)

        val slashAt = rest.indexOf('/')
        var authority = if (slashAt >= 0) rest.substring(0, slashAt) else rest
        val path = if (slashAt >= 0) rest.substring(slashAt) else ""

        val at = authority.lastIndexOf('@')
        if (at >= 0) authority = authority.substring(at + 1)
        var host = authority
        var port = ""
        val colon = authority.lastIndexOf(':')
        if (colon > 0 && colon < authority.length - 1) {
            port = authority.substring(colon + 1)
            host = authority.substring(0, colon)
        }
        if (host.isBlank()) return null

        val params = if (query.isBlank()) {
            emptyList()
        } else {
            query.split('&')
                .filter { it.isNotEmpty() }
                .map { segment ->
                    val eq = segment.indexOf('=')
                    val name = if (eq >= 0) segment.substring(0, eq) else segment
                    decodeName(name) to segment
                }
        }
        return Parsed(scheme, host, port, path, params, fragment)
    }

    private fun decodeName(name: String): String = runCatching {
        URLDecoder.decode(name, "UTF-8")
    }.getOrDefault(name).lowercase()

    private fun keepParam(name: String, host: String): Boolean {
        if (dropOnHost(name, host)) return false
        if (name in KEEP_PARAMS) return true
        if (name in TRACKING_PARAMS) return false
        if (TRACKING_PREFIXES.any { name.startsWith(it) }) return false
        return true
    }

    /** 특정 사이트에서만 추적용인 파라미터. (다른 사이트에서는 내용을 바꿀 수 있어 건드리지 않는다) */
    private fun dropOnHost(name: String, host: String): Boolean {
        val isX = host == "x.com" || host.endsWith(".x.com") ||
            host == "twitter.com" || host.endsWith(".twitter.com")
        val isYouTube = host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be"
        return when {
            isX && (name == "s" || name == "t") -> true
            isYouTube && name == "feature" -> true
            else -> false
        }
    }

    private val TRAILING_PUNCTUATION = charArrayOf(
        '.', ',', ';', ':', '!', '?', ')', ']', '}', '"', '\'', '\u3001', '\u3002', '…', '·',
    )

    private val DOMAIN_ONLY_RE = Regex(
        """^(?:https?://)?(?:[a-z0-9-]+\.)+[a-z]{2,}(?:/[^\s]*)?$""",
        RegexOption.IGNORE_CASE,
    )
}
