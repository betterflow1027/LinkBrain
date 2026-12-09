package com.linkdeck.app.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 내보내기 형식. */
enum class ExportFormat(val label: String, val ext: String, val mime: String) {
    JSON("JSON 백업", "json", "application/json"),
    TXT("텍스트", "txt", "text/plain"),
    MARKDOWN("마크다운", "md", "text/markdown"),
}

/** 복원 결과. */
data class RestoreResult(
    val added: Int = 0,
    val skipped: Int = 0,
    val found: Int = 0,
) {
    val hasLinks: Boolean get() = found > 0
}

/**
 * 내보내기 / 백업.
 *
 * - JSON 백업: 제목·URL·날짜·출처·카테고리·태그·AI 요약·메모·즐겨찾기·읽음 상태를 모두 담는다.
 *   **API 키·AI 설정·보안 저장소 값은 절대 담지 않는다** (이 파일은 SecureKeyStore 를 읽지 않는다).
 * - TXT: 날짜·출처·제목·URL·요약·메모를 사람이 읽는 목록으로.
 * - Markdown: 노션·옵시디언에 붙여넣을 수 있는 카테고리별 `[제목](URL)` 목록.
 * - 복원: JSON 백업을 읽어 태그·요약·메모·즐겨찾기·읽음까지 되살린다(중복 URL 스킵).
 *
 * 백업 JSON 해석은 [BackupJson] 이 맡고, 여기서는 내보내기 문자열을 만든다.
 */
object BackupFormat {

    const val APP = BackupJson.APP
    const val FORMAT = BackupJson.FORMAT
    const val VERSION = 4

    private val STAMP = "yyyy-MM-dd HH:mm"

    fun stamp(now: Long = System.currentTimeMillis()): String =
        SimpleDateFormat(STAMP, Locale.KOREA).format(Date(now))

    // ---------------------------------------------------------------- JSON 백업

    /** 보관함을 JSON 문자열로. API 키·AI 설정 같은 비밀정보는 넣지 않는다. */
    fun toJson(links: List<Link>, now: Long = System.currentTimeMillis()): String {
        val items = links.joinToString(",\n") { link ->
            val fields = listOf(
                "id" to jsonString(link.id),
                "url" to jsonString(link.url),
                "title" to jsonString(link.title),
                "date" to jsonString(link.date),
                "timestamp" to jsonString(link.timestamp),
                "source" to jsonString(link.source),
                "sourceLabel" to jsonString(link.sourceLabel),
                "domain" to jsonString(link.domain),
                "category" to jsonString(link.category),
                "tags" to link.tags.joinToString(", ", "[", "]") { jsonString(it) },
                "note" to jsonString(link.note),
                "rating" to link.rating.toString(),
                "flag" to jsonString(link.flag.key),
                "isFavorite" to link.isFavorite.toString(),
                "isRead" to link.isRead.toString(),
                "resolvedUrl" to jsonString(link.resolvedUrl),
                "description" to jsonString(link.description),
                "imageUrl" to jsonString(link.imageUrl),
                "aiSummary" to jsonString(link.aiSummary),
                "summaryKind" to jsonString(link.summaryKind),
                "playlistId" to jsonString(link.playlistId),
            )
            fields.joinToString(",\n", "    {\n", "\n    }") { (name, value) ->
                "      " + jsonString(name) + ": " + value
            }
        }
        return buildString {
            append("{\n")
            append("  \"app\": ").append(jsonString(APP)).append(",\n")
            append("  \"format\": ").append(jsonString(FORMAT)).append(",\n")
            append("  \"version\": ").append(VERSION).append(",\n")
            append("  \"exportedAt\": ")
                .append(jsonString(SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.KOREA).format(Date(now))))
                .append(",\n")
            append("  \"count\": ").append(links.size).append(",\n")
            append("  \"items\": [\n")
            if (items.isNotEmpty()) append(items).append("\n")
            append("  ]\n")
            append("}\n")
        }
    }

    /** JSON 문자열 값 이스케이프. */
    fun jsonString(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> if (ch < ' ') append(String.format("\\u%04x", ch.code)) else append(ch)
            }
        }
        append('"')
    }

    /** JSON 백업 파일인지. 아니면 .txt 로 넘긴다. */
    fun looksLikeBackup(text: String): Boolean = BackupJson.looksLikeBackup(text)

    /** 백업 JSON 을 링크 목록으로. 백업 형식이 아니면 null. */
    fun parse(text: String): List<BackupLink>? = BackupJson.parse(text)

    // ---------------------------------------------------------------- TXT

    /** 카테고리별 텍스트 목록. 사람이 읽고 다시 붙여넣기 좋은 형태. */
    fun toText(links: List<Link>, now: Long = System.currentTimeMillis()): String {
        val builder = StringBuilder()
        builder.appendLine("LinkDeck 링크 ${links.size}건")
        builder.appendLine("내보낸 시각: ${stamp(now)}")
        builder.appendLine()
        for ((category, group) in grouped(links)) {
            builder.appendLine("■ $category (${group.size})")
            group.forEachIndexed { index, link ->
                builder.appendLine("${index + 1}. ${link.title.ifBlank { link.domain.ifBlank { link.url } }}")
                builder.appendLine("   ${link.openUrl}")
                val meta = buildList {
                    if (link.shortDate.isNotBlank()) add(link.shortDate)
                    if (link.badgeLabel.isNotBlank()) add(link.badgeLabel)
                }.joinToString(" · ")
                if (meta.isNotBlank()) builder.appendLine("   $meta")
                inline(link.aiSummary).takeIf { it.isNotBlank() }?.let {
                    builder.appendLine("   요약: $it")
                }
                inline(link.note).takeIf { it.isNotBlank() }?.let {
                    builder.appendLine("   메모: $it")
                }
                if (link.tags.isNotEmpty()) builder.appendLine("   태그: ${link.tags.joinToString(" ") { "#$it" }}")
                builder.appendLine()
            }
        }
        return builder.toString().trimEnd() + "\n"
    }

    // ---------------------------------------------------------------- Markdown

    /** 노션·옵시디언에 바로 붙여넣는 카테고리별 `[제목](URL)` 목록. */
    fun toMarkdown(links: List<Link>, now: Long = System.currentTimeMillis()): String {
        val builder = StringBuilder()
        builder.appendLine("# LinkDeck 링크 (${links.size}건)")
        builder.appendLine()
        builder.appendLine("> ${stamp(now)} 기준 · LinkDeck 백업")
        builder.appendLine()
        for ((category, group) in grouped(links)) {
            builder.appendLine("## $category (${group.size})")
            builder.appendLine()
            for (link in group) {
                val title = link.title.ifBlank { link.domain.ifBlank { link.openUrl } }
                builder.appendLine("- [${escapeMd(title)}](${link.openUrl})")
                val meta = buildList {
                    if (link.badgeLabel.isNotBlank()) add(link.badgeLabel)
                    if (link.shortDate.isNotBlank()) add(link.shortDate)
                    if (link.rating > 0) add("★".repeat(link.rating))
                    if (link.flag.isSet) add("깃발: ${link.flag.label}")
                }.joinToString(" · ")
                if (meta.isNotBlank()) builder.appendLine("  - $meta")
                inline(link.aiSummary).takeIf { it.isNotBlank() }?.let {
                    builder.appendLine("  - 요약: $it")
                }
                if (link.tags.isNotEmpty()) builder.appendLine("  - 태그: ${link.tags.joinToString(" ") { "`#$it`" }}")
                inline(link.note).takeIf { it.isNotBlank() }?.let {
                    builder.appendLine("  - 메모: $it")
                }
            }
            builder.appendLine()
        }
        return builder.toString().trimEnd() + "\n"
    }

    // ---------------------------------------------------------------- 도움

    /** 카테고리 순서는 처음 나온 순서를 따른다. */
    fun grouped(links: List<Link>): List<Pair<String, List<Link>>> =
        links.groupBy { it.category.ifBlank { "기타" } }.toList()

    /** 여러 줄 요약·메모를 한 줄로. */
    fun inline(text: String): String = text
        .replace(Regex("\\s*\\n\\s*"), " / ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun escapeMd(text: String): String = text
        .replace("[", "\\[")
        .replace("]", "\\]")
        .replace("\n", " ")
        .trim()
}
