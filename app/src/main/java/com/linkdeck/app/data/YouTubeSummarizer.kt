package com.linkdeck.app.data

import kotlinx.coroutines.delay
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * 실제 네트워크 호출: 영상 페이지 GET → 자막 GET → AI 요약 요청.
 * 순수 해석 로직(주소·자막·프롬프트)은 YouTubeParsing.kt 에 있고, 이 파일은 그 결과를 받아 쓴다.
 */

/** 유튜브 요약 실패 이유. 화면에는 [message] 만 보여준다. */
class SummaryException(val kind: Kind, message: String) : Exception(message) {
    enum class Kind { INVALID_URL, NO_CAPTIONS, NETWORK, AI, EMPTY }
}

/** 실제 네트워크 호출. 호출부(저장소)가 IO 디스패처에서 부른다. */
class YouTubeSummarizer(
    private val client: OkHttpClient = defaultClient(),
) {

    suspend fun summarize(
        provider: AiProvider,
        model: String,
        apiKey: String,
        videoUrl: String,
        fallbackTitle: String = "",
    ): YouTubeSummary {
        val videoId = YouTubeUrl.videoId(videoUrl)
            ?: throw SummaryException(SummaryException.Kind.INVALID_URL, "유튜브 영상 주소가 아니에요")

        val html = fetch("${YouTubeUrl.watchUrl(videoId)}&hl=ko&gl=KR&has_verified=1")
            ?: throw SummaryException(SummaryException.Kind.NETWORK, "유튜브 페이지를 열지 못했어요 (네트워크 확인)")
        val info = YouTubePage.info(html)
        val title = info.title.ifBlank { fallbackTitle }

        val track = YouTubePage.pick(info.tracks)
        val transcript = if (track != null) fetchCaption(track.baseUrl) else ""

        if (transcript.length < 40) {
            if (provider != AiProvider.GEMINI) {
                throw SummaryException(
                    SummaryException.Kind.NO_CAPTIONS,
                    "이 영상에는 쓸 만한 자막이 없어요. 자막 없는 영상 요약은 Gemini 키에서만 지원해요",
                )
            }
            val request = AiRequests.geminiVideoAnalysis(
                model = model,
                apiKey = apiKey,
                videoUrl = YouTubeUrl.watchUrl(videoId),
                prompt = YouTubePrompt.videoDirect(title, info.channel),
            )
            val text = send(request, provider, apiKey)
            val summary = YouTubePrompt.clean(text)
            if (summary.isBlank()) {
                throw SummaryException(SummaryException.Kind.EMPTY, "AI 가 요약을 돌려주지 않았어요")
            }
            return YouTubeSummary(summary = summary, via = "gemini-video")
        }

        val clipped = CaptionText.clip(transcript)
        val request = AiRequests.buildText(
            provider = provider,
            model = model,
            apiKey = apiKey,
            system = YouTubePrompt.SYSTEM,
            user = YouTubePrompt.user(title, info.channel, clipped),
        )
        val text = send(request, provider, apiKey)
        val summary = YouTubePrompt.clean(text)
        if (summary.isBlank()) {
            throw SummaryException(SummaryException.Kind.EMPTY, "AI 가 요약을 돌려주지 않았어요")
        }
        return YouTubeSummary(
            summary = summary,
            via = "captions",
            language = track?.lang.orEmpty(),
            transcriptChars = clipped.length,
        )
    }

    /** 페이지/자막 GET. 실패하면 null. */
    private fun fetch(url: String): String? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "ko-KR,ko;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.string()?.takeIf { it.isNotBlank() }
        }
    }.getOrNull()

    /** 자막은 XML 을 먼저 받고, 비어 있으면 JSON3 로 다시 받는다. */
    private fun fetchCaption(baseUrl: String): String {
        val xml = fetch(baseUrl).orEmpty()
        if (xml.isNotBlank()) {
            val text = CaptionText.parse(xml)
            if (text.length >= 40) return text
        }
        val json = fetch(YouTubePage.withFormat(baseUrl, "json3")).orEmpty()
        if (json.isNotBlank()) {
            val text = CaptionText.parse(json)
            if (text.isNotBlank()) return text
        }
        return ""
    }

    /** AI 요청 + 429/5xx 재시도. 응답 본문에서 모델 텍스트만 꺼낸다. */
    private suspend fun send(request: AiRequests.HttpRequest, provider: AiProvider, apiKey: String): String {
        var attempt = 1
        while (true) {
            val (code, retryAfter, body) = execute(request)
            if (code in 200..299) {
                return AiResponseParser.textOf(provider, body.orEmpty())
                    ?: throw SummaryException(SummaryException.Kind.EMPTY, "AI 응답을 읽지 못했어요 (빈 응답)")
            }
            val wait = AiRetry.delayMillis(code, retryAfter, attempt)
            if (wait == null) {
                val message = when {
                    code == 0 -> "AI 서버에 연결하지 못했어요 (네트워크 확인)"
                    code == 400 -> "AI 요청이 거부됐어요. 모델명을 확인해 주세요"
                    code == 401 || code == 403 -> "AI 키가 거부됐어요. 키와 결제/권한 상태를 확인해 주세요"
                    code == 404 -> "AI 모델을 찾지 못했어요. 모델명을 확인해 주세요"
                    code == 429 -> "AI 요청 한도를 넘었어요. 잠시 뒤 다시 시도해 주세요"
                    code in 500..599 -> "AI 서버가 잠시 응답하지 못했어요"
                    else -> "AI 요청이 실패했어요 (HTTP $code)"
                }
                throw SummaryException(SummaryException.Kind.AI, AiSecrets.sanitize(message, apiKey))
            }
            delay(wait)
            attempt++
        }
    }

    private data class Raw(val code: Int, val retryAfter: String?, val body: String?)

    private fun execute(request: AiRequests.HttpRequest): Raw {
        val builder = Request.Builder().url(request.url)
        for ((name, value) in request.headers) builder.header(name, value)
        builder.post(request.body.toRequestBody(JSON_MEDIA))
        return try {
            client.newCall(builder.build()).execute().use { response ->
                Raw(response.code, response.header("Retry-After"), response.body?.string())
            }
        } catch (t: Throwable) {
            Raw(0, null, null)
        }
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/126.0.0.0 Mobile Safari/537.36"

        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(120, TimeUnit.SECONDS)
            .build()
    }
}
