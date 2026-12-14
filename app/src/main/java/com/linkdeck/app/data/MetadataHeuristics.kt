package com.linkdeck.app.data

import java.net.URLDecoder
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

    /** oEmbed 응답에서 뽑은 값. 유튜브는 thumbnail_url 이 함께 온다. */
    data class OEmbedData(
        val title: String,
        val description: String = "",
        val imageUrl: String = "",
    )

    /**
     * 이런 제목은 페이지가 준 진짜 제목이 아니라 껍데기(로그인·차단·리다이렉트)다.
     * 껍데기를 제목으로 저장하면 나중에 진짜 제목을 받아도 남아 있으므로 걸러 낸다.
     *
     * 1.8.1 부터 [FullReview] 가 '수동 전체 검토'에서 다시 잡을 링크를 DB 에서 고를 때도
     * 이 목록을 쓴다(껍데기 제목이 남은 링크를 놓치지 않게).
     */
    val PLACEHOLDER_TITLES: Set<String> = setOf(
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
        // 로그인 벽·차단/오류 화면 (1.8.8). `naver.me` 가 `nid.naver.com` 으로 튕길 때
        // 이 껍데기 제목이 진짜 제목으로 저장되던 것들이다.
        "naver 로그인", "네이버 로그인", "네이버 : 로그인", "네이버 로그인 : naver", "naver",
        "[에러] 에러페이지 - 시스템오류", "에러페이지 - 시스템오류", "시스템오류",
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
        // 네이버 단축 주소(1.8.8). `naver.me/…` 는 307 로 목적지(스마트스토어 등)를 알려 준다.
        "naver.me",
    )

    private val X_HOSTS = setOf("x.com", "twitter.com", "mobile.twitter.com", "www.twitter.com")

    /** 자바스크립트로 화면을 그려 OkHttp 로는 제목을 얻기 어려운 사이트. */
    private val BROWSER_ONLY_HOSTS = setOf(
        "instagram.com", "threads.net", "threads.com", "facebook.com", "tiktok.com", "linkedin.com",
        // 네이버 스마트스토어·브랜드스토어. 서버 요청에는 빈 껍데기나 오류 페이지만 오고
        // 상품명은 자바스크립트로 그린다(1.8.8).
        "smartstore.naver.com", "brand.naver.com",
    )

    // ------------------------------------------------------------ 로그인 벽·차단 페이지 (1.8.8)

    /**
     * 로그인·인증·동의 화면을 내려 주는 호스트.
     *
     * 짧은 주소는 목적지로 바로 가지 않고 로그인 화면으로 튕기는 일이 잦다
     * (`naver.me/…` → 스마트스토어 → `nid.naver.com/nidlogin.login?url=…`). 사이트마다 따로
     * 고치지 않도록 호스트·경로·제목 세 가지 규칙으로 묶어 판단한다.
     */
    private val LOGIN_HOSTS = setOf(
        "nid.naver.com", "login.naver.com", "auth.naver.com", "accounts.naver.com",
        "accounts.google.com", "consent.google.com", "consent.youtube.com", "accounts.youtube.com",
        "accounts.kakao.com", "kauth.kakao.com", "logins.daum.net", "login.daum.net",
        "login.microsoftonline.com", "login.live.com", "account.microsoft.com",
        "appleid.apple.com", "signin.aws.amazon.com", "passport.twitch.tv",
        "accounts.spotify.com", "login.yahoo.com", "auth.instagram.com", "login.facebook.com",
    )

    /** 경로 한 칸이 이 중 하나면 로그인·인증·차단 화면으로 본다. */
    private val LOGIN_PATH_SEGMENTS = setOf(
        "login", "signin", "sign-in", "sign_in", "log-in", "logon", "logout",
        "auth", "oauth", "authorize", "consent", "checkpoint", "challenge",
        "captcha", "verify", "sorry", "blocked",
    )

    /**
     * 제목만 보고 **껍데기라고 확신할 수 있는** 말. 제목을 지울 때도 쓴다.
     * (`에러페이지`·`시스템오류` 는 본문 제목으로 쓰이지 않는다)
     */
    private val SHELL_TITLE_HINTS = listOf(
        "에러페이지", "error page", "시스템오류", "시스템 오류", "오류가 발생",
        "접근이 차단", "비정상적인 접근", "이용이 제한", "before you continue",
        "verify you are human", "attention required", "access denied",
        "access blocked", "just a moment", "bot verification", "are you a robot",
        "로그인이 필요",
    )

    /**
     * 주소를 바꿀지·브라우저로 다시 열지 판단할 때 함께 보는 말.
     * `captcha`·`본인 확인` 처럼 기술 글 제목에도 들어가는 말이 있어서, 제목을 지우는 데는 쓰지 않는다.
     * (1.8.7 이전 `UrlCanonical.WALL_TITLE_HINTS` 와 같은 넓이)
     */
    private val WALL_TITLE_HINTS = SHELL_TITLE_HINTS + listOf(
        "captcha", "unusual traffic", "before continuing", "본인 확인", "자동 입력 방지",
        "로그인 후", "페이지를 찾을 수 없", "접근이 제한",
    )

    /** 제목이 로그인 껍데기인지 알려 주는 낱말. */
    private val LOGIN_WORDS = listOf("로그인", "login", "sign in", "signin", "sign-in", "log in")

    /** 호스트가 로그인·인증 화면인지. */
    fun isLoginWallHost(host: String): Boolean {
        val h = host.lowercase().removePrefix("www.")
        if (h.isEmpty()) return false
        return LOGIN_HOSTS.any { h == it || h.endsWith(".$it") }
    }

    /**
     * 주소만 보고 로그인·인증·차단 화면이라 판단한다.
     *
     * 빈 주소는 지금까지처럼 '벽'으로 본다(벽 판정에 쓰는 [UrlCanonical.isWall] 의 기존 뜻).
     */
    fun isLoginWallUrl(url: String): Boolean {
        val target = url.trim()
        if (target.isEmpty()) return true
        val host = UrlUtils.domainOf(target)
        if (host.isEmpty()) return true
        if (isLoginWallHost(host)) return true
        val rest = target.substringAfter("://", "")
        val path = rest.substringAfter('/', "").substringBefore('?').substringBefore('#')
        val segments = path.lowercase().split('/').filter { it.isNotBlank() }
        return segments.any { it in LOGIN_PATH_SEGMENTS }
    }

    /**
     * 제목만 보고 로그인 벽·차단/오류 화면이라 판단한다(주소 교체·브라우저 폴백 판단에 쓴다).
     *
     * `NAVER 로그인` · `네이버 : 로그인` · `[에러] 에러페이지 - 시스템오류` 처럼 제목 전체가
     * 껍데기일 때만 참이다. `쿠팡 로그인 오류 해결법` 같은 본문 제목을 벽으로 오인하지 않도록
     * 로그인 낱말이 제목의 낱말 세 개 안쪽에 있을 때로 좁혔다.
     */
    fun isLoginWallTitle(title: String): Boolean {
        val t = tidy(title).lowercase()
        if (t.isEmpty()) return false
        if (WALL_TITLE_HINTS.any { t.contains(it) }) return true
        return isLoginShellWord(t)
    }

    /**
     * 제목 자리에 저장하면 안 되는 껍데기인지([isLoginWallTitle] 보다 좁은 규칙).
     * `captcha`·`본인 확인` 처럼 기술 글 제목에도 들어가는 말은 빼서, 본문 제목을 지우지 않는다.
     */
    fun isLoginShellTitle(title: String): Boolean {
        val t = tidy(title).lowercase()
        if (t.isEmpty()) return false
        if (SHELL_TITLE_HINTS.any { t.contains(it) }) return true
        return isLoginShellWord(t)
    }

    /** 제목 전체가 로그인 껍데기인지: 로그인 낱말이 있고 제목 낱말이 세 개 이하. */
    private fun isLoginShellWord(t: String): Boolean {
        if (LOGIN_WORDS.none { t.contains(it) }) return false
        val words = t
            .split(' ', '\t', '·', '•', '|', ':', '-', '–', '—', '/', '(', ')', '[', ']')
            .map { it.trim('.', ',', '\'', '"') }
            .filter { it.isNotEmpty() }
        return words.isNotEmpty() && words.size <= 3
    }

    /**
     * 목적지 주소를 담는 쿼리 이름. `url`, `continue`, `redirect_uri` 처럼 사이트마다 다르다.
     * 앞에서부터 먼저 걸리는 값을 쓴다.
     */
    private val DESTINATION_PARAMS = listOf(
        "url", "redirect_url", "redirect_uri", "redirect", "returnurl", "return_url",
        "returnto", "return_to", "returl", "next", "next_url", "nexturl", "continue",
        "destination", "dest", "goto", "target_url", "u",
    )

    /**
     * 로그인 벽 주소의 쿼리에서 **원래 가려던 주소**를 복원한다(1.8.8).
     *
     * `https://nid.naver.com/nidlogin.login?url=https%3A%2F%2Fm.smartstore.naver.com%2F…` 처럼
     * 벽이 목적지를 쿼리에 담아 보내는 경우가 많다. 그 주소를 꺼내면 로그인 화면 대신 실제 상품·글
     * 주소로 브라우저를 열어 볼 수 있고, 보관함에 로그인 화면 주소가 저장되지도 않는다.
     *
     * - [url] 이 로그인 벽이 아니면(쿼리에 우연히 `url=` 이 있는 정상 페이지) null.
     * - 꺼낸 값이 `http(s)://` 로 시작하지 않거나, 그 자체가 또 로그인 벽이면 null.
     */
    fun destinationUrl(url: String): String? {
        if (url.isBlank() || !isLoginWallUrl(url)) return null
        val query = url.substringAfter('?', "").substringBefore('#')
        if (query.isEmpty()) return null
        val params = query.split('&').mapNotNull { segment ->
            val value = segment.substringAfter('=', "")
            if (value.isBlank()) null else segment.substringBefore('=').lowercase() to value
        }
        for (name in DESTINATION_PARAMS) {
            val raw = params.firstOrNull { it.first == name }?.second ?: continue
            val target = decodeDestination(raw) ?: continue
            val host = UrlUtils.domainOf(target)
            if (host.isEmpty() || isLoginWallHost(host)) continue
            return target
        }
        return null
    }

    /**
     * 쿼리 값에 한두 번 더 인코딩된 주소를 푼다.
     * 값 안의 `+` 는 주소의 일부이므로 공백으로 풀리지 않게 `%2B` 로 바꿔 둔다.
     */
    private fun decodeDestination(raw: String): String? {
        var value = raw.trim()
        repeat(3) {
            if (isHttpUrl(value)) return value
            val decoded = runCatching {
                URLDecoder.decode(value.replace("+", "%2B"), "UTF-8")
            }.getOrNull() ?: return null
            if (decoded == value) return null
            value = decoded.trim()
        }
        return value.takeIf { isHttpUrl(it) }
    }

    private fun isHttpUrl(value: String): Boolean =
        value.startsWith("http://", true) || value.startsWith("https://", true)

    // ------------------------------------------------------------ 제목 판정

    /** 페이지가 준 제목이 껍데기인지. [baseUrl] 은 최종 주소. */
    fun isPlaceholderTitle(title: String, baseUrl: String): Boolean {
        val t = title.trim().lowercase()
        if (t.isEmpty()) return true
        if (t in PLACEHOLDER_TITLES) return true
        // 로그인 벽·차단/오류 화면의 껍데기 제목(`NAVER 로그인`, `[에러] 에러페이지 - 시스템오류` …).
        if (isLoginShellTitle(t)) return true
        val host = UrlUtils.domainOf(baseUrl)
        // 최종 주소가 로그인 화면이면 그 제목은 무엇이든 껍데기다.
        if (host.isNotEmpty() && isLoginWallHost(host)) return true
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
        if (isXHost(host) && xStatus(url) != null) {
            return OEmbedRequest(
                OEmbedKind.X,
                "https://publish.twitter.com/oembed?url=${encode(url)}&omit_script=1&dnt=true",
            )
        }
        return null
    }

    /** oEmbed JSON 에서 제목·요약·대표 이미지를 뽑는다. 쓸 만한 값이 없으면 null. */
    fun parseOEmbed(json: String, kind: OEmbedKind): OEmbedData? {
        val root = MiniJson.parse(json) as? Map<*, *> ?: return null
        return when (kind) {
            OEmbedKind.YOUTUBE -> {
                val title = tidy(MiniJson.str(root, "title").orEmpty())
                if (title.isBlank()) {
                    null
                } else {
                    OEmbedData(
                        title = title.take(300),
                        imageUrl = cleanImageUrl(MiniJson.str(root, "thumbnail_url").orEmpty()),
                    )
                }
            }
            OEmbedKind.X -> {
                val text = xTextFromHtml(MiniJson.str(root, "html").orEmpty())
                if (text.isBlank()) null else OEmbedData(title = text.take(280))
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

    /** 자바스크립트 전용 사이트(X·인스타그램 등)인지. */
    fun isBrowserOnlyHost(host: String): Boolean {
        val h = host.lowercase().removePrefix("www.")
        if (isXHost(h)) return true
        return BROWSER_ONLY_HOSTS.any { h == it || h.endsWith(".$it") }
    }

    /**
     * HTML 을 받아 왔는데도 브라우저(WebView)로 한 번 더 열어 볼지.
     *
     * - 짧은 주소(share.google·search.app·t.co·naver.me)에 머물렀거나 원래 주소가 짧은 주소면 다시 연다.
     * - 제목이 비었거나 껍데기(로그인 벽·차단/오류 화면·사이트 이름)면 다음 경우에 다시 연다.
     *   · X·인스타그램·스마트스토어처럼 자바스크립트로 화면을 그리는 사이트
     *   · 로그인 벽·차단/오류 화면(브라우저에서만 목적지로 넘어가는 곳이 있다)
     */
    fun needsBrowser(originalUrl: String, finalUrl: String, title: String): Boolean {
        if (isRedirectWrapper(originalUrl) || isRedirectWrapper(finalUrl)) return true
        if (title.isNotBlank() && !isPlaceholderTitle(title, finalUrl)) return false
        val target = finalUrl.ifBlank { originalUrl }
        return isBrowserOnlyHost(UrlUtils.domainOf(target)) ||
            isLoginWallUrl(target) ||
            isLoginWallTitle(title)
    }

    // ------------------------------------------------------------ X(트위터) 본문 대체 경로

    /** X 상태 주소의 글쓴이 아이디와 글 번호. */
    data class XStatus(val handle: String, val id: String)

    /** `x.com/{user}/status/{id}` · `twitter.com/...` · `x.com/i/web/status/{id}` 를 해석한다. */
    fun xStatus(url: String): XStatus? {
        val host = UrlUtils.domainOf(url)
        if (!isXHost(host)) return null
        val rest = url.substringAfter("://", "").substringBefore('?').substringBefore('#')
        val segments = rest.substringAfter('/', "").split('/').filter { it.isNotBlank() }
        val index = segments.indexOfFirst { it == "status" || it == "statuses" }
        if (index <= 0) return null
        val id = segments.getOrNull(index + 1) ?: return null
        if (id.isEmpty() || !id.all { it.isDigit() }) return null
        val handle = segments.take(index).lastOrNull { it != "web" } ?: return null
        return XStatus(handle, id)
    }

    /**
     * publish.twitter.com oEmbed 가 실패했을 때 쓰는 fxtwitter JSON 주소.
     * `https://api.fxtwitter.com/{아이디}/status/{글번호}`
     */
    fun fxTwitterEndpoint(url: String): String? = xStatus(url)?.let {
        "https://api.fxtwitter.com/${it.handle}/status/${it.id}"
    }

    /**
     * fxtwitter JSON 에서 트윗 본문·글쓴이·사진/영상 썸네일을 뽑는다.
     * 제목은 `@아이디: 본문` 모양으로 만든다. 쓸 만한 본문이 없으면 null.
     */
    fun parseFxTwitter(json: String): OEmbedData? {
        val root = MiniJson.parse(json) as? Map<*, *> ?: return null
        val tweet = root["tweet"] as? Map<*, *> ?: return null
        val text = tidy(MiniJson.str(tweet, "text").orEmpty())
        if (text.isBlank()) return null
        val author = tweet["author"] as? Map<*, *>
        val handle = author?.let { MiniJson.str(it, "screen_name").orEmpty() }.orEmpty().trim()
        val media = tweet["media"] as? Map<*, *>
        val photo = MiniJson.maps(media?.get("photos")).firstOrNull()
        val video = MiniJson.maps(media?.get("videos")).firstOrNull()
        val image = cleanImageUrl(photo?.let { MiniJson.str(it, "url").orEmpty() }.orEmpty())
            .ifBlank { cleanImageUrl(video?.let { MiniJson.str(it, "thumbnail_url").orEmpty() }.orEmpty()) }
        val title = if (handle.isNotBlank()) "@$handle: $text" else text
        return OEmbedData(
            title = title.take(280),
            description = text.take(500),
            imageUrl = image,
        )
    }

    // ------------------------------------------------------------ Threads (1.8.2)

    /**
     * Threads 호스트인지.
     *
     * `threads.com` 은 일반 브라우저 UA 로 열면 `<title>Threads</title>` 껍데기만 주고
     * `og:title`·`og:description`·`og:image` 를 비워 둔다. 그래서 [MetadataResolver] 가
     * Meta 의 링크 미리보기 크롤러(`facebookexternalhit`) UA 로 글 주소를 한 번 더 읽는다.
     */
    fun isThreadsHost(host: String): Boolean {
        val h = host.lowercase().removePrefix("www.")
        return h == "threads.com" || h == "threads.net" ||
            h.endsWith(".threads.com") || h.endsWith(".threads.net")
    }

    /** Threads 글 주소에서 글쓴이(@ 없이)와 글 번호. */
    data class ThreadsPost(val handle: String, val id: String)

    /** 글 주소가 아닌 Threads 주소(프로필·검색·태그)는 null. */
    fun threadsPost(url: String): ThreadsPost? {
        if (!isThreadsHost(UrlUtils.domainOf(url))) return null
        val rest = url.substringAfter("://", "").substringBefore('?').substringBefore('#')
        val segments = rest.substringAfter('/', "").split('/').filter { it.isNotBlank() }
        val index = segments.indexOfFirst { it.equals("post", ignoreCase = true) }
        if (index <= 0) return null
        val id = segments.getOrNull(index + 1).orEmpty()
        if (!id.matches(THREADS_ID_RE)) return null
        val handle = segments.take(index)
            .firstOrNull { it.startsWith("@") && it.length > 1 }
            ?.removePrefix("@")
            .orEmpty()
        if (handle.isEmpty()) return null
        return ThreadsPost(handle, id)
    }

    /**
     * Threads 의 공유용 짧은 주소(`threads.com/share/BABix4Ssz9`)인지 (1.8.4).
     *
     * Threads 앱의 '링크 복사'로 받은 주소가 이 모양이다. 글쓴이·글 번호가 없어 [threadsPost]
     * 가 글 주소로 해석하지 못하므로, [MetadataResolver] 가 이 주소를 먼저 Meta 크롤러 UA 로
     * 열어 리다이렉트를 따라가고, 그것도 막히면(429 등) 실제 브라우저(WebView)로 한 번 더 연다.
     */
    fun isThreadsShareUrl(url: String): Boolean {
        if (!isThreadsHost(UrlUtils.domainOf(url))) return false
        val rest = url.substringAfter("://", "").substringBefore('?').substringBefore('#')
        val segments = rest.substringAfter('/', "").split('/').filter { it.isNotBlank() }
        if (segments.size < 2) return false
        return segments[0].equals("share", ignoreCase = true) && segments[1].length >= 4
    }

    /**
     * 따로 저장할 짧은 글 주소 `https://www.threads.com/@글쓴이/post/글번호`.
     *
     * Threads 는 주소 뒤의 제목 조각(`/드디어-nous-…`)을 붙이지 않아도 같은 글을 연다.
     * 꼬리표를 떼고 짧은 주소로 맞추면 같은 글을 두 번 공유해도 한 줄로 합쳐진다.
     * 글 주소가 아니면 빈 문자열.
     */
    fun threadsCanonicalUrl(url: String): String {
        val post = threadsPost(url) ?: return ""
        return "https://www.threads.com/@${post.handle}/post/${post.id}"
    }

    /** Threads HTML 에서 뽑은 값. [author] 는 `CHOI (@choi.openai)` 같은 글쓴이 표기. */
    data class ThreadsData(
        val title: String,
        val description: String,
        val imageUrl: String,
        val author: String = "",
    )

    /**
     * Meta 크롤러 UA 로 받은 Threads HTML 의 head 에서 글 본문·글쓴이·대표 이미지를 뽑는다.
     *
     * - `<title>` 에 글 전체 본문이 들어 있고(여러 줄), `og:description` 은 첫 문단만 오기도 한다.
     *   둘 중 **긴 쪽**을 본문으로 삼는다.
     * - `og:title` 은 `CHOI (@choi.openai) on Threads` 모양이라 뒤의 `on Threads` 를 떼어 글쓴이로 쓴다.
     * - 카드 한 줄에 맞게 제목은 첫 문장(없으면 140자)까지만 쓰고, 본문 전체는 설명에 남긴다.
     *
     * 본문도 이미지도 없으면(껍데기 HTML) null.
     */
    fun parseThreadsHtml(html: String, baseUrl: String): ThreadsData? {
        if (html.isBlank()) return null
        val pageTitle = elementText(html, "title")
        val ogTitle = metaContent(html, "og:title").orEmpty()
        val ogDescription = metaContent(html, "og:description").orEmpty()
        val image = pickImageUrl(
            listOf(
                metaContent(html, "og:image:secure_url"),
                metaContent(html, "og:image"),
                metaContent(html, "twitter:image"),
            ),
            baseUrl,
        )
        val author = threadsAuthor(ogTitle)
        val titleText = threadsPostText(pageTitle, baseUrl)
        val bodyText = threadsPostText(ogDescription, baseUrl)
        val text = if (bodyText.length > titleText.length) bodyText else titleText
        // Google 공유 카드는 og:title 에도 글쓴이가 아니라 글 제목을 넣는다. 그럴 땐 글쓴이 없음.
        val name = if (author.equals(text, ignoreCase = true) ||
            author.lowercase().startsWith("threads")
        ) "" else author
        if (text.isBlank() && image.isBlank()) return null
        val cardTitle = cardTitleFromText(text).ifBlank { name }
        if (cardTitle.isBlank()) return null
        val description = if (name.isNotBlank() && text.isNotBlank()) "$name · $text" else text
        return ThreadsData(
            title = cardTitle.take(300),
            description = description.take(500),
            imageUrl = image,
            author = name,
        )
    }

    /** `CHOI (@choi.openai) on Threads` → `CHOI (@choi.openai)`. */
    private fun threadsAuthor(ogTitle: String): String {
        if (ogTitle.isBlank()) return ""
        var value = tidy(CaptionText.decodeEntities(ogTitle))
        value = value.replace(Regex("""\s+on\s+Threads$""", RegexOption.IGNORE_CASE), "")
        value = value.replace(Regex("""\s*[|·\-–—]\s*Threads$""", RegexOption.IGNORE_CASE), "")
        value = value.trim()
        if (value.isEmpty() || isPlaceholderTitle(value, "https://threads.com")) return ""
        return value.take(120)
    }

    /**
     * Threads 가 제목·설명 자리에 넣는 본문 글을 카드에 쓸 수 있게 다듬는다.
     *
     * - `&#xb4dc;` 같은 숫자 엔티티와, 글자 그대로 들어오는 `\n`(백슬래시+n)을 공백으로 푼다.
     * - Google 공유 카드가 붙이는 `Threads - ` 꼬리표를 뗀다.
     * - 껍데기(`Threads`)면 빈 값.
     */
    private fun threadsPostText(raw: String, baseUrl: String): String {
        if (raw.isBlank()) return ""
        var text = CaptionText.decodeEntities(raw)
        text = text.replace("\\n", " ")
        text = tidy(text)
        text = text.replace(Regex("""^Threads\s*[-–—:]\s+""", RegexOption.IGNORE_CASE), "")
        text = tidy(text)
        if (text.isEmpty() || isPlaceholderTitle(text, baseUrl)) return ""
        return text
    }

    /** 카드 한 줄 제목: 첫 문장(20자 뒤의 마침표)까지, 없으면 140자에서 띄어쓰기로 자른다. */
    private fun cardTitleFromText(text: String): String {
        val t = text.trim()
        if (t.isEmpty()) return ""
        if (t.length <= THREADS_TITLE_MAX) return t
        val head = t.take(THREADS_TITLE_MAX)
        val stop = head.indices.firstOrNull { i ->
            val c = head[i]
            when {
                c == '。' || c == '!' || c == '?' || c == '…' -> true
                // `1.0` 처럼 숫자 사이의 점은 문장 끝이 아니다.
                c == '.' -> !(head.getOrNull(i - 1)?.isDigit() == true && head.getOrNull(i + 1)?.isDigit() == true)
                else -> false
            }
        } ?: -1
        if (stop >= THREADS_TITLE_SENTENCE_MIN) return t.take(stop + 1)
        val space = head.lastIndexOf(' ')
        if (space >= THREADS_TITLE_MIN) return head.take(space).trimEnd() + "…"
        return head.trimEnd() + "…"
    }

    /** `<title>…</title>` 안의 글. 태그가 섞여 있으면 떼어 낸다. */
    private fun elementText(html: String, tag: String): String {
        val match = Regex(
            "<$tag\\b[^>]*>(.*?)</$tag\\s*>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        ).find(html) ?: return ""
        return match.groupValues[1].replace(Regex("<[^>]+>"), " ")
    }

    private val THREADS_ID_RE = Regex("^[A-Za-z0-9_-]{4,40}$")
    private const val THREADS_TITLE_MAX = 140
    private const val THREADS_TITLE_MIN = 40
    private const val THREADS_TITLE_SENTENCE_MIN = 20

    // ------------------------------------------------------------ Instagram (1.8.7)

    /**
     * Instagram 호스트인지.
     *
     * `instagram.com` 은 일반 브라우저 UA 에게 `<title>Instagram</title>` 빈 껍데기만 주지만,
     * Meta 의 링크 미리보기 크롤러(`facebookexternalhit/1.1`) UA 에게는 `og:title`·`og:url`·
     * `og:image`·`og:description` 을 모두 담아 준다. 그래서 [MetadataResolver] 가 인스타그램
     * 주소를 크롤러 UA 로 한 번 더 읽는다(Threads 와 같은 경로 — 1.8.2·1.8.7).
     *
     * `l.instagram.com`(짧은 주소 껍데기)은 인스타그램 페이지가 아니므로 여기서 빼 둔다.
     */
    fun isInstagramHost(host: String): Boolean {
        var h = host.lowercase().removePrefix("www.")
        h = h.removePrefix("m.")
        return h == "instagram.com"
    }

    /** 인스타그램 게시물 종류: `/p/` 사진·`/reel/`·`/reels/` 릴스·`/tv/` 영상. */
    private val INSTAGRAM_KINDS = setOf("p", "reel", "reels", "tv")

    /** 게시물 코드(`DgzsFBqOtEP`). 짧은 주소 조각(`share`, `audio`, `explore`)과 구분하려면 6자 이상이어야 한다. */
    private val INSTAGRAM_CODE_RE = Regex("^[A-Za-z0-9_-]{6,40}$")

    /** 인스타그램 게시물 주소에서 뽑은 글쓴이(없으면 빈 값)·종류·게시물 코드. */
    data class InstagramPost(val handle: String, val kind: String, val code: String)

    /**
     * 인스타그램 게시물 주소(`/p/…`, `/reel/…`, `/reels/…`, `/tv/…`)면 그 조각을 풀어 준다.
     * 글쓴이가 없는 짧은 주소(`instagram.com/reel/코드/`)도 게시물로 본다(글쓴이는 빈 값).
     */
    fun instagramPost(url: String): InstagramPost? {
        if (!isInstagramHost(UrlUtils.domainOf(url))) return null
        val rest = url.substringAfter("://", "").substringBefore('?').substringBefore('#')
        val segments = rest.substringAfter('/', "").split('/').filter { it.isNotBlank() }
        val index = segments.indexOfFirst { it.lowercase() in INSTAGRAM_KINDS }
        if (index < 0) return null
        val code = segments.getOrNull(index + 1).orEmpty()
        if (!code.matches(INSTAGRAM_CODE_RE)) return null
        val handle = segments.take(index)
            .firstOrNull { it.isNotBlank() && !it.startsWith("@") && it.lowercase() !in INSTAGRAM_KINDS }
            .orEmpty()
        return InstagramPost(handle, segments[index].lowercase(), code)
    }

    /**
     * 인스타그램 앱의 '링크 복사'가 주는 공유용 주소(`instagram.com/share/BAkJ3NgEym`)인지.
     *
     * 글쓴이·게시물 코드가 없어 [instagramPost] 가 해석하지 못한다. 크롤러 UA 로 열면 리다이렉트와
     * `og:url` 로 실제 게시물 주소를 알 수 있다.
     */
    fun isInstagramShareUrl(url: String): Boolean {
        if (!isInstagramHost(UrlUtils.domainOf(url))) return false
        val rest = url.substringAfter("://", "").substringBefore('?').substringBefore('#')
        val segments = rest.substringAfter('/', "").split('/').filter { it.isNotBlank() }
        if (segments.size < 2) return false
        return segments[0].equals("share", ignoreCase = true) && segments[1].length >= 4
    }

    /**
     * 따로 저장할 짧은 게시물 주소 `https://www.instagram.com/{글쓴이}/{종류}/{코드}/`.
     *
     * 게시물 주소가 아니면 빈 문자열. 글쓴이를 모르면 글쓴이 없이 만든다
     * (인스타그램은 글쓴이 없이도 같은 게시물을 연다). 저장 주소를 이 모양으로 맞춰 두면
     * 같은 릴스를 공유 주소로 한 번, 게시물 주소로 한 번 넣어도 한 줄로 합쳐진다.
     */
    fun instagramCanonicalUrl(url: String): String {
        val post = instagramPost(url) ?: return ""
        val path = if (post.handle.isNotBlank()) {
            "${post.handle}/${post.kind}/${post.code}"
        } else {
            "${post.kind}/${post.code}"
        }
        return "https://www.instagram.com/$path/"
    }

    /** 크롤러 HTML 에서 뽑은 값. [author] 는 `조코딩 (@youtubejocoding)` 같은 글쓴이 표기. */
    data class InstagramData(
        val title: String,
        val description: String,
        val imageUrl: String,
        val canonicalUrl: String,
        val author: String = "",
    )

    /**
     * Meta 크롤러 UA 로 받은 인스타그램 HTML head 에서 게시물 본문·글쓴이·대표 이미지·게시물 주소를 뽑는다.
     *
     * 같은 게시물이라도 응답 언어에 따라 `og:title` 모양이 다르다(둘 다 처리한다):
     *  - `조코딩 on Instagram: "앤트로픽이 공개한 LLM 성능 높여주는 오픈소스"` (en)
     *  - `Instagram의 조코딩님 : "앤트로픽이 공개한 LLM 성능 높여주는 오픈소스"` (ko)
     *  - `twitter:title` = `조코딩 (@youtubejocoding) • Instagram 릴스` (릴스·사진·영상)
     *
     * - 카드 제목은 **본문(따옴표 안 문장)** 을 쓴다. `Instagram의 …님 :` 같은 꼬리표가 앞에 붙으면
     *   목록 두 줄 안에서 정작 읽어야 할 본문이 잘려 나가기 때문이다.
     * - 설명은 `글쓴이 (@아이디) · 172 likes, 6 comments · 2026-12-11` 모양으로 만든다
     *   (`og:description` 의 `… : "본문"` 에서 본문을 떼고 아이디 중복을 지운다).
     * - `og:url` 이 게시물 주소면 그 주소를 [InstagramData.canonicalUrl] 로 쓴다. 공유 주소
     *   (`/share/…`)로 들어와도 여기에 실제 게시물 주소가 들어 있어 저장 주소가 바로잡힌다.
     *
     * 껍데기(제목·이미지·글쓴이 모두 없음)면 null.
     */
    fun parseInstagramHtml(html: String, baseUrl: String): InstagramData? {
        if (html.isBlank()) return null
        val ogTitle = tidy(CaptionText.decodeEntities(metaContent(html, "og:title").orEmpty()))
        val twitterTitle = tidy(CaptionText.decodeEntities(metaContent(html, "twitter:title").orEmpty()))
        val ogDescription = tidy(CaptionText.decodeEntities(metaContent(html, "og:description").orEmpty()))
        val ogUrl = metaContent(html, "og:url").orEmpty().trim()
        val image = pickImageUrl(
            listOf(
                metaContent(html, "og:image:secure_url"),
                metaContent(html, "og:image"),
                metaContent(html, "twitter:image"),
            ),
            baseUrl,
        )
        val canonical = instagramCanonicalUrl(ogUrl).ifBlank { instagramCanonicalUrl(baseUrl) }
        val handle = instagramHandle(twitterTitle)
        val author = instagramAuthor(ogTitle).ifBlank { instagramTwitterName(twitterTitle) }
        val byline = instagramByline(author, handle)
        val caption = instagramCaption(ogTitle).ifBlank { instagramCaption(ogDescription) }
        if (caption.isBlank() && image.isBlank() && byline.isBlank()) return null
        val title = caption
            .ifBlank { byline }
            .ifBlank { instagramFallbackTitle(ogTitle, twitterTitle, baseUrl) }
        // 본문이 비어도(사진 설명 없이 이미지만 오는 응답) 이미지·주소는 살린다. 제목은 빈 값으로 둔다.
        val description = instagramDescription(ogDescription, handle, byline).ifBlank { caption }
        return InstagramData(
            title = cardTitleFromText(title).take(300),
            description = description.take(500),
            imageUrl = image,
            canonicalUrl = canonical,
            author = byline,
        )
    }

    /** `조코딩 on Instagram: "본문"` · `Instagram의 조코딩님 : "본문"` 에서 글쓴이만. */
    private fun instagramAuthor(ogTitle: String): String {
        if (ogTitle.isBlank()) return ""
        val patterns = listOf(
            Regex("""^(.{1,80}?)\s+on\s+Instagram\s*:""", RegexOption.IGNORE_CASE),
            Regex("""^Instagram의\s*(.{1,80}?)님\s*:"""),
            Regex("""^Instagram\s*[-–—:]\s*(.{1,80}?)님"""),
        )
        for (pattern in patterns) {
            val match = pattern.find(ogTitle) ?: continue
            val name = tidy(match.groupValues[1]).removeSuffix("님").trim()
            if (name.length > 1 && !name.equals("instagram", ignoreCase = true)) return name.take(80)
        }
        return ""
    }

    /** `조코딩 (@youtubejocoding) • Instagram 릴스` 에서 아이디. */
    private fun instagramHandle(twitterTitle: String): String {
        val match = Regex("""\(@([A-Za-z0-9._]{1,40})\)""").find(twitterTitle) ?: return ""
        return match.groupValues[1]
    }

    /** `조코딩 (@youtubejocoding) • Instagram 릴스` 에서 글쓴이 이름(og:title 이 없을 때). */
    private fun instagramTwitterName(twitterTitle: String): String {
        val head = tidy(twitterTitle.substringBefore("(@").substringBefore("•")).trim()
        if (head.isEmpty() || head.length > 80) return ""
        if (head.lowercase().startsWith("instagram")) return ""
        return head
    }

    /** 카드에 쓰는 글쓴이 표기: `조코딩 (@youtubejocoding)`. */
    private fun instagramByline(author: String, handle: String): String = when {
        author.isNotBlank() && handle.isNotBlank() -> "$author (@$handle)"
        author.isNotBlank() -> author
        handle.isNotBlank() -> "@$handle"
        else -> ""
    }

    /** `og:title`·`og:description` 의 마지막 따옴표 구간 = 게시물 본문. */
    private fun instagramCaption(raw: String): String {
        val text = tidy(CaptionText.decodeEntities(raw))
        if (text.isBlank()) return ""
        val quoted = Regex("\"([^\"]{1,500})\"|“([^”]{1,500})”").findAll(text).lastOrNull() ?: return ""
        val caption = tidy(quoted.groupValues[1].ifEmpty { quoted.groupValues[2] })
        if (caption.isEmpty() || isPlaceholderTitle(caption, "https://www.instagram.com")) return ""
        return caption
    }

    /**
     * 설명: `글쓴이 (@아이디) · 172 likes, 6 comments · 2026-12-11`.
     * `og:description` 은 `172 likes, 6 comments - youtubejocoding - December 11, 2026: "본문". `
     * 모양이라, 본문 앞부분만 남기고 아이디 중복을 지운 뒤 글쓴이를 앞에 붙인다.
     */
    private fun instagramDescription(ogDescription: String, handle: String, byline: String): String {
        if (ogDescription.isBlank()) return byline
        var head = ogDescription
        val cut = listOf(head.indexOf(": \""), head.indexOf(": “")).filter { it > 0 }.minOrNull()
        if (cut != null) head = head.substring(0, cut)
        if (handle.isNotBlank()) {
            val id = Regex.escape(handle)
            head = head
                .replace(Regex("""(?i)\s*[-–—]\s*@?$id\s+on\s+"""), " · ")
                .replace(Regex("""(?i)\b@?$id\b"""), "")
        }
        head = head
            .replace(Regex("""\s*[-–—:]\s*[-–—:]\s*"""), " - ")
            .replace(Regex("""\s{2,}"""), " ")
            .replace(Regex("""\s*[-–—:·]\s*$"""), "")
            .trim()
        if (head.isEmpty()) return byline
        if (byline.isBlank() || head.contains(byline, ignoreCase = true)) return head
        return "$byline · $head"
    }

    /** 본문도 글쓴이도 없을 때: `og:title` → `twitter:title` 중 껍데기가 아닌 것. */
    private fun instagramFallbackTitle(ogTitle: String, twitterTitle: String, baseUrl: String): String {
        if (ogTitle.isNotBlank() && !isPlaceholderTitle(ogTitle, baseUrl) && !isUrlLike(ogTitle)) return ogTitle
        if (twitterTitle.isNotBlank() && !isPlaceholderTitle(twitterTitle, baseUrl) && !isUrlLike(twitterTitle)) {
            return twitterTitle
        }
        return ""
    }

    // ------------------------------------------------------------ 네트워크 없는 썸네일

    /**
     * 페이지를 열지 않아도 알 수 있는 대표 이미지.
     * 유튜브 영상은 videoId 로 `hqdefault.jpg` 주소가 정해져 있어 바로 채울 수 있다.
     */
    fun offlineThumbnail(url: String, resolvedUrl: String = ""): String =
        youtubeThumbnail(url).ifBlank { youtubeThumbnail(resolvedUrl) }

    // ------------------------------------------------------------ 대표 이미지 (og:image)

    /** 유튜브 영상의 기본 썸네일. oEmbed 가 thumbnail_url 을 주지 않아도 이 주소로 채운다. */
    fun youtubeThumbnail(url: String): String {
        val id = YouTubeUrl.videoId(url) ?: return ""
        return "https://img.youtube.com/vi/$id/hqdefault.jpg"
    }

    /**
     * HTML head 에서 대표 이미지 주소를 찾는다.
     * 우선순위: og:image:secure_url → og:image → twitter:image → twitter:image:src → link[rel=image_src].
     * 상대 주소는 [baseUrl] 기준으로 풀고, data:·svg 처럼 그릴 수 없는 값은 버린다.
     */
    fun extractImageUrl(html: String, baseUrl: String): String {
        if (html.isBlank()) return ""
        val candidates = ArrayList<String?>()
        for (key in IMAGE_META_KEYS) candidates += metaContent(html, key)
        candidates += linkImageSrc(html)
        return pickImageUrl(candidates, baseUrl)
    }

    /** 후보 중 처음으로 쓸 만한 이미지 주소. 없으면 빈 문자열. */
    fun pickImageUrl(candidates: List<String?>, baseUrl: String): String =
        candidates.asSequence()
            .mapNotNull { resolveImageUrl(it, baseUrl) }
            .firstOrNull()
            .orEmpty()

    /**
     * 상대 주소를 [baseUrl] 기준 절대 주소로 푼다. http(s) 가 아니거나, 이미지로 그릴 수 없는
     * 형식(data:·javascript:·svg) 이거나, 주소가 비어 있으면 null.
     */
    fun resolveImageUrl(raw: String?, baseUrl: String): String? {
        var value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        value = value
            .replace("&amp;", "&")
            .replace("&#38;", "&")
            .replace("&quot;", "\"")
            .trim()
            .trim('"', '\'')
        if (value.isEmpty()) return null
        val lower = value.lowercase()
        if (
            lower.startsWith("data:") || lower.startsWith("javascript:") ||
            lower.startsWith("about:") || lower.startsWith("blob:")
        ) {
            return null
        }
        val absolute = when {
            value.startsWith("//") -> (if (baseUrl.startsWith("https://", true)) "https:" else "http:") + value
            value.startsWith("http://", true) || value.startsWith("https://", true) -> value
            else -> runCatching { java.net.URI(baseUrl).resolve(value).toString() }.getOrNull() ?: return null
        }
        if (!absolute.startsWith("http://", true) && !absolute.startsWith("https://", true)) return null
        // 확장자가 svg 면 BitmapFactory 가 못 읽는다(깨진 아이콘 대신 아무것도 그리지 않는다).
        val path = absolute.substringAfter("://", "").substringBefore('?').substringBefore('#')
        if (path.endsWith(".svg", ignoreCase = true)) return null
        return cleanImageUrl(absolute)
    }

    /** 앞뒤 공백·따옴표만 정리하고 너무 긴 주소는 버린다. */
    private fun cleanImageUrl(value: String): String {
        val trimmed = value.trim().trim('"', '\'')
        if (trimmed.isEmpty() || trimmed.length > 1000) return ""
        if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) return ""
        return trimmed
    }

    private val IMAGE_META_KEYS = listOf(
        "og:image:secure_url",
        "og:image",
        "twitter:image",
        "twitter:image:src",
    )

    /** `<meta property="og:image" content="...">` 형태에서 content 를 찾는다(속성 순서 무관). */
    private fun metaContent(html: String, key: String): String? {
        for (tag in META_TAG.findAll(html)) {
            val text = tag.value
            val name = attr(text, "property") ?: attr(text, "name") ?: continue
            if (!name.equals(key, ignoreCase = true)) continue
            attr(text, "content")?.let { return it }
        }
        return null
    }

    /** `<link rel="image_src" href="...">` (속성 순서 무관). */
    private fun linkImageSrc(html: String): String? {
        for (tag in LINK_TAG.findAll(html)) {
            val text = tag.value
            val rel = attr(text, "rel") ?: continue
            if (!rel.split(' ', '\t').any { it.equals("image_src", ignoreCase = true) }) continue
            attr(text, "href")?.let { return it }
        }
        return null
    }

    private fun attr(tag: String, name: String): String? {
        val match = Regex(
            """\b${Regex.escape(name)}\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'>]+))""",
            RegexOption.IGNORE_CASE,
        ).find(tag) ?: return null
        val value = match.groupValues[1].ifEmpty { match.groupValues[2] }.ifEmpty { match.groupValues[3] }
        return value.takeIf { it.isNotBlank() }
    }

    private val META_TAG = Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val LINK_TAG = Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE)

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
