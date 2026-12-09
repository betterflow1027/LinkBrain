package com.linkdeck.app.data

import java.text.SimpleDateFormat
import java.util.Locale

/**
 * `수집 오류 신고` 문구 만들기 (1.8.3).
 *
 * 사용자가 상세 화면·카드 메뉴에서 `수집 오류 신고` 를 누르면, 이 링크 한 건에 대해
 * 피클(또는 다른 앱)에게 그대로 보낼 수 있는 짧은 한국어 신고문을 만든다.
 * 공유창(`ACTION_SEND`)으로 넘기므로 앱이 직접 어디론가 보내지는 않는다.
 *
 * 원칙:
 *  - **이 링크에서 화면에 보이는 것만** 담는다. 메모·AI 요약·출처 이름·설정·API 키는 넣지 않는다.
 *  - 주소에 섞여 들어온 비밀값(api_key·token·secret·signature 등)은 값만 `***` 로 가린다([redactUrl]).
 *    주소 자체는 고쳐야 할 대상이므로 지우지 않는다.
 *  - 상태는 [FullReview]·[MetadataHeuristics] 와 같은 판정을 써서, 앱이 '미수집'으로 보는
 *    기준과 신고문이 어긋나지 않게 한다.
 *
 * 안드로이드에 의존하지 않아 JVM 테스트(`tests/Harness.kt`)로 확인한다.
 */
object ErrorReport {

    /** 공유할 본문의 첫 줄. */
    const val HEADER: String = "[LinkDeck 수집 오류 신고]"

    /** 공유 제목(EXTRA_SUBJECT). 메일·메신저 목록에 보이는 줄. */
    const val SUBJECT: String = "[LinkDeck] 수집 오류 신고"

    /** 공유창 제목. */
    const val CHOOSER_TITLE: String = "피클로 오류 신고 보내기"

    /** 제목이 비었을 때 신고문에 쓰는 말. */
    const val NO_TITLE: String = "(없음)"

    /** 신고문에 넣는 제목 최대 길이. 아주 긴 페이지 제목이 본문을 덮지 않게 자른다. */
    private const val TITLE_LIMIT = 200

    /** 가려야 하는 질의 파라미터 이름(영숫자만 남긴 소문자). */
    private val SECRET_PARAM_NAMES = setOf(
        "key", "apikey", "token", "secret", "password", "passwd", "pwd",
        "sig", "signature", "credential", "credentials", "auth",
    )

    /** 값이 비밀값으로 보이는 파라미터 이름 조각. */
    private val SECRET_PARAM_PARTS = listOf(
        "apikey", "token", "secret", "password", "passwd", "credential", "signature", "authkey",
    )

    /**
     * 신고문 전체.
     * @param appVersion `1.8.3` 처럼 앱 정보 화면에 보이는 버전 이름.
     */
    fun build(link: Link, appVersion: String): String {
        val address = redactUrl(link.url).ifBlank { "(없음)" }
        val finalAddress = redactUrl(link.resolvedUrl)
        val lines = mutableListOf(
            HEADER,
            "- 앱 버전: ${appVersion.trim().ifBlank { "?" }}",
            "- 주소: $address",
        )
        if (finalAddress.isNotBlank() && finalAddress != address) lines += "- 최종 주소: $finalAddress"
        lines += "- 현재 제목: ${titleText(link)}"
        lines += "- 도메인: ${link.domainLabel.ifBlank { "?" }}"
        lines += "- 썸네일: ${if (link.hasImage) "있음" else "없음"}"
        lines += "- 수집: ${fetchText(link)}"
        lines += "- 상태: ${status(link)}"
        return lines.joinToString("\n")
    }

    /** 신고문에 쓸 제목. 비었으면 [NO_TITLE], 여러 줄·긴 제목은 한 줄로 정리한다. */
    fun titleText(link: Link): String {
        val clean = link.title.replace(Regex("[\\r\\n\\t]+"), " ").replace(Regex(" {2,}"), " ").trim()
        if (clean.isEmpty()) return NO_TITLE
        return if (clean.length > TITLE_LIMIT) clean.take(TITLE_LIMIT).trimEnd() + "…" else clean
    }

    /** 상태 한 줄. 문제가 없으면 `수집됨 (문제 없음)`. */
    fun status(link: Link): String =
        issues(link).joinToString(" · ").ifBlank { "수집됨 (문제 없음)" }

    /** 이 링크에서 앱이 '덜 채워졌다'고 보는 항목들. [FullReview] 의 판정과 같은 기준을 쓴다. */
    fun issues(link: Link): List<String> {
        val out = mutableListOf<String>()
        val title = link.title.trim()
        val domain = link.domain.trim()
        when {
            title.isEmpty() -> out += "제목 미수집"
            domain.isNotEmpty() && title.equals(domain, ignoreCase = true) -> out += "도메인만 제목으로 남음"
            MetadataHeuristics.isUrlLike(title) -> out += "주소가 제목으로 남음"
            !FullReview.hasRealTitle(link) -> out += "껍데기 제목"
        }
        if (link.imageUrl.isBlank()) out += "썸네일 없음"
        if (isUnresolvedShort(link)) out += "단축 주소 미해결"
        return out
    }

    /**
     * 단축 주소가 진짜 주소로 풀리지 않고 남았는지.
     * 진짜 주소([Link.resolvedUrl])가 있으면 앱은 그쪽을 열므로 문제로 보지 않는다.
     * 1.8.4 부터는 Threads `/share/...` 공유 주소도 풀리지 않은 짧은 주소로 본다.
     */
    fun isUnresolvedShort(link: Link): Boolean {
        val resolved = link.resolvedUrl
        if (resolved.isNotBlank() && isShortAddress(resolved)) return true
        return resolved.isBlank() && isShortAddress(link.url)
    }

    /**
     * 리다이렉트만 하는 짧은 주소인지([UrlCanonical]·[MetadataHeuristics] 와 같은 목록).
     * Threads 공유 주소는 [FullReview.isUnresolvedShare] 에 맡겨, 글 주소로 풀린 링크를 문제로 보지 않는다.
     */
    private fun isShortAddress(url: String): Boolean =
        url.isNotBlank() && (
            UrlCanonical.isShortener(url) ||
                MetadataHeuristics.isRedirectWrapper(url) ||
                FullReview.isUnresolvedShare(url)
            )

    /** 수집 시각 한 줄. 아직 시도하지 않았거나, 썸네일 재시도 실패 기록이 있으면 함께 적는다. */
    fun fetchText(link: Link): String {
        if (link.fetchedAt <= 0L) return "아직 시도 안 함"
        val base = formatStamp(link.fetchedAt)
        return if (link.imageTriedAt > 0L) "$base (썸네일 재시도 실패 기록 있음)" else base
    }

    private fun formatStamp(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.KOREA).format(java.util.Date(millis))

    /**
     * 주소에 섞인 비밀값을 가린다(`?api_key=abc123` → `?api_key=***`).
     * 주소·경로·나머지 파라미터는 그대로 두어 신고 대상이 무엇인지 남긴다.
     * `user:pass@host` 형태의 계정 정보도 지운다.
     */
    fun redactUrl(raw: String): String {
        val url = raw.trim()
        if (url.isEmpty()) return ""
        val hash = url.indexOf('#')
        val fragment = if (hash >= 0) url.substring(hash) else ""
        val withoutFragment = if (hash >= 0) url.substring(0, hash) else url
        val q = withoutFragment.indexOf('?')
        val base = if (q >= 0) withoutFragment.substring(0, q) else withoutFragment
        val query = if (q >= 0) withoutFragment.substring(q + 1) else ""
        val safeBase = stripUserInfo(base)
        if (query.isEmpty()) return safeBase + fragment
        val safeQuery = query.split("&").joinToString("&") { pair ->
            val eq = pair.indexOf('=')
            if (eq <= 0) {
                pair
            } else {
                val name = pair.substring(0, eq)
                if (isSecretParam(name)) "$name=***" else pair
            }
        }
        return "$safeBase?$safeQuery$fragment"
    }

    private fun isSecretParam(name: String): Boolean {
        val normalized = name.lowercase().filter { it.isLetterOrDigit() }
        if (normalized.isEmpty()) return false
        if (normalized in SECRET_PARAM_NAMES) return true
        if (normalized.endsWith("key")) return true
        return SECRET_PARAM_PARTS.any { normalized.contains(it) }
    }

    /** `https://user:pass@host/path` 의 계정 정보를 지운다. */
    private fun stripUserInfo(url: String): String {
        val scheme = url.indexOf("://")
        if (scheme < 0) return url
        val hostStart = scheme + 3
        val at = url.indexOf('@', hostStart)
        if (at < 0) return url
        val slash = url.indexOf('/', hostStart)
        if (slash in 0 until at) return url
        return url.substring(0, hostStart) + url.substring(at + 1)
    }
}
