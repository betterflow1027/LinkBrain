package com.linkdeck.app.data

/**
 * 링크에 꽂는 4색 깃발 (라이트룸·아웃룩 스타일).
 *
 * `none` 은 깃발 없음, `red`·`blue`·`white` 는 각각 붉은·파란·하얀 깃발.
 * DB(`links.flag`)와 JSON 백업에는 [key] 문자열로 저장한다.
 */
enum class LinkFlag(val key: String, val label: String, val emoji: String) {
    NONE("none", "없음", ""),
    RED("red", "빨강", "🔴"),
    BLUE("blue", "파랑", "🔵"),
    WHITE("white", "하양", "⚪");

    /** 깃발이 꽂혀 있는지 (없음이 아닌지). */
    val isSet: Boolean get() = this != NONE

    companion object {
        /** 저장된 문자열 → 깃발. 모르는 값·빈 값은 [NONE]. */
        fun fromKey(value: String?): LinkFlag {
            val text = value?.trim().orEmpty()
            return entries.firstOrNull { it.key.equals(text, ignoreCase = true) } ?: NONE
        }

        /** 화면에서 고를 수 있는 순서(없음 먼저). */
        val choices: List<LinkFlag> get() = listOf(NONE, RED, BLUE, WHITE)
    }
}

/**
 * 별점(0~5)과 깃발을 다루는 규칙.
 *
 * 안드로이드에 의존하지 않아 JVM 테스트(`tests/Harness.kt`)로 확인한다.
 * DB 조회는 같은 규칙을 SQL(`LinkDatabase.query`)로 옮겨 쓰고, 정렬 문장도 여기서 만든다.
 */
object LinkMarks {

    const val MIN_RATING = 0
    const val MAX_RATING = 5

    /** 저장된 별점을 0~5 밖으로 나가지 않게 다듬는다. */
    fun normalizeRating(value: Int): Int = value.coerceIn(MIN_RATING, MAX_RATING)

    /**
     * 별을 눌렀을 때의 새 별점.
     * 지금과 같은 별을 다시 누르면 0(별점 없음)으로 되돌린다.
     */
    fun nextRating(current: Int, tapped: Int): Int {
        val value = normalizeRating(tapped)
        return if (value > 0 && value == normalizeRating(current)) 0 else value
    }

    /**
     * 예전 즐겨찾기(`is_favorite = 1`)를 별점으로 옮길 때의 값.
     * 이미 별점이 있으면 그 별점을 그대로 둔다.
     */
    fun ratingForFavorite(isFavorite: Boolean, currentRating: Int): Int {
        val current = normalizeRating(currentRating)
        return if (isFavorite && current == 0) MAX_RATING else current
    }

    /** `별점 N+` 조건. `excluded` 면 N 미만(제외)을 뜻한다. */
    fun matchesRating(rating: Int, minRating: Int?, excluded: Boolean = false): Boolean {
        if (minRating == null) return true
        val min = normalizeRating(minRating)
        val value = normalizeRating(rating)
        return if (excluded) value < min else value >= min
    }

    /** 포함·제외 깃발 조건. 포함이 비어 있으면 '모두', 제외는 항상 뺀다. */
    fun matchesFlag(flag: LinkFlag, include: Set<LinkFlag>, exclude: Set<LinkFlag>): Boolean {
        if (flag in exclude) return false
        return include.isEmpty() || flag in include
    }

    /** 밑줄 탭·저장된 필터 한 가지를 링크가 만족하는지. */
    fun matchesFilter(filter: LinkFilter, link: Link): Boolean = when (filter) {
        is LinkFilter.All -> true
        is LinkFilter.Stars -> link.rating > 0
        is LinkFilter.Flagged -> link.flag.isSet
        is LinkFilter.Unread -> !link.isRead
        is LinkFilter.AiSummary -> link.summaryText.isNotBlank()
        is LinkFilter.YouTube -> link.isYouTube
        is LinkFilter.BySource ->
            link.source == filter.source || link.sourceLabel.contains(filter.source, ignoreCase = true)
        is LinkFilter.ByCategory -> link.category == filter.category
    }

    /** 목록 정렬. SQL 의 ORDER BY 와 같은 순서를 돌려준다. */
    fun comparator(sort: LinkSort): Comparator<Link> = when (sort) {
        LinkSort.NEWEST -> compareByDescending<Link> { it.timestamp }.thenByDescending { it.id }
        LinkSort.OLDEST -> compareBy<Link> { it.timestamp }.thenBy { it.id }
        LinkSort.RATING_DESC -> compareByDescending<Link> { it.rating }
            .thenByDescending { it.timestamp }
            .thenByDescending { it.id }
    }

    /** `ORDER BY` 뒤에 그대로 붙는 문장. */
    fun sortClause(sort: LinkSort): String = when (sort) {
        LinkSort.NEWEST -> "timestamp DESC, id DESC"
        LinkSort.OLDEST -> "timestamp ASC, id ASC"
        LinkSort.RATING_DESC -> "rating DESC, timestamp DESC, id DESC"
    }

    /** 카드의 작은 별점 표시 문자열 (`★4`). 별점이 없으면 빈 문자열. */
    fun badge(rating: Int): String {
        val value = normalizeRating(rating)
        return if (value > 0) "★$value" else ""
    }
}
