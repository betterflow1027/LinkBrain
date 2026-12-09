package com.linkdeck.app.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 사용자가 등록한 AI API 키로 링크를 분류한다.
 *
 * 지원 제공자
 *  - Google Gemini  `POST https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent`
 *                   키는 **URL 쿼리가 아니라 `x-goog-api-key` 헤더**로 보낸다(주소·로그 노출 방지).
 *  - OpenAI         `POST https://api.openai.com/v1/chat/completions` (`Authorization: Bearer`)
 *  - Claude         `POST https://api.anthropic.com/v1/messages`
 *                   (`x-api-key`, `anthropic-version: 2023-06-01`)
 *
 * 링크는 [BATCH_SIZE] 건씩 묶어 한 번에 보내고, 응답 JSON 의 `category`(앱 기본 카테고리 중 하나)와
 * `tags`(2~3개), `summary`(한 줄)를 돌려받는다. 429(요청 한도)면 기다렸다가 다시 시도한다.
 *
 * 이 파일의 프롬프트·요청 생성·응답 파싱·재시도 규칙은 안드로이드에 의존하지 않아
 * JVM 테스트 하네스로 그대로 검증한다.
 */
enum class AiProvider(
    val id: String,
    val label: String,
    val defaultModel: String,
    val presets: List<String>,
) {
    GEMINI(
        id = "gemini",
        label = "Google Gemini",
        defaultModel = "gemini-2.5-flash",
        presets = listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash"),
    ),
    OPENAI(
        id = "openai",
        label = "OpenAI",
        defaultModel = "gpt-4o-mini",
        presets = listOf("gpt-4o-mini", "gpt-4.1-mini", "gpt-4o"),
    ),
    CLAUDE(
        id = "claude",
        label = "Claude",
        defaultModel = "claude-3-5-haiku-latest",
        presets = listOf("claude-3-5-haiku-latest", "claude-haiku-4-5", "claude-sonnet-4-5"),
    ),
    ;

    /** 인증 헤더 이름 (UI 안내 문구용) */
    val authHeader: String
        get() = when (this) {
            GEMINI -> "x-goog-api-key"
            OPENAI -> "Authorization (Bearer)"
            CLAUDE -> "x-api-key"
        }

    companion object {
        fun fromId(id: String?): AiProvider = entries.firstOrNull { it.id == id } ?: GEMINI
    }
}

/** AI 에 보낼 링크 한 건. [index] 는 한 요청 안에서의 번호(1부터). */
data class AiItem(
    val index: Int,
    val title: String,
    val url: String,
    val domain: String,
    val category: String = "기타",
)

/** AI 가 돌려준 분류 결과. [index] 는 [AiItem.index] 와 짝을 이룬다. */
data class AiResult(
    val index: Int,
    val category: String,
    val tags: List<String>,
    val summary: String,
)

/** 키 마스킹·에러 문구 정리. 키 원문이 화면·로그·예외 메시지에 남지 않게 한다. */
object AiSecrets {

    /** `AIza...9f2c` → `••••9f2c`. 화면에는 이것만 보여준다. */
    fun mask(key: String): String {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) return ""
        return "••••" + trimmed.takeLast(4)
    }

    /**
     * 예외·오류 문구에서 키 문자열을 지운다.
     * 서버가 에러 본문에 키를 되돌려 주거나, 주소 쿼리에 섞여 들어간 경우까지 함께 막는다.
     */
    fun sanitize(message: String, key: String): String {
        var out = message
        val trimmed = key.trim()
        if (trimmed.length >= 6) out = out.replace(trimmed, "••••")
        out = out.replace(Regex("([?&](?:key|api_key|apikey|access_token)=)[^&\\s\"']+"), "$1••••")
        out = out.replace(Regex("(x-goog-api-key\\s*[:=]\\s*)\\S+", RegexOption.IGNORE_CASE), "$1••••")
        out = out.replace(Regex("(Bearer\\s+)\\S+"), "$1••••")
        return out
    }
}

/** 프롬프트. 카테고리는 앱 기본 목록만 허용한다. */
object AiPrompt {

    fun system(allowedCategories: List<String>): String = buildString {
        appendLine("너는 사용자의 링크 보관함을 정리하는 분류기다.")
        appendLine("링크의 제목·주소·도메인만 보고 아래 카테고리 중 정확히 하나를 고른다.")
        appendLine("카테고리: " + allowedCategories.joinToString(" / "))
        appendLine("규칙:")
        appendLine("- category: 위 목록에 있는 문자열을 글자 그대로 하나만.")
        appendLine("- tags: 내용을 가장 잘 나타내는 핵심 단어 2~3개. 되도록 한국어, 기술명·고유명사는 원어 그대로.")
        appendLine("- summary: 한 줄 요약. 60자 이내 한국어. 제목이 없으면 주소와 도메인으로 유추한다.")
        appendLine("- 정보가 적어도 반드시 하나를 고르고, 정말 알 수 없을 때만 \"기타\".")
        appendLine("- 출력은 아래 형식의 JSON 하나만. 코드블록·설명·인사말을 붙이지 않는다.")
        append("{\"items\":[{\"id\":1,\"category\":\"개발·오픈소스\",\"tags\":[\"Kotlin\",\"안드로이드\"],\"summary\":\"한 줄 요약\"}]}")
    }

    fun user(items: List<AiItem>): String = buildString {
        appendLine("링크 ${items.size}건을 분류해줘.")
        for (item in items) {
            val title = item.title.replace(Regex("\\s+"), " ").trim().take(120).ifBlank { "(제목 없음)" }
            val url = item.url.take(200)
            val domain = item.domain.take(80).ifBlank { "(도메인 없음)" }
            appendLine("${item.index}. 도메인: $domain")
            appendLine("   제목: $title")
            appendLine("   주소: $url")
        }
        append("JSON 만 출력해.")
    }
}

object AiBatch {
    /** 한 요청에 담는 링크 수. 너무 많으면 응답이 잘리고, 적으면 요청 수가 늘어난다. */
    const val BATCH_SIZE = 20

    fun chunk(items: List<AiItem>, size: Int = BATCH_SIZE): List<List<AiItem>> {
        if (items.isEmpty()) return emptyList()
        val step = if (size < 1) BATCH_SIZE else size
        return items.chunked(step)
    }
}

/** 제공자별 HTTP 요청 만들기. 키는 헤더로만 나간다. */
object AiRequests {

    const val GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    const val OPENAI_URL = "https://api.openai.com/v1/chat/completions"
    const val CLAUDE_URL = "https://api.anthropic.com/v1/messages"
    const val ANTHROPIC_VERSION = "2023-06-01"

    data class HttpRequest(val url: String, val headers: Map<String, String>, val body: String)

    fun build(
        provider: AiProvider,
        model: String,
        apiKey: String,
        system: String,
        user: String,
        maxTokens: Int = 2048,
    ): HttpRequest {
        val modelId = model.trim().ifBlank { provider.defaultModel }
        return when (provider) {
            AiProvider.GEMINI -> HttpRequest(
                url = "$GEMINI_URL/$modelId:generateContent",
                headers = mapOf(
                    "x-goog-api-key" to apiKey,
                    "Content-Type" to JSON_MEDIA,
                ),
                body = buildString {
                    append("{\"systemInstruction\":{\"parts\":[{\"text\":")
                    append(jsonString(system))
                    append("}]},\"contents\":[{\"role\":\"user\",\"parts\":[{\"text\":")
                    append(jsonString(user))
                    append("}]}],\"generationConfig\":{\"temperature\":0.2,\"maxOutputTokens\":")
                    append(maxTokens)
                    append(",\"responseMimeType\":\"application/json\"}}")
                },
            )

            AiProvider.OPENAI -> HttpRequest(
                url = OPENAI_URL,
                headers = mapOf(
                    "Authorization" to "Bearer $apiKey",
                    "Content-Type" to JSON_MEDIA,
                ),
                body = buildString {
                    append("{\"model\":")
                    append(jsonString(modelId))
                    append(",\"temperature\":0.2,\"max_tokens\":")
                    append(maxTokens)
                    append(",\"response_format\":{\"type\":\"json_object\"},\"messages\":[")
                    append("{\"role\":\"system\",\"content\":")
                    append(jsonString(system))
                    append("},{\"role\":\"user\",\"content\":")
                    append(jsonString(user))
                    append("}]}")
                },
            )

            AiProvider.CLAUDE -> HttpRequest(
                url = CLAUDE_URL,
                headers = mapOf(
                    "x-api-key" to apiKey,
                    "anthropic-version" to ANTHROPIC_VERSION,
                    "Content-Type" to JSON_MEDIA,
                ),
                body = buildString {
                    append("{\"model\":")
                    append(jsonString(modelId))
                    append(",\"max_tokens\":")
                    append(maxTokens)
                    append(",\"temperature\":0.2,\"system\":")
                    append(jsonString(system))
                    append(",\"messages\":[{\"role\":\"user\",\"content\":")
                    append(jsonString(user))
                    append("}]}")
                },
            )
        }
    }

    private const val JSON_MEDIA = "application/json; charset=utf-8"

    /** JSON 문자열 값으로 안전하게 넣기 위한 이스케이프. */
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
}

/** 429·일시 장애 재시도 규칙. 순수 함수라 테스트로 확인한다. */
object AiRetry {
    const val MAX_ATTEMPTS = 4
    const val MIN_WAIT_MS = 1_000L
    const val MAX_WAIT_MS = 60_000L

    /**
     * @param status 응답 코드
     * @param retryAfter `Retry-After` 헤더(초 단위)
     * @param attempt 방금 실패한 시도 번호(1부터)
     * @return 기다릴 시간(ms). 다시 시도하지 않을 응답이면 null.
     */
    fun delayMillis(status: Int, retryAfter: String?, attempt: Int): Long? {
        if (attempt !in 1 until MAX_ATTEMPTS) return null
        val base = when (status) {
            429 -> 5_000L
            500, 502, 503, 504, 529 -> 3_000L
            else -> return null
        }
        val header = parseRetryAfter(retryAfter)
        val wait = header ?: (base shl (attempt - 1))
        return wait.coerceIn(MIN_WAIT_MS, MAX_WAIT_MS)
    }

    fun parseRetryAfter(value: String?): Long? {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return null
        val seconds = text.toDoubleOrNull() ?: return null
        if (seconds <= 0) return null
        return (seconds * 1000).toLong()
    }
}

/**
 * 의존성 없는 최소 JSON 파서(org.json 은 안드로이드 전용이라 JVM 테스트에서 쓸 수 없다).
 * 객체는 `Map<String, Any?>`, 배열은 `List<Any?>`, 숫자는 `Double` 로 돌려준다.
 */
internal object MiniJson {

    fun parse(text: String): Any? = runCatching { Parser(text).parseValue() }.getOrNull()

    /** 객체에서 문자열 값 꺼내기. */
    fun str(map: Map<*, *>, key: String): String? = map[key] as? String

    private class Parser(private val s: String) {
        private var i = 0

        fun parseValue(): Any? {
            skipWhitespace()
            require(i < s.length) { "빈 JSON" }
            return when (val c = s[i]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> if (c == '-' || c.isDigit()) parseNumber() else error('"'.toString())
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek() == '}') { i++; return map }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                map[key] = parseValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> { i++ }
                    '}' -> { i++; return map }
                    else -> error("객체 구분자 오류")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (peek() == ']') { i++; return list }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> { i++ }
                    ']' -> { i++; return list }
                    else -> error("배열 구분자 오류")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (i < s.length) {
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        require(i < s.length) { "이스케이프 오류" }
                        when (val e = s[i++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                require(i + 4 <= s.length) { "유니코드 이스케이프 오류" }
                                val hex = s.substring(i, i + 4)
                                i += 4
                                sb.append((hex.toIntOrNull(16) ?: 0).toChar())
                            }
                            else -> error("알 수 없는 이스케이프: $e")
                        }
                    }
                    else -> sb.append(c)
                }
            }
            error("문자열이 닫히지 않음")
        }

        private fun parseNumber(): Double {
            val start = i
            if (peek() == '-') i++
            while (i < s.length && (s[i].isDigit() || s[i] == '.' || s[i] == 'e' || s[i] == 'E' ||
                    s[i] == '+' || s[i] == '-')
            ) {
                i++
            }
            return s.substring(start, i).toDoubleOrNull() ?: error("숫자 오류")
        }

        private fun literal(word: String, value: Any?): Any? {
            require(s.startsWith(word, i)) { "리터럴 오류" }
            i += word.length
            return value
        }

        private fun skipWhitespace() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        private fun peek(): Char = if (i < s.length) s[i] else '\u0000'

        private fun expect(c: Char) {
            require(peek() == c) { "'$c' 가 필요함" }
            i++
        }
    }
}

/** 제공자별 응답 봉투에서 모델이 쓴 텍스트만 꺼내고, 그 텍스트를 분류 결과로 해석한다. */
object AiResponseParser {

    fun textOf(provider: AiProvider, body: String): String? {
        val root = MiniJson.parse(body) as? Map<*, *> ?: return null
        val text = when (provider) {
            AiProvider.GEMINI -> {
                val candidates = root["candidates"] as? List<*> ?: return null
                val content = (candidates.firstOrNull() as? Map<*, *>)?.get("content") as? Map<*, *>
                val parts = content?.get("parts") as? List<*> ?: return null
                parts.mapNotNull { (it as? Map<*, *>)?.get("text") as? String }.joinToString("")
            }
            AiProvider.OPENAI -> {
                val choices = root["choices"] as? List<*> ?: return null
                val message = (choices.firstOrNull() as? Map<*, *>)?.get("message") as? Map<*, *>
                message?.get("content") as? String
            }
            AiProvider.CLAUDE -> {
                val blocks = root["content"] as? List<*> ?: return null
                blocks.mapNotNull { block ->
                    val map = block as? Map<*, *> ?: return@mapNotNull null
                    if (map["type"] == "text") map["text"] as? String else null
                }.joinToString("")
            }
        }
        return text?.takeIf { it.isNotBlank() }
    }

    /**
     * 모델이 쓴 텍스트(코드블록·앞뒤 설명 포함 가능)를 [AiResult] 목록으로 바꾼다.
     * `id` 가 없으면 배열 순서를, 있으면 [AiItem.index] 를 기준으로 짝을 맞춘다.
     */
    fun parseResults(text: String, items: List<AiItem>, allowed: List<String>): List<AiResult> {
        val json = extractJson(text) ?: return emptyList()
        val root = MiniJson.parse(json) ?: return emptyList()
        val array: List<*> = when (root) {
            is List<*> -> root
            is Map<*, *> -> {
                val named = root["items"] ?: root["results"] ?: root["data"]
                (named as? List<*>)
                    ?: root.values.firstOrNull { it is List<*> } as? List<*>
                    ?: return emptyList()
            }
            else -> return emptyList()
        }

        val results = ArrayList<AiResult>()
        var order = 0
        for (entry in array) {
            val map = entry as? Map<*, *> ?: continue
            order++
            val rawId = map["id"] ?: map["index"]
            val index = when (rawId) {
                is Number -> rawId.toInt()
                is String -> rawId.trim().toIntOrNull()
                else -> null
            } ?: order
            val item = items.firstOrNull { it.index == index }
                ?: items.getOrNull(index - 1)
                ?: continue
            if (results.any { it.index == item.index }) continue

            val rawCategory = (map["category"] as? String).orEmpty()
            val tags = (map["tags"] as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val summary = (map["summary"] as? String)
                ?: (map["description"] as? String)
                ?: ""
            results += AiResult(
                index = item.index,
                category = normalizeCategory(rawCategory, allowed, item.category),
                tags = cleanTags(tags),
                summary = cleanSummary(summary),
            )
        }
        return results
    }

    /** 코드블록 표시·설명 문장을 걷어 내고 JSON 본문만 남긴다. */
    fun extractJson(text: String): String? {
        var body = text.trim()
        val fence = Regex("```(?:json|JSON)?\\s*([\\s\\S]*?)```").find(body)
        if (fence != null) body = fence.groupValues[1].trim()

        val objStart = body.indexOf('{')
        val arrStart = body.indexOf('[')
        val start = when {
            objStart >= 0 && arrStart >= 0 -> minOf(objStart, arrStart)
            objStart >= 0 -> objStart
            arrStart >= 0 -> arrStart
            else -> return null
        }
        val end = if (body[start] == '{') body.lastIndexOf('}') else body.lastIndexOf(']')
        if (end <= start) return null
        return body.substring(start, end + 1)
    }

    /** 앱 기본 카테고리에 없는 값은 기존 카테고리(없으면 기타)로 되돌린다. */
    fun normalizeCategory(raw: String, allowed: List<String>, fallback: String): String {
        val value = raw.trim()
        if (value.isEmpty()) return fallback
        allowed.firstOrNull { it.equals(value, ignoreCase = true) }?.let { return it }
        // "개발" 처럼 일부만 온 경우, 카테고리 이름의 첫 조각과 겹치면 그것으로 본다.
        val loose = allowed.firstOrNull { category ->
            category.split('·').any { part -> part.isNotBlank() && value.contains(part, ignoreCase = true) }
        }
        return loose ?: fallback
    }

    /** 태그에서 #·공백을 정리하고 3개까지만 남긴다. */
    fun cleanTags(raw: List<String>): List<String> {
        val seen = LinkedHashSet<String>()
        for (tag in raw) {
            val value = tag.trim().removePrefix("#").replace(Regex("\\s+"), " ").take(24)
            if (value.isNotBlank()) seen += value
            if (seen.size >= 3) break
        }
        return seen.toList()
    }

    /** 한 줄 요약: 줄바꿈·중복 공백을 없애고 길이를 자른다. */
    fun cleanSummary(raw: String): String {
        val value = raw.replace(Regex("\\s+"), " ").trim().trim('"', '\'', '“', '”', '‘', '’')
        return if (value.length > 90) value.take(89).trimEnd() + "…" else value
    }
}

/** 실제 네트워크 호출. 호출부(저장소)가 IO 디스패처에서 부른다. */
class AiClassifier(
    private val client: OkHttpClient = defaultClient(),
) {

    class AiException(val status: Int, message: String) : Exception(message)

    /**
     * 링크 한 묶음을 분류한다. 429·일시 장애는 [AiRetry] 규칙대로 기다렸다 다시 보낸다.
     * @param onRetry 재시도 직전 안내 문구(진행률 화면용)
     */
    suspend fun classifyChunk(
        provider: AiProvider,
        model: String,
        apiKey: String,
        items: List<AiItem>,
        allowedCategories: List<String> = Classifier.CATEGORIES,
        onRetry: ((String) -> Unit)? = null,
    ): List<AiResult> {
        if (items.isEmpty()) return emptyList()
        val request = AiRequests.build(
            provider = provider,
            model = model,
            apiKey = apiKey,
            system = AiPrompt.system(allowedCategories),
            user = AiPrompt.user(items),
        )

        var attempt = 1
        while (true) {
            val response = execute(request)
            if (response.code in 200..299) {
                val text = AiResponseParser.textOf(provider, response.body.orEmpty())
                    ?: throw AiException(response.code, "AI 응답을 읽지 못했어요 (빈 응답)")
                val results = AiResponseParser.parseResults(text, items, allowedCategories)
                if (results.isEmpty()) {
                    throw AiException(response.code, "AI 응답 형식을 해석하지 못했어요")
                }
                return results
            }

            val wait = AiRetry.delayMillis(response.code, response.retryAfter, attempt)
            if (wait == null) throw AiException(response.code, describe(response, apiKey))

            onRetry?.invoke(
                "요청 한도에 걸려 ${(wait + 999) / 1000}초 뒤 다시 시도해요 " +
                    "(재시도 $attempt/${AiRetry.MAX_ATTEMPTS - 1})"
            )
            delay(wait)
            attempt++
        }
    }

    /** 저장 전 키로도 확인할 수 있는 짧은 연결 테스트. 실제로 1건을 분류해 본다. */
    suspend fun testConnection(provider: AiProvider, model: String, apiKey: String): String {
        val probe = AiItem(
            index = 1,
            title = "안드로이드 개발자 문서",
            url = "https://developer.android.com/guide",
            domain = "developer.android.com",
            category = "기타",
        )
        val results = classifyChunk(provider, model, apiKey, listOf(probe))
        val first = results.firstOrNull()
            ?: throw AiException(0, "응답은 왔지만 분류 결과가 비어 있어요")
        val summary = first.summary.ifBlank { first.category }
        return "연결 성공 · ${provider.label} · $summary"
    }

    /** 응답 코드·본문을 사람이 읽을 문구로. 키 문자열은 반드시 지운다. */
    private fun describe(response: RawResponse, apiKey: String): String {
        val hint = when (response.code) {
            400 -> "요청 형식이 거부됐어요. 모델명을 확인해 주세요"
            401, 403 -> "API 키가 거부됐어요. 키와 결제/권한 상태를 확인해 주세요"
            404 -> "모델을 찾지 못했어요. 모델명을 확인해 주세요"
            429 -> "요청 한도(Rate Limit)를 넘었어요. 잠시 뒤 다시 시도해 주세요"
            in 500..599 -> "AI 서버가 잠시 응답하지 못했어요. 나중에 다시 시도해 주세요"
            else -> "요청이 실패했어요"
        }
        val detail = response.body.orEmpty()
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(160)
        val cleanDetail = AiSecrets.sanitize(detail, apiKey)
        val cleanMessage = AiSecrets.sanitize(response.message, apiKey)
        return buildString {
            append(hint)
            append(" (HTTP ${response.code}")
            if (cleanMessage.isNotBlank()) append(" · $cleanMessage")
            append(")")
            if (cleanDetail.isNotBlank()) append(" — $cleanDetail")
        }
    }

    private class RawResponse(
        val code: Int,
        val retryAfter: String?,
        val body: String?,
        val message: String,
    )

    private suspend fun execute(request: AiRequests.HttpRequest): RawResponse {
        val builder = Request.Builder().url(request.url)
        for ((name, value) in request.headers) builder.header(name, value)
        builder.post(request.body.toRequestBody(JSON_MEDIA))
        val call = client.newCall(builder.build())

        return suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { runCatching { call.cancel() } }
            call.enqueue(object : Callback {
                override fun onFailure(call: okhttp3.Call, e: IOException) {
                    if (!cont.isActive) return
                    cont.resumeWithException(
                        AiException(0, "네트워크 오류: " + (e.message ?: e.javaClass.simpleName))
                    )
                }

                override fun onResponse(call: okhttp3.Call, response: Response) {
                    val raw = response.use {
                        RawResponse(
                            code = it.code,
                            retryAfter = it.header("Retry-After"),
                            body = runCatching { it.body?.string() }.getOrNull(),
                            message = it.message,
                        )
                    }
                    if (!cont.isActive) return
                    cont.resume(raw)
                }
            })
        }
    }

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .callTimeout(150, TimeUnit.SECONDS)
            .build()
    }
}
