package com.linkdeck.app.data

/**
 * 리다이렉트로 풀린 '진짜 주소'로 `url` 자체를 바꿀지 판단하고(1.8.0),
 * 같은 주소가 이미 보관함에 있어 행이 합쳐질 때 두 행을 합치는 규칙.
 *
 * - `share.google`, `t.co`, `bit.ly`, `naver.me` 같은 짧은 주소가 실제 목적지로 풀리면
 *   목적지를 정리([UrlUtils.normalize])해 `url` 로 삼는다. 짧은 주소는 보관함·백업에서 사라진다.
 * - 단, 리다이렉트가 **로그인·동의·차단/오류 벽**에서 끝났으면 원래 주소를 그대로 둔다.
 *   (계정 로그인 화면이나 "로봇 확인" 페이지를 링크로 저장하면 쓸모가 없다)
 * - 합쳐질 때는 사용자가 남긴 표시(별점·깃발·읽음·메모·요약·태그)를 잃지 않게 보수적으로 합친다.
 *
 * 안드로이드에 의존하지 않아 JVM 테스트(`tests/Harness.kt`)로 확인한다.
 */
object UrlCanonical {

    /** 짧은 주소(리다이렉트·단축) 호스트. DB v9 에서 이 주소의 링크를 다시 수집하게 만드는 데 쓴다. */
    val SHORTENER_HOSTS = listOf(
        "share.google", "search.app", "t.co", "bit.ly", "bitly.com", "tinyurl.com",
        "goo.gl", "lnk.to", "link.naver.com", "l.instagram.com", "l.facebook.com",
        "naver.me", "han.gl", "vo.la", "me2.do",
    )

    /** 이 주소가 짧은 주소(단축)인지. */
    fun isShortener(url: String): Boolean {
        val host = UrlUtils.domainOf(url)
        if (host.isEmpty()) return false
        return SHORTENER_HOSTS.any { host == it || host.endsWith(".$it") }
    }

    /** 로그인·인증 화면을 내려 주는 호스트. */
    private val WALL_HOSTS = listOf(
        "accounts.google.com", "consent.google.com", "consent.youtube.com", "accounts.youtube.com",
        "nid.naver.com", "login.naver.com", "auth.naver.com", "accounts.naver.com",
        "accounts.kakao.com", "kauth.kakao.com", "logins.daum.net", "login.daum.net",
        "login.microsoftonline.com", "login.live.com", "account.microsoft.com",
        "appleid.apple.com", "signin.aws.amazon.com", "passport.twitch.tv",
        "accounts.spotify.com", "login.yahoo.com", "auth.instagram.com",
    )

    /** 경로 한 칸이 이 중 하나면 로그인·동의·차단 화면으로 본다. */
    private val WALL_SEGMENTS = setOf(
        "login", "signin", "sign-in", "sign_in", "log-in", "logon", "logout",
        "auth", "oauth", "authorize", "consent", "checkpoint", "challenge",
        "captcha", "verify", "sorry", "blocked",
    )

    /** 페이지 제목에 이 말이 있으면 벽으로 본다. */
    private val WALL_TITLE_HINTS = listOf(
        "before you continue", "before continuing", "verify you are human",
        "unusual traffic", "captcha", "attention required", "access denied",
        "access blocked", "just a moment", "bot verification", "are you a robot",
        "로그인이 필요", "로그인 후", "본인 확인", "자동 입력 방지", "접근이 차단",
        "비정상적인 접근", "페이지를 찾을 수 없", "오류가 발생",
    )

    /** 주소에서 경로만 뽑는다(스킴·호스트·쿼리 제외). */
    private fun pathOf(url: String): String {
        val rest = url.trim().substringAfter("://", "")
        val noQuery = rest.substringBefore('?').substringBefore('#')
        return noQuery.substringAfter('/', "")
    }

    /** 이 주소가 로그인·동의·차단/오류 화면인지. [title] 은 그 페이지의 제목(있으면). */
    fun isWall(url: String, title: String = ""): Boolean {
        val target = url.trim()
        if (target.isEmpty()) return true
        val host = UrlUtils.domainOf(target)
        if (host.isEmpty()) return true
        if (WALL_HOSTS.any { host == it || host.endsWith(".$it") }) return true
        val segments = pathOf(target).lowercase().split('/', '?', '#').filter { it.isNotBlank() }
        if (segments.any { it in WALL_SEGMENTS }) return true
        val t = title.trim().lowercase()
        return t.isNotEmpty() && WALL_TITLE_HINTS.any { t.contains(it) }
    }

    /**
     * `url` 을 바꿀 목적지 주소. 바꾸지 않을 때(같은 주소·벽·아직 짧은 주소)는 null.
     */
    fun replacement(currentUrl: String, finalUrl: String, finalTitle: String = ""): String? {
        val current = UrlUtils.normalize(currentUrl)
        val target = UrlUtils.normalize(finalUrl)
        if (target.isBlank() || !target.startsWith("http", ignoreCase = true)) return null
        if (target == current) return null
        if (isWall(target, finalTitle)) return null
        // 리다이렉트가 아직 짧은 주소에 머물렀다면 그대로 둔다.
        if (MetadataHeuristics.isRedirectWrapper(target)) return null
        return target
    }

    /** 두 행이 같은 주소로 합쳐질 때 남길 값. [existing] 행(진짜 주소)이 살아남는다. */
    fun merge(existing: Link, incoming: Link): Link {
        val url = UrlUtils.normalize(existing.url).ifBlank { existing.url }
        val rating = maxOf(existing.rating, incoming.rating)
        val flag = if (existing.flag.isSet) existing.flag else incoming.flag
        val summarySource = when {
            existing.aiSummary.isNotBlank() -> existing
            incoming.aiSummary.isNotBlank() -> incoming
            else -> existing
        }
        val note = listOf(existing.note, incoming.note)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString("\n")
        val tags = (existing.tags + incoming.tags)
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
            .distinct()
        // 같은 글이면 먼저 저장한 시각을 남긴다(카드 순서가 갑자기 위로 튀지 않게).
        val timestamp = when {
            existing.timestamp.isBlank() -> incoming.timestamp
            incoming.timestamp.isBlank() -> existing.timestamp
            else -> minOf(existing.timestamp, incoming.timestamp)
        }
        val source = UrlUtils.sourceFromUrl(url).let { if (it == "기타") existing.source else it }
        val title = when {
            existing.title.isBlank() -> incoming.title
            MetadataHeuristics.isPlaceholderTitle(existing.title, url) &&
                incoming.title.isNotBlank() && !MetadataHeuristics.isPlaceholderTitle(incoming.title, url) ->
                incoming.title
            else -> existing.title
        }
        return existing.copy(
            url = url,
            domain = UrlUtils.domainOf(url).ifBlank { existing.domain },
            source = source,
            sourceLabel = existing.sourceLabel.ifBlank { incoming.sourceLabel },
            title = title,
            description = existing.description.ifBlank { incoming.description },
            imageUrl = existing.imageUrl.ifBlank { incoming.imageUrl },
            rating = rating,
            flag = flag,
            isRead = existing.isRead || incoming.isRead,
            note = note,
            tags = tags,
            category = when {
                existing.category.isBlank() || existing.category == "기타" -> incoming.category.ifBlank { existing.category }
                else -> existing.category
            },
            aiSummary = summarySource.aiSummary,
            summaryKind = summarySource.summaryKind,
            aiAt = maxOf(existing.aiAt, incoming.aiAt),
            playlistId = existing.playlistId.ifBlank { incoming.playlistId },
            timestamp = timestamp,
            date = timestamp.take(10).ifBlank { existing.date },
            resolvedUrl = "",
        )
    }
}
