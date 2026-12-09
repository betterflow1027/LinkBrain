package com.linkdeck.app.data


/**
 * 유튜브 핵심 요약.
 *
 * 1. 영상 주소에서 videoId 를 뽑고,
 * 2. 영상 페이지 HTML 의 `ytInitialPlayerResponse` 에서 자막 트랙(`captionTracks`)을 찾아
 *    한국어 수동 → 한국어 자동 → 영어 수동 → 영어 자동 순으로 하나를 고르고,
 * 3. 그 자막(XML 또는 JSON3)을 텍스트로 풀어
 * 4. 등록된 AI(Gemini/OpenAI/Claude)로 "핵심 5줄 + 주요 포인트"를 받아 `ai_summary` 에 저장한다.
 *
 * 자막이 없는 영상은 Gemini 키가 있을 때만 Gemini 의 유튜브 URL 직접 분석(file_data)으로 넘어간다.
 *
 * 이 파일(주소 판별·자막 목록 해석·XML/JSON3 파싱·프롬프트)은 안드로이드에 의존하지 않으므로
 * JVM 테스트 하네스로 그대로 검증한다. 실제 네트워크 호출은 YouTubeSummarizer.kt 에 있다.
 */
object YouTubeUrl {

    private val ID = Regex("^[A-Za-z0-9_-]{6,20}$")

    /** URI 로 해석되지 않는 주소(공백·한글 쿼리 등)를 위한 보조 패턴. */
    private val PATTERN = Regex(
        "(?:[?&]v=|youtu\\.be/|/shorts/|/embed/|/live/|/v/)([A-Za-z0-9_-]{6,20})",
    )

    /** 유튜브 영상이면 videoId, 아니면 null. */
    fun videoId(url: String): String? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        val parsed = runCatching { java.net.URI(trimmed) }.getOrNull()
            ?: return PATTERN.find(trimmed)?.groupValues?.getOrNull(1)?.takeIf { ID.matches(it) }
        val host = parsed.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: return null
        val path = parsed.path.orEmpty()

        fun query(name: String): String? = parsed.rawQuery
            ?.split('&')
            ?.firstOrNull { it.substringBefore('=').equals(name, ignoreCase = true) }
            ?.substringAfter('=', "")
            ?.let(::decode)

        fun clean(value: String?): String? {
            val id = value?.trim().orEmpty().substringBefore('&').substringBefore('?')
            return if (ID.matches(id)) id else null
        }

        return when {
            host == "youtu.be" || host.endsWith(".youtu.be") -> clean(path.trim('/').substringBefore('/'))
            host == "youtube.com" || host.endsWith(".youtube.com") ||
                host == "youtube-nocookie.com" || host.endsWith(".youtube-nocookie.com") -> {
                when {
                    path.startsWith("/watch") -> clean(query("v"))
                    path.startsWith("/shorts/") -> clean(path.removePrefix("/shorts/").substringBefore('/'))
                    path.startsWith("/embed/") -> clean(path.removePrefix("/embed/").substringBefore('/'))
                    path.startsWith("/live/") -> clean(path.removePrefix("/live/").substringBefore('/'))
                    path.startsWith("/v/") -> clean(path.removePrefix("/v/").substringBefore('/'))
                    else -> null
                }
            }
            else -> null
        }
    }

    fun isYouTube(url: String): Boolean = videoId(url) != null

    fun watchUrl(videoId: String): String = "https://www.youtube.com/watch?v=$videoId"

    private fun decode(value: String): String =
        runCatching { java.net.URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
}

/** 자막 트랙 한 개. [auto] 는 자동 생성(ASR) 자막. */
data class CaptionTrack(
    val baseUrl: String,
    val lang: String,
    val auto: Boolean,
    val label: String = "",
)

/** 영상 페이지에서 뽑아낸 정보. */
data class YouTubePageInfo(
    val title: String = "",
    val channel: String = "",
    val tracks: List<CaptionTrack> = emptyList(),
)

/** HTML 안의 ytInitialPlayerResponse 해석. 전부 순수 함수. */
object YouTubePage {

    /** `var ytInitialPlayerResponse = {…}` 의 JSON 객체. 없으면 null. */
    fun playerJson(html: String): String? {
        val marker = html.indexOf("ytInitialPlayerResponse")
        if (marker < 0) return null
        val start = html.indexOf('{', marker)
        return if (start < 0) null else balanced(html, start)
    }

    fun info(html: String): YouTubePageInfo {
        val json = playerJson(html)
        val root = json?.let { MiniJson.parse(it) }
        val details = MiniJson.at(root, "videoDetails") as? Map<*, *>
        val title = (details?.get("title") as? String).orEmpty()
        val channel = (details?.get("author") as? String).orEmpty()
        return YouTubePageInfo(
            title = title.replace(Regex("\\s+"), " ").trim(),
            channel = channel.trim(),
            tracks = tracksOf(root).ifEmpty { tracksFromRegex(html) },
        )
    }

    /** playerResponse 의 captions.playerCaptionsTracklistRenderer.captionTracks. */
    fun tracksOf(root: Any?): List<CaptionTrack> {
        val list = MiniJson.at(
            root,
            "captions",
            "playerCaptionsTracklistRenderer",
            "captionTracks",
        )
        return MiniJson.maps(list).mapNotNull { map ->
            val url = (map["baseUrl"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val lang = (map["languageCode"] as? String).orEmpty()
            val kind = (map["kind"] as? String).orEmpty()
            val label = (map["name"] as? Map<*, *>)?.let { name ->
                (name["simpleText"] as? String)
                    ?: (name["runs"] as? List<*>)?.mapNotNull { run ->
                        (run as? Map<*, *>)?.get("text") as? String
                    }?.joinToString("")
            }.orEmpty()
            CaptionTrack(
                baseUrl = url.replace("\\u0026", "&"),
                lang = lang.lowercase(),
                auto = kind.equals("asr", ignoreCase = true),
                label = label,
            )
        }
    }

    /** playerResponse 를 못 읽었을 때 HTML 안의 `"captionTracks":[…]` 를 직접 찾는다. */
    fun tracksFromRegex(html: String): List<CaptionTrack> {
        val key = html.indexOf("\"captionTracks\"")
        if (key < 0) return emptyList()
        val start = html.indexOf('[', key)
        if (start < 0) return emptyList()
        val array = balanced(html, start) ?: return emptyList()
        val parsed = MiniJson.parse(array)
        return MiniJson.maps(parsed).mapNotNull { map ->
            val url = (map["baseUrl"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            CaptionTrack(
                baseUrl = url.replace("\\u0026", "&"),
                lang = (map["languageCode"] as? String).orEmpty().lowercase(),
                auto = (map["kind"] as? String).orEmpty().equals("asr", ignoreCase = true),
                label = (map["name"] as? Map<*, *>)?.get("simpleText") as? String ?: "",
            )
        }
    }

    /**
     * 한국어 수동 → 한국어 자동 → 영어 수동 → 영어 자동 → 아무 수동 → 아무 자막.
     */
    fun pick(tracks: List<CaptionTrack>): CaptionTrack? {
        if (tracks.isEmpty()) return null
        fun ko(track: CaptionTrack) = track.lang.startsWith("ko")
        fun en(track: CaptionTrack) = track.lang.startsWith("en")
        return tracks.firstOrNull { ko(it) && !it.auto }
            ?: tracks.firstOrNull { ko(it) }
            ?: tracks.firstOrNull { en(it) && !it.auto }
            ?: tracks.firstOrNull { en(it) }
            ?: tracks.firstOrNull { !it.auto }
            ?: tracks.first()
    }

    /** 자막 주소에 형식을 지정한다. 이미 fmt 가 있으면 바꾼다. */
    fun withFormat(baseUrl: String, format: String): String {
        val clean = baseUrl.replace(Regex("([?&])fmt=[^&]*"), "$1").trimEnd('&', '?')
        val joiner = if (clean.contains('?')) "&" else "?"
        return "$clean${joiner}fmt=$format"
    }

    /** [start] 의 '{' 또는 '[' 에서 짝이 맞는 끝까지. 문자열 안의 괄호는 세지 않는다. */
    fun balanced(text: String, start: Int): String? {
        val open = text.getOrNull(start) ?: return null
        val close = if (open == '{') '}' else if (open == '[') ']' else return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until text.length) {
            val c = text[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                continue
            }
            when (c) {
                '"' -> inString = true
                open -> depth++
                close -> {
                    depth--
                    if (depth == 0) return text.substring(start, i + 1)
                }
            }
        }
        return null
    }
}

/** 자막 본문(XML / JSON3) → 평문. */
object CaptionText {

    private val TEXT_TAG = Regex("<text[^>]*>(.*?)</text>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val ANY_TAG = Regex("<[^>]+>")
    private val TIMECODE = Regex("<\\d{2}:\\d{2}:\\d{2}[.,]\\d{3}>")

    fun parse(body: String): String {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("{") || trimmed.startsWith("[")) parseJson3(trimmed) else parseXml(trimmed)
    }

    fun parseXml(xml: String): String {
        val pieces = ArrayList<String>()
        for (match in TEXT_TAG.findAll(xml)) {
            val raw = match.groupValues[1]
            val text = decodeEntities(raw.replace(ANY_TAG, " ").replace(TIMECODE, " "))
            if (text.isNotBlank()) pieces.add(text)
        }
        return tidy(pieces.joinToString(" "))
    }

    fun parseJson3(json: String): String {
        val root = MiniJson.parse(json) ?: return ""
        val events = (root as? Map<*, *>)?.get("events") as? List<*> ?: return ""
        val pieces = ArrayList<String>()
        for (event in events) {
            val map = event as? Map<*, *> ?: continue
            val segs = map["segs"] as? List<*> ?: continue
            val line = segs.mapNotNull { seg ->
                ((seg as? Map<*, *>)?.get("utf8") as? String)
            }.joinToString("")
            if (line.isNotBlank()) pieces.add(line)
        }
        return tidy(pieces.joinToString(" "))
    }

    fun decodeEntities(text: String): String {
        if (!text.contains('&')) return text
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c != '&') {
                out.append(c)
                i++
                continue
            }
            val end = text.indexOf(';', i + 1)
            if (end < 0 || end - i > 10) {
                out.append(c)
                i++
                continue
            }
            val entity = text.substring(i + 1, end)
            val decoded = when {
                entity == "amp" -> "&"
                entity == "lt" -> "<"
                entity == "gt" -> ">"
                entity == "quot" -> "\""
                entity == "apos" -> "'"
                entity == "nbsp" -> " "
                entity.startsWith("#x") || entity.startsWith("#X") ->
                    entity.drop(2).toIntOrNull(16)?.let { String(Character.toChars(it)) }
                entity.startsWith("#") ->
                    entity.drop(1).toIntOrNull()?.let { String(Character.toChars(it)) }
                else -> null
            }
            if (decoded != null) {
                out.append(decoded)
                i = end + 1
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }

    fun tidy(text: String): String = text
        .replace(Regex("\\s+"), " ")
        .replace("\u200b", "")
        .trim()

    /** 자막 앞부분만 쓴다. 너무 길면 AI 요청이 커지고 앞부분 맥락이 더 중요하다. */
    fun clip(text: String, maxChars: Int = 14_000): String {
        val tidyText = tidy(text)
        if (tidyText.length <= maxChars) return tidyText
        val cut = tidyText.take(maxChars)
        val boundary = cut.lastIndexOf(". ")
        return (if (boundary > maxChars * 6 / 10) cut.substring(0, boundary + 1) else cut).trim()
    }
}

/** 요약 프롬프트. "핵심 5줄 + 주요 포인트" 형식으로 받는다. */
object YouTubePrompt {

    const val SYSTEM = "너는 유튜브 영상을 한국어로 정리해 주는 도우미다. " +
        "주어진 제목과 자막만 근거로 쓰고, 자막에 없는 내용은 지어내지 않는다. " +
        "설명·인사말·코드블록 없이 정해진 형식의 본문만 출력한다."

    private const val FORMAT = "출력 형식(그대로 지킬 것):\n" +
        "[핵심]\n" +
        "1. (한 문장)\n" +
        "2. (한 문장)\n" +
        "3. (한 문장)\n" +
        "4. (한 문장)\n" +
        "5. (한 문장)\n" +
        "[포인트]\n" +
        "- (기억할 만한 구체적 내용·수치·이름)\n" +
        "- (최대 4개까지)"

    fun user(title: String, channel: String, transcript: String): String = buildString {
        appendLine("영상 제목: ${title.ifBlank { "(제목 없음)" }}")
        if (channel.isNotBlank()) appendLine("채널: $channel")
        appendLine("자막 언어: 한국어/영어 자막을 순서대로 고른 것")
        appendLine()
        appendLine("아래 자막을 읽고 핵심 5줄과 주요 포인트를 정리해줘.")
        appendLine("각 줄은 40자 안팎의 짧은 한국어 문장으로, 영상이 실제로 말한 내용만 쓴다.")
        appendLine()
        appendLine(FORMAT)
        appendLine()
        appendLine("[자막]")
        append(orPlaceholder(transcript, "(자막 없음)"))
    }

    fun videoDirect(title: String, channel: String): String = buildString {
        appendLine("이 유튜브 영상을 보고 핵심을 정리해줘.")
        if (title.isNotBlank()) appendLine("영상 제목: $title")
        if (channel.isNotBlank()) appendLine("채널: $channel")
        appendLine()
        appendLine(FORMAT)
    }

    /** AI 응답에서 코드블록·앞뒤 설명을 걷어내고 저장할 요약 본문으로 만든다. */
    fun clean(raw: String): String {
        var text = raw.trim()
        val fence = Regex("```[a-zA-Z]*\\s*([\\s\\S]*?)```").find(text)
        if (fence != null) text = fence.groupValues[1].trim()
        text = text.replace("\r\n", "\n").replace("\r", "\n")
        val lines = text.lines().map { it.trimEnd() }
        val start = lines.indexOfFirst { it.startsWith("[핵심]") }
        val body = if (start >= 0) lines.drop(start) else lines
        val joined = body.joinToString("\n").trim()
        return if (joined.length > 1_500) joined.take(1_499).trimEnd() + "…" else joined
    }

    /** 한 줄 미리보기 (카드용). */
    fun preview(summary: String): String = summary
        .replace(Regex("\\[핵심\\]|\\[포인트\\]"), " ")
        .replace(Regex("^\\s*\\d+[.)]\\s*", RegexOption.MULTILINE), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun orPlaceholder(value: String, fallback: String): String = if (value.isBlank()) fallback else value
}

/** 요약 결과. */
data class YouTubeSummary(
    /** 저장할 본문 (핵심 5줄 + 포인트) */
    val summary: String,
    /** captions · gemini-video */
    val via: String,
    val language: String = "",
    val transcriptChars: Int = 0,
)
