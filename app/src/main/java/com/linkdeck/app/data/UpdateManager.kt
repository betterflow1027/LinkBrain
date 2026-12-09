package com.linkdeck.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * GitHub Releases(공개 저장소 betterflow1027/LinkBrain)에서 새 버전을 확인하고 내려받아 설치 화면으로 넘긴다.
 * 서명 키가 같아야 기존 앱 위에 업데이트로 설치되므로, 빌드도 같은 keystore 로 서명한다.
 */
class UpdateManager(context: Context) {

    private val appContext = context.applicationContext

    data class UpdateInfo(
        val version: String,
        val notes: String,
        val apkUrl: String,
        val releaseUrl: String,
        val size: Long,
    )

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 지금 설치된 버전. (매니페스트의 versionName 을 그대로 읽는다) */
    val currentVersion: String = runCatching {
        @Suppress("DEPRECATION")
        appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName
    }.getOrNull().orEmpty().ifBlank { "0" }

    fun lastCheckedAt(): Long = prefs.getLong(KEY_LAST_CHECK, 0L)

    fun markChecked(now: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
    }

    /** 하루에 한 번만 자동으로 확인한다. */
    fun isCheckDue(now: Long = System.currentTimeMillis()): Boolean =
        now - lastCheckedAt() > DAY_MILLIS

    /** 최신 릴리스를 확인하고, 지금 버전보다 높을 때만 정보를 돌려준다. */
    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(LATEST_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
            .build()
        val body = try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                response.body?.string()
            }
        } catch (t: Throwable) {
            null
        } ?: return@withContext null
        parse(body)
    }

    private fun parse(body: String): UpdateInfo? {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val tag = root.optString("tag_name").ifBlank { root.optString("name") }
        val version = tag.trim().removePrefix("v").removePrefix("V")
        if (version.isBlank()) return null
        if (compareVersions(version, currentVersion) <= 0) return null

        var apkUrl = ""
        var size = 0L
        val assets = root.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                val url = asset.optString("browser_download_url")
                if (url.isNotBlank()) {
                    apkUrl = url
                    size = asset.optLong("size")
                    break
                }
            }
        }
        if (apkUrl.isBlank()) return null
        return UpdateInfo(
            version = version,
            notes = root.optString("body").trim(),
            apkUrl = apkUrl,
            releaseUrl = root.optString("html_url"),
            size = size,
        )
    }

    /** APK 를 cacheDir/updates 로 내려받는다. 진행률은 0~100. */
    suspend fun download(info: UpdateInfo, onProgress: (Int) -> Unit): File? = withContext(Dispatchers.IO) {
        val dir = File(appContext.cacheDir, "updates")
        runCatching { dir.mkdirs() }
        dir.listFiles()?.forEach { runCatching { it.delete() } }
        val target = File(dir, "LinkDeck-${info.version}.apk")
        val request = Request.Builder()
            .url(info.apkUrl)
            .header("User-Agent", USER_AGENT)
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body ?: return@withContext null
                val total = if (body.contentLength() > 0) body.contentLength() else info.size
                body.byteStream().use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var written = 0L
                        var lastPercent = -1
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            written += read
                            if (total > 0) {
                                val percent = ((written * 100) / total).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    onProgress(percent)
                                }
                            }
                        }
                    }
                }
            }
            if (target.length() > 0) target else null
        } catch (t: Throwable) {
            runCatching { target.delete() }
            null
        }
    }

    /** '알 수 없는 앱 설치' 권한이 있는지. */
    fun canInstall(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        appContext.packageManager.canRequestPackageInstalls()
    } else {
        true
    }

    /** 권한이 없을 때 시스템 설정 화면으로 안내한다. */
    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            .setData(Uri.parse("package:${appContext.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { appContext.startActivity(intent) }
    }

    fun openReleasePage(info: UpdateInfo) {
        if (info.releaseUrl.isBlank()) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(info.releaseUrl))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { appContext.startActivity(intent) }
    }

    /** 내려받은 APK 를 시스템 설치 화면으로 넘긴다. */
    fun install(file: File): Boolean {
        val uri = runCatching {
            FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
        }.getOrNull() ?: return false
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { appContext.startActivity(intent); true }.getOrDefault(false)
    }

    companion object {
        private const val LATEST_URL = "https://api.github.com/repos/betterflow1027/LinkBrain/releases/latest"
        private const val USER_AGENT = "LinkDeck-Android"
        private const val PREFS = "linkdeck_update"
        private const val KEY_LAST_CHECK = "last_check"
        private const val DAY_MILLIS = 24L * 60 * 60 * 1000

        /** "1.10.0" > "1.9.3" 처럼 숫자 구간끼리 비교한다. */
        fun compareVersions(a: String, b: String): Int {
            fun parts(value: String) = value.split(Regex("[^0-9]+"))
                .filter { it.isNotEmpty() }
                .map { it.toIntOrNull() ?: 0 }
            val left = parts(a)
            val right = parts(b)
            val size = maxOf(left.size, right.size)
            for (i in 0 until size) {
                val x = left.getOrElse(i) { 0 }
                val y = right.getOrElse(i) { 0 }
                if (x != y) return x.compareTo(y)
            }
            return 0
        }
    }
}
