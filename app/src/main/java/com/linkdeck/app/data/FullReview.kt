package com.linkdeck.app.data

/**
 * 보관함 **전체**를 한 번에 검토(제목·최종 주소·썸네일 채우기)할 때의 규칙만 모아 둔 곳 (1.8.1).
 *
 * 1.8.0 까지는 앱을 열 때마다 40건씩만 받아, 링크가 수백 개인 보관함은 몇 번을 열어도
 * 미수집 링크가 남았다. 1.8.1 부터는
 *  - 검토할 후보를 **한 번에** 뽑고([selectForReview]),
 *  - 그 목록을 40건 묶음으로 나눠 **끝까지** 한 번씩만 확인한다([batches]).
 * 후보 목록을 한 번 뽑아 두고 다시 묻지 않으므로, 실패하는 링크가 있어도 같은 링크를
 * 몇 번이고 다시 잡는 일(무한 반복)이 생기지 않는다.
 *
 * 1.8.4 부터는 Threads `/share/...` 공유 주소도 '아직 풀리지 않은 짧은 주소'로 본다
 * ([isUnresolvedShare]). 단, 제목·썸네일을 이미 받아 두었으면 다시 잡지 않는다 — 공유 주소가
 * 글 주소로 바뀌지 않아도 보여 줄 것은 다 있는 링크를 앱을 열 때마다 다시 열 이유가 없다.
 *
 * 1.8.8 부터는 자동 검토도 로그인 벽·차단/오류 화면의 껍데기 제목([placeholderWhere])을 후보로
 * 본다. 한 번 실패하면 `image_tried_at` 이 남아 다음 회차에서는 빠지므로 반복되지 않는다.
 *
 * 실패한 링크는 그 회차에 `fetched_at`·`image_tried_at` 을 남겨([LinkDatabase.markFetched] 등)
 * 다음 자동 검토에서는 빠지고, 사용자가 ⋮ → `미수집 제목·썸네일 채우기` 를 누를 때만 다시 잡힌다.
 *
 * 안드로이드에 의존하지 않아 JVM 테스트(`tests/Harness.kt`)로 확인한다.
 */
object FullReview {

    /** 짧은 주소(리다이렉트 껍데기) 호스트. `share.google`·`search.app`·`t.co`·`naver.me`·`bit.ly` 등. */
    val SHORTENER_HOSTS: List<String> = UrlCanonical.SHORTENER_HOSTS

    /**
     * 자동 검토(앱을 열 때·가져오기 직후)에서 다시 잡을 후보 조건.
     * 이미 한 번 실패한 링크(`image_tried_at <> 0`)는 이번 회차에서 빠진다.
     */
    private fun autoWhere(): String =
        "fetched_at = 0" +
            " OR ((TRIM(title) = '' OR TRIM(image_url) = '' OR ${placeholderWhere()}" +
            " OR ${wrapperWhere()} OR ${shareWhere()})" +
            " AND image_tried_at = 0)"

    /**
     * 수동 검토(⋮ → `미수집 제목·썸네일 채우기`)에서 다시 잡을 후보 조건.
     * 실패 기록과 상관없이 제목·썸네일이 비었거나, 껍데기·주소·도메인 제목이 남았거나,
     * 짧은 주소로 남은 링크를 모두 포함한다.
     */
    private fun manualWhere(): String =
        "fetched_at = 0" +
            " OR TRIM(title) = ''" +
            " OR TRIM(image_url) = ''" +
            " OR (domain <> '' AND LOWER(TRIM(title)) = LOWER(domain))" +
            " OR TRIM(title) LIKE 'http%'" +
            " OR ${placeholderWhere()}" +
            " OR ${wrapperWhere()}" +
            " OR ${shareWhere()}"

    /** 껍데기 제목(로그인·차단·리다이렉트)이 남은 링크를 DB 에서 골라 내는 LIKE 조건. */
    private fun placeholderWhere(): String =
        MetadataHeuristics.PLACEHOLDER_TITLES
            .map { it.replace("'", "''") }
            .joinToString(" OR ") { "LOWER(TRIM(title)) = '$it'" }
            .let { "($it)" }

    /**
     * DB 조회에 쓰는 WHERE 절. 넉넉히(상위 집합으로) 고른 뒤 정확한 판단은
     * [selectForReview] 가 한다. SQL 에서 LIKE 로 훑을 수 없는 판단(껍데기 제목·짧은 주소 판정)은
     * 코틀린 쪽에서 하기 때문이다.
     */
    fun whereSql(includeFailed: Boolean): String =
        if (includeFailed) manualWhere() else autoWhere()

    /** 짧은 주소를 DB 에서 대략 걸러 내는 LIKE 조건. */
    private fun wrapperWhere(): String =
        SHORTENER_HOSTS
            .flatMap { host -> listOf("%://$host%", "%://www.$host%") }
            .joinToString(" OR ") { pattern ->
                "(url LIKE '$pattern' OR resolved_url LIKE '$pattern')"
            }

    /**
     * Threads `/share/...` 공유 주소를 DB 에서 대략 걸러 내는 LIKE 조건(1.8.4).
     * 진짜로 다시 잡을지는 [isUnresolvedShare]·[needsWork] 가 코틀린 쪽에서 판단한다.
     */
    private fun shareWhere(): String =
        THREADS_HOSTS
            .flatMap { host -> listOf("%://$host/share/%", "%://www.$host/share/%") }
            .joinToString(" OR ") { pattern ->
                "(url LIKE '$pattern' OR resolved_url LIKE '$pattern')"
            }
            .let { "($it)" }

    /** Threads 도메인 표기. 공유 주소(`/share/...`)를 DB 에서 골라 낼 때 쓴다. */
    private val THREADS_HOSTS = listOf("threads.com", "threads.net")

    /** 이 주소가 리다이렉트 껍데기(짧은 주소)인지. */
    fun isWrapper(url: String): Boolean =
        url.isNotBlank() && (UrlCanonical.isShortener(url) || MetadataHeuristics.isRedirectWrapper(url))

    private fun isWrapper(link: Link): Boolean =
        isWrapper(link.url) || (link.resolvedUrl.isNotBlank() && isWrapper(link.resolvedUrl))

    /**
     * Threads `/share/...` 처럼 아직 글 주소로 풀리지 않은 공유 주소인지(1.8.4).
     * 공유 주소에는 글쓴이·글 번호가 없어 [MetadataHeuristics.threadsCanonicalUrl] 이 빈 값을 준다.
     */
    fun isUnresolvedShare(url: String): Boolean =
        url.isNotBlank() && MetadataHeuristics.isThreadsShareUrl(url) &&
            MetadataHeuristics.threadsCanonicalUrl(url).isBlank()

    /**
     * 공유 주소는 아직 글 주소가 아니지만, 제목·썸네일을 이미 받았으면 다시 잡을 것이 없다.
     * (받은 것이 없을 때만 검토 대상 — 같은 요청을 앱을 열 때마다 반복하지 않게.)
     */
    private fun needsShareWork(link: Link): Boolean {
        val share = isUnresolvedShare(link.url) || isUnresolvedShare(link.resolvedUrl)
        if (!share) return false
        return !hasRealTitle(link) || link.imageUrl.isBlank()
    }

    /** 카드에 보여줄 만한 진짜 제목이 있는지. 비었거나, 껍데기·주소·도메인 그 자체면 없다고 본다. */
    fun hasRealTitle(link: Link): Boolean {
        val title = link.title.trim()
        if (title.isEmpty()) return false
        if (MetadataHeuristics.isPlaceholderTitle(title, link.openUrl)) return false
        if (MetadataHeuristics.isUrlLike(title)) return false
        if (link.domain.isNotBlank() && title.equals(link.domain, ignoreCase = true)) return false
        return true
    }

    /** 아직 다 채우지 못한 링크인지(남은 미수집 수를 셀 때 쓴다). */
    fun isIncomplete(link: Link): Boolean =
        link.fetchedAt == 0L || isWrapper(link) || needsShareWork(link) ||
            !hasRealTitle(link) || link.imageUrl.isBlank()

    /**
     * 이번 검토에서 확인할 링크인지.
     * @param includeFailed true 면 예전에 실패한 링크도 다시 잡는다(수동 채우기).
     */
    fun needsWork(link: Link, includeFailed: Boolean = false): Boolean {
        if (link.fetchedAt == 0L) return true
        if (includeFailed) return isWrapper(link) || needsShareWork(link) || !hasRealTitle(link) || link.imageUrl.isBlank()
        // 자동 검토: 이번 회차에서 이미 실패 표시를 남긴 링크는 다시 잡지 않는다(반복 방지).
        if (link.imageTriedAt != 0L) return false
        return isWrapper(link) || needsShareWork(link) || !hasRealTitle(link) || link.imageUrl.isBlank()
    }

    /** 검토 후보를 정렬한다. 제목이 비어 있는 링크를 먼저, 그다음 최신순(1.8.0 의 조회 순서와 같다). */
    fun selectForReview(links: List<Link>, includeFailed: Boolean = false): List<Link> =
        links
            .filter { needsWork(it, includeFailed) }
            .sortedWith(
                compareByDescending<Link> { it.title.isBlank() }
                    .thenByDescending { it.timestamp }
                    .thenByDescending { it.id },
            )

    /**
     * 한 번의 검토에서 확인할 순서 목록을 묶음으로 나눈다.
     * 목록이 고정되어 있으므로 모두 실패해도 묶음 수만큼만 돌고 끝난다(무한 반복 없음).
     */
    fun <T> batches(items: List<T>, size: Int): List<List<T>> =
        if (items.isEmpty()) emptyList() else items.chunked(size.coerceAtLeast(1))

    /** 진행 표시줄 문구. */
    fun progressText(done: Int, total: Int): String = "전체 검토 중 $done / $total"

    /** 끝났을 때 안내 문구. */
    fun doneMessage(improved: Int, remaining: Int): String =
        "전체 검토 완료: ${improved}건 보완 완료 (남은 미수집 ${remaining}건)"
}
