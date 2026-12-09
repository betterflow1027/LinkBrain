package com.linkdeck.app.data

/**
 * 유튜브 탭(1.8.0)에서 쓰는 재생목록별 보기 규칙.
 *
 * - 재생목록을 고르지 않으면 그 탭의 유튜브 링크 전부.
 * - 재생목록을 고르면 `playlist_id` 가 같은 링크만.
 *
 * SQL(`LinkDatabase.query`)과 JVM 테스트가 같은 조건을 쓰도록 문장도 여기서 만든다.
 * 안드로이드에 의존하지 않는다.
 */
object PlaylistLibrary {

    /** 재생목록 ID 를 담는 컬럼 이름(DB v9). */
    const val COLUMN = "playlist_id"

    /**
     * 유튜브 탭의 '유튜브 링크만' 조건.
     * 최종 주소(resolved_url)로 풀린 경우도 있으므로 두 주소를 함께 본다.
     */
    fun youtubeClause(): String =
        "(url LIKE '%youtube.com%' OR url LIKE '%youtu.be%' " +
            "OR resolved_url LIKE '%youtube.com%' OR resolved_url LIKE '%youtu.be%')"

    /**
     * 고른 재생목록 조건. 고르지 않았으면 null(조건 없음).
     * 돌려주는 Pair 는 (WHERE 조각, ? 에 차례로 넣을 값).
     */
    fun filterClause(playlistId: String?): Pair<String, List<String>>? {
        val id = playlistId?.trim().orEmpty()
        if (id.isEmpty()) return null
        return "$COLUMN = ?" to listOf(id)
    }

    /** 링크가 고른 재생목록에 속하는지. 고르지 않았으면 모두 통과. */
    fun matches(link: Link, playlistId: String?): Boolean {
        val id = playlistId?.trim().orEmpty()
        return id.isEmpty() || link.playlistId == id
    }

    /** 목록에서 고른 재생목록만 남긴다(순서 유지). */
    fun filter(links: List<Link>, playlistId: String?): List<Link> =
        if (playlistId.isNullOrBlank()) links else links.filter { matches(it, playlistId) }

    /** 재생목록 ID 별 링크 수(탭 알약에 숫자를 붙일 때). */
    fun counts(links: List<Link>): Map<String, Int> {
        val result = LinkedHashMap<String, Int>()
        for (link in links) {
            val id = link.playlistId
            if (id.isBlank()) continue
            result[id] = (result[id] ?: 0) + 1
        }
        return result
    }

    /**
     * 이미 저장된 링크에 재생목록 ID 를 채워 넣을지 판단한다.
     * 같은 영상이 재생목록 동기화로 다시 들어왔을 때, `playlist_id` 가 비어 있으면 그 재생목록을 적는다.
     */
    fun shouldBackfill(existingPlaylistId: String, incomingPlaylistId: String): Boolean =
        existingPlaylistId.isBlank() && incomingPlaylistId.isNotBlank()
}
