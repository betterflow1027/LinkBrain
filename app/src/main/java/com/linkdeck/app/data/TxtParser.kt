package com.linkdeck.app.data

import java.text.Normalizer
import java.util.Calendar
import java.util.Locale

/** .txt 파일에서 뽑아낸 링크 한 건. 카테고리·태그는 저장 직전에 [Classifier] 가 정한다. */
data class ImportedLink(
    val url: String,
    val title: String,
    val source: String,
    val sourceLabel: String,
    val domain: String,
    val timestamp: String,
)

/**
 * 온디바이스 .txt 파서.
 *
 * 두 가지 형식을 모두 받는다.
 *  1) 대화 내보내기 형식 — `2026년 3월 23일 오후 11:30, 이름 : 내용` 로 시작하는 메시지,
 *     다음 줄부터 이어지는 여러 줄 메시지, `출처: ○○` 표기, 한 메시지에 여러 URL.
 *  2) 일반 링크 목록 — 한 줄에 URL 하나, 또는 `제목` 줄 다음에 URL 이 오는 형태.
 *
 * 네트워크를 쓰지 않으며, 파일 안에서 같은 URL 이 반복되면 한 건으로 합친다.
 */
object TxtParser {

    data class Result(
        val links: List<ImportedLink>,
        val urlCount: Int,
        val messageCount: Int,
        val conversationFormat: Boolean,
    )

    private const val MAX_TITLE = 300

    private val MESSAGE_RE = Regex(
        "^(\\d{4})년\\s*(\\d{1,2})월\\s*(\\d{1,2})일\\s*(오전|오후)\\s*(\\d{1,2}):(\\d{2})\\s*,\\s*(.+?)\\s*:\\s?(.*)$"
    )
    private val DATE_LINE_RE = Regex(
        "^\\d{4}년\\s*\\d{1,2}월\\s*\\d{1,2}일\\s*(오전|오후)\\s*\\d{1,2}:\\d{2}\\s*$"
    )
    private val SEPARATOR_RE = Regex("^[-=★]{3,}.*[-=★]{3,}$")
    private val URL_RE = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val SOURCE_LABEL_RE = Regex("출처\\s*:\\s*([^\\n]+)")
    private val REPEAT_SEP_RE = Regex("\\s+[-–—]\\s+")
    private val TAIL_DOTS_RE = Regex("\\s*[…\\.]{2,}\\s*$")

    private val SITE_SUFFIXES = listOf(
        "GeekNews", "YouTube", "WikiDocs", "Google 검색", "네이버 블로그",
        "티스토리", "브런치", "GitHub", "Reddit", "Threads", "파이토치 한국",
        "PyTorchKR", "PyTorch Korea",
    )

    /** 대화 내보내기 형식인지 빠르게 확인한다. */
    fun looksLikeConversation(text: String): Boolean =
        text.lineSequence().any { MESSAGE_RE.matches(it.trim()) }

    /**
     * @param baseTimeMillis 날짜 정보가 없는 줄에 붙일 기준 시각(보통 파일을 가져온 시각).
     */
    fun parse(text: String, baseTimeMillis: Long): Result {
        val normalized = text
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        val lines = normalized.split('\n')

        val conversation = lines.any { MESSAGE_RE.matches(it.trim()) }
        val messages = if (conversation) {
            collectConversation(lines)
        } else {
            collectPlain(lines, baseTimeMillis)
        }

        var urlCount = 0
        val merged = LinkedHashMap<String, ImportedLink>()
        for ((timestamp, body) in messages) {
            val rawUrls = URL_RE.findAll(body).map { it.value }.toList()
            if (rawUrls.isEmpty()) continue
            urlCount += rawUrls.size
            // 대화 내보내기(.txt)에서 URL 옆에 있는 건 채팅 본문이다. 그걸 제목으로 저장하면
            // 카드에 대화 글이 남고, 나중에 진짜 페이지 제목을 받아도 덮어쓰지 못한다.
            // 그래서 대화 형식에서는 제목을 비워 두고 [MetadataResolver] 가 웹에서 받게 한다.
            val title = if (conversation) "" else cleanTitle(body)
            val label = SOURCE_LABEL_RE.find(body)?.groupValues?.get(1)
                ?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            for (rawUrl in rawUrls) {
                val url = UrlUtils.normalize(rawUrl)
                if (url.isBlank()) continue
                val existing = merged[url]
                if (existing != null) {
                    if (existing.title.isBlank() && title.isNotBlank()) {
                        merged[url] = existing.copy(title = title)
                    }
                    continue
                }
                val domain = UrlUtils.domainOf(url)
                val source = UrlUtils.sourceFromLabel(label) ?: UrlUtils.sourceFromUrl(url)
                merged[url] = ImportedLink(
                    url = url,
                    title = title,
                    source = source,
                    sourceLabel = label,
                    domain = domain,
                    timestamp = timestamp,
                )
            }
        }

        return Result(
            links = merged.values.toList(),
            urlCount = urlCount,
            messageCount = messages.size,
            conversationFormat = conversation,
        )
    }

    // ------------------------------------------------------------ 메시지 모으기

    /** `2026년 3월 23일 오후 11:30, 이름 : 내용` 형식. 다음 줄들은 같은 메시지로 이어 붙인다. */
    private fun collectConversation(lines: List<String>): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        var stamp: String? = null
        val buffer = StringBuilder()

        fun flush() {
            val current = stamp
            val body = buffer.toString().trim()
            if (current != null && body.isNotEmpty()) out.add(current to body)
            buffer.setLength(0)
        }

        for (rawLine in lines) {
            val line = rawLine.trimEnd()
            val trimmed = line.trim()
            val match = MESSAGE_RE.matchEntire(trimmed)
            if (match != null) {
                flush()
                val values = match.groupValues
                stamp = stampOf(values[1], values[2], values[3], values[4], values[5], values[6])
                buffer.append(values[8])
                continue
            }
            if (trimmed.isEmpty()) continue
            // 날짜 구분선(`2026년 3월 23일 오후 11:30`)과 `----- 3월 23일 -----` 머리말은 버린다.
            if (DATE_LINE_RE.matches(trimmed) || SEPARATOR_RE.matches(trimmed)) continue
            if (stamp != null) {
                buffer.append('\n').append(line)
            }
            // stamp 가 아직 없으면 파일 머리말(대화 상대 이름, 저장한 날짜 등)이라 버린다.
        }
        flush()
        return out
    }

    /**
     * 일반 텍스트 목록. URL 이 들어 있는 줄을 한 건으로 보고,
     * 바로 앞의 제목/출처 줄(최대 3줄)을 함께 묶는다.
     */
    private fun collectPlain(lines: List<String>, baseTimeMillis: Long): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        val pending = ArrayDeque<String>()
        var index = 0

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (SEPARATOR_RE.matches(line)) continue
            // 제목 줄이 아니라 목록 머리말·주석인 줄은 버린다.
            if (line.startsWith("#") || line.startsWith("//")) continue
            if (URL_RE.containsMatchIn(line)) {
                val body = (pending.toList() + line).joinToString("\n")
                out.add(stampMillis(baseTimeMillis - index * 60_000L) to body)
                pending.clear()
                index++
            } else {
                pending.addLast(line)
                while (pending.size > 3) pending.removeFirst()
            }
        }
        return out
    }

    // ------------------------------------------------------------ 제목/출처

    private fun cleanTitle(text: String): String {
        var residual = URL_RE.replace(text, " ")
        residual = Normalizer.normalize(residual, Normalizer.Form.NFC)
        residual = residual.replace(Regex("\\s+"), " ").trim()
        residual = residual.trim(*TRIM_CHARS)

        val sourceIndex = residual.indexOf("출처")
        if (sourceIndex >= 0) {
            residual = residual.substring(0, sourceIndex).trim(*TRIM_CHARS)
            if (residual.isEmpty()) return ""
        }

        residual = collapseRepetition(residual)

        var changed = true
        while (changed) {
            changed = false
            for (suffix in SITE_SUFFIXES) {
                val pattern = Regex(
                    "\\s*[-–—|:]\\s*" + Regex.escape(suffix) + "\\s*$",
                    RegexOption.IGNORE_CASE,
                )
                val next = pattern.replace(residual, "").trim(*TRIM_CHARS)
                if (next != residual) {
                    residual = next
                    changed = true
                }
            }
        }

        residual = TAIL_DOTS_RE.replace(residual, "").trim(*TRIM_CHARS)
        return if (residual.length > MAX_TITLE) residual.take(MAX_TITLE - 1).trimEnd() + "…" else residual
    }

    /** `A - B - A - B` 처럼 같은 묶음이 반복되면 한 번만 남긴다. */
    private fun collapseRepetition(text: String): String {
        val parts = text.split(REPEAT_SEP_RE).map { it.trim() }
        val n = parts.size
        if (n < 2) return text
        for (period in 1..n / 2) {
            if (n % period != 0) continue
            if ((0 until n).all { parts[it] == parts[it % period] }) {
                return parts.take(period).joinToString(" - ")
            }
        }
        return text
    }

    // ------------------------------------------------------------ 시각

    private fun stampOf(
        year: String,
        month: String,
        day: String,
        ampm: String,
        hour: String,
        minute: String,
    ): String {
        var h = hour.toIntOrNull() ?: 0
        h %= 12
        if (ampm == "오후") h += 12
        return String.format(
            Locale.KOREA, "%04d-%02d-%02d %02d:%02d",
            year.toIntOrNull() ?: 0,
            month.toIntOrNull() ?: 0,
            day.toIntOrNull() ?: 0,
            h,
            minute.toIntOrNull() ?: 0,
        )
    }

    private fun stampMillis(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(
            Locale.KOREA, "%04d-%02d-%02d %02d:%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
        )
    }

    private val TRIM_CHARS = charArrayOf(
        ' ', '-', '–', '—', '|', ':', '·', 'ㆍ', '.', ',', '(', ')', '[', ']',
    )
}
