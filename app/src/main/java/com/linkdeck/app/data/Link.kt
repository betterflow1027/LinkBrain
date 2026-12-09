package com.linkdeck.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** 저장된 링크 한 건. */
data class Link(
    val id: String,
    val url: String,
    val date: String,
    val timestamp: String,
    val title: String,
    val source: String,
    val category: String,
    val domain: String,
    val sourceLabel: String = "",
    val tags: List<String> = emptyList(),
    val note: String = "",
    /** 별점 0~5. 0 은 별점 없음. */
    val rating: Int = 0,
    /** 4색 깃발(없음·빨강·파랑·하양). */
    val flag: LinkFlag = LinkFlag.NONE,
    val isRead: Boolean = false,
    val resolvedUrl: String = "",
    val description: String = "",
    /** og:image 등 페이지 대표 이미지 주소. 없으면 빈 문자열. */
    val imageUrl: String = "",
    /** 대표 이미지를 찾아봤지만 없었던 시각. 0 이면 아직 찾아보지 않음(1.8.1). */
    val imageTriedAt: Long = 0L,
    val fetchedAt: Long = 0L,
    /** AI 가 만든 한 줄 요약 (ai_summary) */
    val aiSummary: String = "",
    /** AI 분류를 마지막으로 적용한 시각. 0 이면 아직 AI 로 분류하지 않음. */
    val aiAt: Long = 0L,
    /** ai_summary 의 종류: ""(없음) · "ai"(AI 분류 요약) · "youtube"(유튜브 핵심 요약) */
    val summaryKind: String = "",
    /**
     * 어떤 유튜브 재생목록(RSS)에서 들어온 영상인지(1.8.0).
     * 재생목록을 거치지 않고 저장된 링크는 빈 문자열.
     */
    val playlistId: String = "",
) {
    val hasTitle: Boolean get() = title.isNotBlank()

    /** 예전 즐겨찾기 표시. 별점이 1점 이상이면 즐겨찾기로 본다(1.6.0 이하 호환). */
    val isFavorite: Boolean get() = rating > 0

    /** 카드에 보여줄 요약: AI 요약이 있으면 그것, 없으면 페이지 설명. */
    val summaryText: String get() = aiSummary.ifBlank { description }

    /** 카드 3줄에 넣을 한 줄 요약. 여러 줄 유튜브 요약은 첫 문장만 남긴다. */
    val summaryOneLine: String
        get() = summaryText
            .replace(Regex("\\s+"), " ")
            .removePrefix("[핵심] ")
            .trim()

    val isYouTubeSummary: Boolean get() = summaryKind == "youtube"

    /** 목록·격자에서 썸네일을 그릴 수 있는지(빈 문자열이면 아무 자리도 차지하지 않는다). */
    val hasImage: Boolean get() = imageUrl.isNotBlank()

    val isYouTube: Boolean get() = YouTubeUrl.isYouTube(openUrl)

    /** 뱃지에 쓸 이름: '출처: ○○' 로 저장된 원래 이름이 있으면 그걸 우선. */
    val badgeLabel: String get() = sourceLabel.ifBlank { source }

    /** 실제로 열 주소: 리다이렉트를 따라간 최종 주소가 있으면 그쪽. */
    val openUrl: String get() = resolvedUrl.ifBlank { url }

    val domainLabel: String
        get() = if (resolvedUrl.isNotBlank()) UrlUtils.domainOf(resolvedUrl) else domain

    val shortTimestamp: String
        get() {
            val parts = timestamp.split(" ")
            if (parts.size != 2) return timestamp
            val (d, t) = parts
            val now = Calendar.getInstance()
            val year = d.take(4)
            val monthDay = if (d.length >= 10) d.substring(5).replace('-', '.') else d
            return if (year == now.get(Calendar.YEAR).toString()) "$monthDay $t" else "${year.take(2)}.$monthDay $t"
        }

    val shortDate: String
        get() = date.take(10).replace('-', '.')

    companion object {
        fun placeholderTitle(link: Link): String = link.domain
    }

    fun notePreview(): String = note.replace(Regex("\\s+"), " ").trim()

    /** 카드에 보여줄 태그 문자열 */
    fun tagLine(max: Int = 4): String =
        tags.take(max).joinToString("  ") { "#$it" }
}

/** 화면 상단 요약 숫자 */
data class LinkCounts(
    val total: Int = 0,
    val unread: Int = 0,
    /** 별점이 있는 링크 수 ('별점' 탭) */
    val rated: Int = 0,
    /** 깃발이 꽂힌 링크 수 ('깃발' 탭) */
    val flagged: Int = 0,
    /** AI·유튜브 요약이 있는 링크 수 ('AI 요약' 탭) */
    val summarized: Int = 0,
)

/** AI 분류 결과를 DB 에 반영할 때 쓰는 값. */
data class AiUpdate(
    val id: String,
    val category: String,
    val tags: List<String>,
    val summary: String,
)

/** AI 일괄 분류 대상. */
enum class AiScope(val label: String) {
    /** 카테고리가 '기타'이고 제목이 있는 링크 */
    UNCLASSIFIED("미분류(기타)·제목 있는 링크"),

    /** 보관함 전체 */
    ALL("전체 링크"),
}

/** 보관함에 새로 넣을 링크 (.txt 가져오기·공유하기·재생목록 동기화 공통). */
data class NewLink(
    val url: String,
    val title: String,
    val source: String,
    val sourceLabel: String,
    val domain: String,
    val category: String,
    val tags: List<String>,
    val timestamp: String,
    /** 대표 이미지가 이미 알려진 경우(재생목록 RSS 썸네일). 없으면 빈 문자열. */
    val imageUrl: String = "",
    /** 재생목록 RSS 로 들어온 영상이면 그 재생목록 ID(1.8.0). */
    val playlistId: String = "",
)

/** 목록 정렬. 마지막 값은 1.7.0 에서 더한 '별점 높은 순'. */
enum class LinkSort(val key: String, val label: String) {
    NEWEST("newest", "최신순"),
    OLDEST("oldest", "오래된순"),
    RATING_DESC("rating", "별점 높은 순");

    companion object {
        fun fromKey(key: String?): LinkSort = entries.firstOrNull { it.key == key } ?: NEWEST
    }
}

/** 한 번의 조회 조건. */
data class LinkQuery(
    val filter: LinkFilter = LinkFilter.All,
    val search: String = "",
    val sort: LinkSort = LinkSort.NEWEST,
    val includeDomains: Set<String> = emptySet(),
    val excludeDomains: Set<String> = emptySet(),
    val includeCategories: Set<String> = emptySet(),
    val excludeCategories: Set<String> = emptySet(),
    /** `별점 N+` 조건. null 이면 별점 조건 없음. */
    val minRating: Int? = null,
    /** true 면 `별점 N+` 를 반대로(N 미만) 적용한다. */
    val minRatingExcluded: Boolean = false,
    val includeFlags: Set<LinkFlag> = emptySet(),
    val excludeFlags: Set<LinkFlag> = emptySet(),
    /** 유튜브 탭에서 고른 재생목록. null 이면 그 탭의 모든 유튜브 링크. */
    val playlistId: String? = null,
) {
    val descending: Boolean get() = sort != LinkSort.OLDEST
}

/** 필터 종류 */
sealed class LinkFilter(val label: String) {
    data object All : LinkFilter("전체")
    /** 별점이 1점 이상인 링크만. */
    data object Stars : LinkFilter("별점")
    /** 깃발이 꽂힌 링크만. */
    data object Flagged : LinkFilter("깃발")
    data object Unread : LinkFilter("안 읽음")
    /** AI·유튜브 요약이 있는 링크만. */
    data object AiSummary : LinkFilter("AI 요약")
    /** 유튜브 링크만 모아 보는 전용 탭(1.8.0). 재생목록 선택은 [LinkQuery.playlistId]. */
    data object YouTube : LinkFilter("유튜브")
    data class BySource(val source: String) : LinkFilter(source)
    data class ByCategory(val category: String) : LinkFilter(category)

    val key: String
        get() = when (this) {
            is All -> "all"
            is Stars -> "rating"
            is Flagged -> "flag"
            is Unread -> "unread"
            is AiSummary -> "ai"
            is YouTube -> "youtube"
            is BySource -> "src:$source"
            is ByCategory -> "cat:$category"
        }
}

/** 도메인 칩의 3단계 상태 */
enum class DomainState { None, Include, Exclude }

/** 카드에 붙는 짧은 날짜 (예: 12.08) */
fun formatShortDate(timestamp: String, withYear: Boolean = false): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.KOREA)
    val parsed = runCatching { sdf.parse(timestamp) }.getOrNull() ?: return timestamp
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { time = parsed }
    return if (withYear || cal.get(Calendar.YEAR) != now.get(Calendar.YEAR)) {
        SimpleDateFormat("yy.MM.dd HH:mm", Locale.KOREA).format(parsed)
    } else {
        SimpleDateFormat("MM.dd HH:mm", Locale.KOREA).format(parsed)
    }
}
