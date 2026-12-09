package com.linkdeck.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * 실제 브라우저(WebView)로 한 번 열어 최종 주소·제목·og 값을 읽는 마지막 수단.
 *
 * `share.google`·`search.app` 은 OkHttp 로 열면 403 이거나 자바스크립트·쿠키로 넘기는 빈 페이지라
 * 제목도 최종 주소도 얻지 못한다. 그런 링크만 여기로 넘어온다.
 *
 * - 화면에 붙이지 않는(오프스크린) WebView 라 사용자에게 보이지 않는다.
 * - 8초 안에 끝나지 않으면 포기하고 호출한 쪽이 원래 값을 쓴다.
 * - 이미지는 받지 않고(`loadsImagesAutomatically = false`) 제목·og 태그만 읽는다.
 */
class WebViewResolver(private val context: Context) {

    data class Result(
        val finalUrl: String,
        val title: String,
        val description: String,
        val imageUrl: String,
    )

    /**
     * 앱을 열 때 여러 링크를 동시에 받아 오므로 WebView 는 한 번에 하나씩만 만든다.
     * (40건 묶음에서 WebView 6개가 동시에 뜨면 저사양 폰에서 메모리가 버티지 못한다.)
     */
    private val gate = Mutex()

    /** [url] 을 열어 결과를 돌려준다. 끝내지 못하면 null. */
    suspend fun resolve(url: String, timeoutMs: Long = TIMEOUT_MS): Result? =
        withContext(Dispatchers.Main) {
            gate.withLock {
                withTimeoutOrNull(timeoutMs) {
                    runCatching { load(url) }.getOrNull()
                }
            }
        }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun load(url: String): Result? = suspendCancellableCoroutine { cont ->
        val webView = runCatching { WebView(context.applicationContext) }.getOrNull()
        if (webView == null) {
            cont.resume(null)
            return@suspendCancellableCoroutine
        }
        var settled = false

        fun finish(result: Result?) {
            if (settled) return
            settled = true
            runCatching { webView.stopLoading() }
            runCatching { webView.destroy() }
            if (cont.isActive) cont.resume(result)
        }

        runCatching {
            webView.settings.javaScriptEnabled = true
            webView.settings.domStorageEnabled = true
            webView.settings.loadsImagesAutomatically = false
            webView.settings.blockNetworkImage = true
            webView.settings.userAgentString = USER_AGENT
        }.onFailure {
            finish(null)
            return@suspendCancellableCoroutine
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                false

            override fun onPageFinished(view: WebView, pageUrl: String) {
                if (settled) return
                // 아직 짧은 주소에 머물러 있으면 자바스크립트가 넘겨 주기를 조금 더 기다린다.
                if (MetadataHeuristics.isRedirectWrapper(pageUrl)) return
                view.evaluateJavascript(EXTRACT_JS) { raw ->
                    val result = parseResult(pageUrl, raw)
                    // Threads `/share/...` 는 자바스크립트로 `/@글쓴이/post/번호` 로 넘어간다.
                    // 아직 공유 주소에 머물러 있으면 끝내지 말고 그 주소가 바뀌기를 더 기다린다(1.8.4).
                    if (result != null && MetadataHeuristics.isThreadsShareUrl(result.finalUrl)) return@evaluateJavascript
                    finish(result)
                }
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: android.webkit.WebResourceError,
            ) {
                if (request.isForMainFrame) finish(null)
            }
        }

        cont.invokeOnCancellation { runCatching { webView.destroy() } }
        runCatching { webView.loadUrl(url) }.onFailure { finish(null) }
    }

    /** `evaluateJavascript` 결과(JSON 문자열로 감싸진 JSON)를 [Result] 로 푼다. */
    private fun parseResult(pageUrl: String, raw: String?): Result? {
        if (raw.isNullOrBlank() || raw == "null") return Result(pageUrl, "", "", "")
        val inner = when (val value = MiniJson.parse(raw)) {
            is String -> value
            else -> raw
        }
        val map = MiniJson.parse(inner) as? Map<*, *> ?: return Result(pageUrl, "", "", "")
        val href = MiniJson.str(map, "href").orEmpty().trim().ifBlank { pageUrl }
        val title = MiniJson.str(map, "title").orEmpty()
        val description = MiniJson.str(map, "description").orEmpty()
        val image = MetadataHeuristics.resolveImageUrl(MiniJson.str(map, "image"), href).orEmpty()
        return Result(
            finalUrl = href,
            title = title.replace(Regex("\\s+"), " ").trim(),
            description = description.replace(Regex("\\s+"), " ").trim(),
            imageUrl = image,
        )
    }

    companion object {
        /** WebView 로 기다리는 최대 시간. 넘으면 OkHttp 결과를 그대로 쓴다. */
        const val TIMEOUT_MS = 8_000L

        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/126.0.0.0 Mobile Safari/537.36"

        /** 제목·og 태그만 뽑아 JSON 으로 돌려주는 스크립트. */
        private const val EXTRACT_JS = """
            (function() {
              try {
                function meta(name) {
                  var el = document.querySelector('meta[property="' + name + '"]') ||
                           document.querySelector('meta[name="' + name + '"]');
                  return el ? (el.getAttribute('content') || '') : '';
                }
                return JSON.stringify({
                  href: location.href || '',
                  title: document.title || '',
                  description: meta('og:description') || meta('description') || meta('twitter:description'),
                  image: meta('og:image:secure_url') || meta('og:image') || meta('twitter:image')
                });
              } catch (e) { return ''; }
            })()
        """
    }
}
