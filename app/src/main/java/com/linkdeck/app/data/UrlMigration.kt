package com.linkdeck.app.data

/**
 * 이미 저장된 링크의 주소를 지금의 규칙([UrlUtils.normalize])으로 다시 정리하고,
 * 그 결과 같은 글이 된 중복 링크를 하나로 합치는 계산.
 *
 * DB 는 건드리지 않고 "어느 행을 지우고, 남길 행에 무엇을 쓸지"([Plan])만 만든다.
 * 실제 저장은 [LinkDatabase] 가 한 트랜잭션에서 한다. 계산이 순수 Kotlin 이라
 * 폰 없이 JVM 테스트(tests/Harness.kt)에서 같은 규칙을 확인할 수 있다.
 *
 * 한 번 적용한 뒤 다시 계산하면 빈 [Plan] 이 나온다(같은 계산을 두 번 해도 안전).
 */
object UrlMigration {

    /** `links` 테이블 한 행 가운데 이사에 필요한 값만. */
    data class Row(
        val id: String,
        val url: String,
        val date: String = "",
        val timestamp: String = "",
        val title: String = "",
        val category: String = "기타",
        val domain: String = "",
        val tags: List<String> = emptyList(),
        val note: String = "",
        val isFavorite: Boolean = false,
        val isRead: Boolean = false,
        val resolvedUrl: String = "",
        val description: String = "",
        val fetchedAt: Long = 0L,
        val aiSummary: String = "",
        val aiAt: Long = 0L,
        val summaryKind: String = "",
        val createdAt: Long = 0L,
    )

    /** 남길 행 하나에 쓸 값과, 그 행으로 합쳐 지울 중복 행들. */
    data class Change(
        val id: String,
        /** 정리 전 주소. 주소가 바뀌는 행을 임시 주소로 비켜 둘 때 쓴다. */
        val fromUrl: String,
        val url: String,
        val resolvedUrl: String,
        val domain: String,
        val category: String,
        val title: String,
        val description: String,
        val note: String,
        val tags: List<String>,
        val isFavorite: Boolean,
        val isRead: Boolean,
        val aiSummary: String,
        val aiAt: Long,
        val summaryKind: String,
        val fetchedAt: Long,
        val timestamp: String,
        val date: String,
        val deleteIds: List<String>,
    )

    data class Plan(val changes: List<Change>) {
        val isEmpty: Boolean get() = changes.isEmpty()

        /** 합쳐 지울 행 수 */
        val deletedRows: Int get() = changes.sumOf { it.deleteIds.size }

        /** 중복이 합쳐진 묶음 수 */
        val mergedGroups: Int get() = changes.count { it.deleteIds.isNotEmpty() }

        /** 중복 없이 값만 바뀌는 행 수 */
        val updatedRows: Int get() = changes.count { it.deleteIds.isEmpty() }
    }

    /**
     * 저장된 행 전체를 받아 정리 계획을 만든다.
     * 주소가 비어 있는 행은 어떻게 할지 알 수 없으므로 건드리지 않는다.
     */
    fun plan(rows: List<Row>): Plan {
        val groups = LinkedHashMap<String, MutableList<Row>>()
        for (row in rows) {
            if (row.url.isBlank()) continue
            groups.getOrPut(keyOf(row.url)) { mutableListOf() }.add(row)
        }
        return Plan(groups.mapNotNull { (url, group) -> changeFor(url, group) })
    }

    /** 같은 글로 묶을 주소. 정규화 결과가 비면 앞뒤 공백만 뗀 원래 주소를 쓴다. */
    private fun keyOf(url: String): String = UrlUtils.normalize(url).ifBlank { url.trim() }

    private fun changeFor(url: String, group: List<Row>): Change? {
        val base = survivor(group, url)
        // 대표 행과 그 값을 먼저 보고, 나머지 행에서 빈 곳을 채운다.
        val ordered = ArrayList<Row>(group.size)
        ordered.add(base)
        group.filterTo(ordered) { it.id != base.id }

        val resolvedUrl = pickResolvedUrl(ordered, url)
        val openUrl = resolvedUrl.ifBlank { url }
        val domain = UrlUtils.domainOf(openUrl).ifBlank { base.domain }
        val category = pickCategory(ordered, base)
        val title = ordered.firstOrNull { hasUsableTitle(it.title, openUrl) }?.title ?: base.title
        val description = ordered.firstOrNull { it.description.isNotBlank() }?.description.orEmpty()
        val note = mergeNotes(ordered)
        val tags = mergeTags(ordered)
        val favorite = ordered.any { it.isFavorite }
        val read = ordered.any { it.isRead }
        val summarized = ordered.firstOrNull { it.aiSummary.isNotBlank() }
        val aiSummary = summarized?.aiSummary.orEmpty()
        val aiAt = summarized?.aiAt ?: base.aiAt
        val summaryKind = summarized?.summaryKind ?: base.summaryKind
        val fetchedAt = ordered.maxOf { it.fetchedAt }
        val timestamp = ordered.map { it.timestamp.trim() }
            .filter { it.isNotBlank() }
            .minOrNull()
            ?: base.timestamp
        val date = if (timestamp.length >= 10) timestamp.take(10) else base.date
        val deleteIds = ordered.drop(1).map { it.id }

        val changed = url != base.url ||
            resolvedUrl != base.resolvedUrl ||
            domain != base.domain ||
            category != base.category ||
            title != base.title ||
            description != base.description ||
            note != base.note ||
            tags != base.tags ||
            favorite != base.isFavorite ||
            read != base.isRead ||
            aiSummary != base.aiSummary ||
            aiAt != base.aiAt ||
            summaryKind != base.summaryKind ||
            fetchedAt != base.fetchedAt ||
            timestamp != base.timestamp ||
            date != base.date
        if (!changed && deleteIds.isEmpty()) return null

        return Change(
            id = base.id,
            fromUrl = base.url,
            url = url,
            resolvedUrl = resolvedUrl,
            domain = domain,
            category = category,
            title = title,
            description = description,
            note = note,
            tags = tags,
            isFavorite = favorite,
            isRead = read,
            aiSummary = aiSummary,
            aiAt = aiAt,
            summaryKind = summaryKind,
            fetchedAt = fetchedAt,
            timestamp = timestamp,
            date = date,
            deleteIds = deleteIds,
        )
    }

    /**
     * 남길 행 고르기: 즐겨찾기·메모·AI 요약·읽음·제목이 붙은 행을 먼저 고르고,
     * 비슷하면 먼저 저장된 행(created_at), 그래도 같으면 id 순서로 정해 결과가 늘 같게 한다.
     */
    private fun survivor(group: List<Row>, url: String): Row =
        group.sortedWith(
            compareByDescending<Row> { score(it, url) }
                .thenBy { if (it.createdAt > 0L) it.createdAt else Long.MAX_VALUE }
                .thenBy { it.id }
        ).first()

    private fun score(row: Row, url: String): Int {
        var score = 0
        if (row.isFavorite) score += 16
        if (row.note.isNotBlank()) score += 8
        if (row.isRead) score += 8
        if (row.aiSummary.isNotBlank()) score += 8
        if (hasUsableTitle(row.title, url)) score += 4
        if (row.description.isNotBlank()) score += 2
        if (row.tags.isNotEmpty()) score += 1
        return score
    }

    /** 웹에서 받은 진짜 제목인지(빈 값·주소·대화 글·껍데기 이름이 아닌지). */
    private fun hasUsableTitle(title: String, url: String): Boolean {
        val t = title.trim()
        if (t.isEmpty()) return false
        if (MetadataHeuristics.isUrlLike(t)) return false
        if (MetadataHeuristics.isChatterLike(t)) return false
        return !MetadataHeuristics.isPlaceholderTitle(t, url)
    }

    /**
     * 리다이렉트로 풀린 최종 주소. 같은 규칙으로 정리하고, 원래 주소와 같아지면 비운다.
     * (같은 주소를 두 컬럼에 넣어 둘 이유가 없다)
     */
    private fun pickResolvedUrl(ordered: List<Row>, url: String): String {
        for (row in ordered) {
            if (row.resolvedUrl.isBlank()) continue
            val candidate = UrlUtils.normalize(row.resolvedUrl)
            if (candidate.isBlank() || candidate == url) continue
            return candidate
        }
        return ""
    }

    /**
     * 카테고리: 대표 행이 '기타'라면 합쳐지는 행이 이미 분류해 둔 카테고리를 가져온다.
     * (AI 가 붙인 카테고리를 중복 제거로 잃지 않게)
     */
    private fun pickCategory(ordered: List<Row>, base: Row): String {
        if (base.category.isNotBlank() && base.category != "기타") return base.category
        return ordered.firstOrNull { it.category.isNotBlank() && it.category != "기타" }?.category
            ?: base.category
    }

    /** 태그 합치기: 대소문자만 다른 태그는 하나로 보고, 먼저 나온 표기를 남긴다. */
    private fun mergeTags(ordered: List<Row>): List<String> {
        val seen = LinkedHashMap<String, String>()
        for (row in ordered) {
            for (tag in row.tags) {
                val value = tag.trim()
                if (value.isEmpty()) continue
                seen.putIfAbsent(value.lowercase(), value)
            }
        }
        return seen.values.toList()
    }

    /** 메모 합치기: 빈 메모는 버리고, 서로 다른 메모는 빈 줄로 나눠 잇는다(최대 1000자). */
    private fun mergeNotes(ordered: List<Row>): String {
        val seen = LinkedHashSet<String>()
        val parts = ArrayList<String>()
        for (row in ordered) {
            val value = row.note.trim()
            if (value.isEmpty()) continue
            if (seen.add(value.replace(Regex("\\s+"), " ").lowercase())) parts.add(value)
        }
        if (parts.isEmpty()) return ""
        return parts.joinToString("\n\n").take(1000)
    }
}
