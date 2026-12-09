package com.linkdeck.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * 폰에서 직접 HTTP 로 리다이렉트를 따라가 최종 주소 / 제목 / 설명을 뽑는다.
 * share.google, search.app 처럼 제목이 비어 있는 짧은 링크를 채우는 데 쓰인다.
 */
class MetadataResolver(context: Context) {

    data class Metadata(
        val title: String,
        val description: String,
        val finalUrl: String,
        val reachable: Boolean,
    )

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .cache(Cache(File(context.cacheDir, "linkdeck-http"), 8L * 1024 * 1024))
        .build()

    suspend fun resolve(url: String): Metadata? = withContext(Dispatchers.IO) {
        val request = try {
            Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "ko-KR,ko;q=0.9,en-US;q=0.8,en;q=0.7")
                .build()
        } catch (t: Throwable) {
            return@withContext null
        }

        try {
            client.newCall(request).execute().use { response ->
                val finalUrl = response.request.url.toString()
                val body = response.body ?: return@withContext Metadata("", "", finalUrl, response.isSuccessful)
                val contentType = body.contentType()
                val mime = contentType?.toString().orEmpty()
                if (mime.isNotEmpty() && !mime.contains("html", ignoreCase = true)) {
                    return@withContext Metadata("", "", finalUrl, response.isSuccessful)
                }
                val html = try {
                    response.peekBody(MAX_BYTES).string()
                } catch (t: Throwable) {
                    ""
                }
                if (html.isBlank()) {
                    return@withContext Metadata("", "", finalUrl, response.isSuccessful)
                }
                val parsed = parse(html, finalUrl)
                Metadata(parsed.first, parsed.second, finalUrl, response.isSuccessful)
            }
        } catch (t: Throwable) {
            null
        }
    }

    private fun parse(html: String, baseUrl: String): Pair<String, String> {
        val doc = try {
            Jsoup.parse(html, baseUrl)
        } catch (t: Throwable) {
            return "" to ""
        }
        val ogTitle = doc.selectFirst("meta[property=og:title]")?.attr("content")
        val twitterTitle = doc.selectFirst("meta[name=twitter:title]")?.attr("content")
        val docTitle = doc.title()
        val ogDesc = doc.selectFirst("meta[property=og:description]")?.attr("content")
        val metaDesc = doc.selectFirst("meta[name=description]")?.attr("content")
        val twitterDesc = doc.selectFirst("meta[name=twitter:description]")?.attr("content")

        val title = sequenceOf(ogTitle, twitterTitle, docTitle)
            .mapNotNull { it?.trim() }
            .firstOrNull { it.isNotBlank() && !isPlaceholderTitle(it, baseUrl) }
            .orEmpty()

        val description = sequenceOf(ogDesc, metaDesc, twitterDesc)
            .mapNotNull { it?.trim() }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()

        return title.clean().take(300) to description.clean().take(500)
    }

    private fun isPlaceholderTitle(title: String, finalUrl: String): Boolean {
        val t = title.trim().lowercase()
        if (t in PLACEHOLDER_TITLES) return true
        val host = UrlUtils.domainOf(finalUrl)
        if (host.contains("google.") && (t == "google" || t.startsWith("google 검색"))) return true
        if (t.length <= 2) return true
        return false
    }

    private fun String.clean(): String = this
        .replace(Regex("\\s+"), " ")
        .replace("\u200b", "")
        .trim()

    companion object {
        private const val MAX_BYTES = 700_000L
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/126.0.0.0 Mobile Safari/537.36"

        private val PLACEHOLDER_TITLES = setOf(
            "google", "redirecting", "redirecting…", "just a moment...", "attention required! | cloudflare",
            "access denied", "403 forbidden", "404 not found", "page not found", "not found",
            "잠시만 기다려 주세요...", "잠시만 기다려 주세요", "share.google", "before you continue",
            "before you continue to google", "bot verification",
        )
    }
}
