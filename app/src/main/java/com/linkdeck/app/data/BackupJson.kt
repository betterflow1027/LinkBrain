package com.linkdeck.app.data

/**
 * JSON 백업 파일 해석. 안드로이드에 의존하지 않아 JVM 테스트 하네스로 검증한다.
 * 형식:
 * `{ "app": "LinkDeck", "format": "linkdeck-backup", "version": 2, "count": N, "items": [ … ] }`
 */
data class BackupLink(
    val url: String,
    val title: String = "",
    val date: String = "",
    val timestamp: String = "",
    val source: String = "기타",
    val sourceLabel: String = "",
    val domain: String = "",
    val category: String = "기타",
    val tags: List<String> = emptyList(),
    val note: String = "",
    /** 별점 0~5 (1.7.0). 예전 백업은 `isFavorite: true` 를 5점으로 읽는다. */
    val rating: Int = 0,
    /** 4색 깃발 (1.7.0). 없으면 `none`. */
    val flag: LinkFlag = LinkFlag.NONE,
    /** 1.6.0 이하 백업의 즐겨찾기 값. [rating] 이 없을 때만 쓴다. */
    val isFavorite: Boolean = false,
    val isRead: Boolean = false,
    val resolvedUrl: String = "",
    val description: String = "",
    /** og:image 등 페이지 대표 이미지 주소 (없으면 빈 문자열). */
    val imageUrl: String = "",
    val aiSummary: String = "",
    val summaryKind: String = "",
    /** 재생목록 RSS 로 들어온 영상이면 그 재생목록 ID (1.8.0). 예전 백업에는 없다. */
    val playlistId: String = "",
)

object BackupJson {

    const val APP = "LinkDeck"
    const val FORMAT = "linkdeck-backup"

    /** JSON 백업 파일인지. 아니면 .txt 로 넘긴다. */
    fun looksLikeBackup(text: String): Boolean {
        val head = text.trimStart().take(2_000)
        if (!head.startsWith("{")) return false
        val hasApp = head.contains("\"app\"") && head.contains(APP)
        val hasFormat = head.contains(FORMAT)
        val hasItems = head.contains("\"items\"") || head.contains("\"links\"")
        return (hasApp || hasFormat) && hasItems
    }

    /** 백업 JSON 을 링크 목록으로. 백업 형식이 아니면 null. */
    fun parse(text: String): List<BackupLink>? {
        if (!looksLikeBackup(text)) return null
        val root = MiniJson.parse(text) as? Map<*, *> ?: return null
        val items = (root["items"] as? List<*>)
            ?: (root["links"] as? List<*>)
            ?: return null
        val out = ArrayList<BackupLink>()
        for (entry in items) {
            val map = entry as? Map<*, *> ?: continue
            val url = (map["url"] as? String)?.trim().orEmpty()
            if (url.isEmpty() || !url.startsWith("http", ignoreCase = true)) continue
            val tags = (map["tags"] as? List<*>)
                ?.mapNotNull { it as? String }
                ?.map { it.trim().removePrefix("#") }
                ?.filter { it.isNotBlank() }
                .orEmpty()
            out += BackupLink(
                url = url,
                title = str(map, "title"),
                date = str(map, "date"),
                timestamp = str(map, "timestamp"),
                source = str(map, "source").ifBlank { "기타" },
                sourceLabel = str(map, "sourceLabel"),
                domain = str(map, "domain"),
                category = str(map, "category").ifBlank { "기타" },
                tags = tags,
                note = str(map, "note"),
                rating = ratingOf(map),
                flag = LinkFlag.fromKey(str(map, "flag")),
                isFavorite = bool(map, "isFavorite"),
                isRead = bool(map, "isRead"),
                resolvedUrl = str(map, "resolvedUrl"),
                description = str(map, "description"),
                imageUrl = str(map, "imageUrl"),
                aiSummary = str(map, "aiSummary"),
                summaryKind = str(map, "summaryKind"),
                playlistId = str(map, "playlistId"),
            )
        }
        return out
    }

    private fun str(map: Map<*, *>, key: String): String = (map[key] as? String)?.trim().orEmpty()

    /**
     * 별점 읽기.
     * - `rating` 이 있으면 0~5 로 다듬어 쓴다.
     * - 없으면 예전 백업의 `isFavorite: true` 를 5점으로 본다(1.6.0 이하 백업 호환).
     */
    private fun ratingOf(map: Map<*, *>): Int {
        val raw = map["rating"]
        val parsed = when (raw) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull()
            else -> null
        }
        if (parsed != null) return LinkMarks.normalizeRating(parsed)
        return LinkMarks.ratingForFavorite(bool(map, "isFavorite"), 0)
    }

    private fun bool(map: Map<*, *>, key: String): Boolean = when (val value = map[key]) {
        is Boolean -> value
        is Number -> value.toInt() != 0
        is String -> value.equals("true", ignoreCase = true) || value == "1"
        else -> false
    }
}
