package com.linkdeck.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.linkdeck.app.data.ThumbnailKey
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * 링크 대표 이미지(og:image)를 가볍게 불러오는 곳.
 *
 * 무거운 이미지 라이브러리(Coil 등)를 더하지 않는다. 필요한 것은 세 가지뿐이다.
 *  1) 지금 보이는 항목만 [AsyncThumbnail] 로 불러온다(스크롤로 벗어나면 취소).
 *  2) 메모리 [LruCache] 로 같은 목록을 다시 그릴 때 즉시 보여준다.
 *  3) 앱 캐시 디렉터리에 원본 바이트를 두어, 다음에 열 때 네트워크 없이 보여준다.
 * 실패하면 조용히 아무것도 하지 않는다(깨진 이미지 아이콘을 그리지 않는다).
 */
object ThumbnailLoader {

    /** 작은 화면 썸네일이라 64장이면 목록 한두 화면을 메모리에서 바로 다시 그린다. */
    private val memory = LruCache<String, ImageBitmap>(64)

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun peek(url: String): ImageBitmap? = memory.get(url)

    /** 메모리 → 캐시 파일 → 네트워크 순으로 찾아 [widthPx]·[heightPx] 에 맞춰 줄여 디코드한다. */
    suspend fun load(context: Context, url: String, widthPx: Int, heightPx: Int): ImageBitmap? =
        withContext(Dispatchers.IO) {
            if (url.isBlank()) return@withContext null
            memory.get(url)?.let { return@withContext it }
            val file = File(cacheDir(context), ThumbnailKey.cacheFileName(url))
            val bytes = when {
                file.isFile -> runCatching { file.readBytes() }.getOrNull()
                else -> fetch(url)?.also { save(file, it) }
            } ?: return@withContext null
            val bitmap = decode(bytes, widthPx, heightPx)?.asImageBitmap() ?: return@withContext null
            memory.put(url, bitmap)
            bitmap
        }

    private fun fetch(url: String): ByteArray? {
        val request = runCatching {
            Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "image/avif,image/webp,image/*,*/*;q=0.8")
                .build()
        }.getOrNull() ?: return null
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body ?: return null
                val type = body.contentType()?.toString().orEmpty()
                if (type.isNotEmpty() && !type.startsWith("image/", ignoreCase = true)) return null
                if (body.contentLength() > MAX_BYTES) return null
                val bytes = readAtMost(body.byteStream(), MAX_BYTES)
                if (bytes.isEmpty()) null else bytes
            }
        }.getOrNull()
    }

    /** 응답을 [limit] 바이트까지만 읽는다. 길이를 알 수 없는 응답(chunked)도 안전하다. */
    private fun readAtMost(stream: java.io.InputStream, limit: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (total < limit) {
            val read = runCatching { stream.read(buffer, 0, minOf(buffer.size.toLong(), limit - total).toInt()) }
                .getOrDefault(-1)
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private fun decode(bytes: ByteArray, widthPx: Int, heightPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= widthPx && bounds.outHeight / (sample * 2) >= heightPx) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }.getOrNull()
    }

    private fun cacheDir(context: Context): File =
        File(context.applicationContext.cacheDir, "thumbs").apply { if (!exists()) mkdirs() }

    private fun save(file: File, bytes: ByteArray) {
        runCatching {
            file.writeBytes(bytes)
            prune(file.parentFile ?: return)
        }
    }

    /** 캐시가 너무 커지지 않게 오래된 파일부터 지운다(약 24MB · 400장). */
    private fun prune(dir: File) {
        val files = dir.listFiles() ?: return
        if (files.size <= MAX_FILES) return
        files.sortedBy { it.lastModified() }
            .take(files.size - MAX_FILES)
            .forEach { runCatching { it.delete() } }
    }

    private const val MAX_BYTES = 3L * 1024 * 1024
    private const val MAX_FILES = 400

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/126.0.0.0 Mobile Safari/537.36"
}

/**
 * 48dp 목록용·86dp 격자용 썸네일.
 *
 * 이미지가 없거나 실패하면 옅은 회색 판만 남기고 아이콘·깨진 이미지는 그리지 않는다.
 * 크기는 부모([modifier])가 정하고, 여기서는 둥근 모서리와 채우기 방식만 맞춘다.
 */
@Composable
fun AsyncThumbnail(
    url: String,
    modifier: Modifier = Modifier,
    corner: Dp = 10.dp,
    placeholder: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceVariant,
) {
    // 주소가 비면 아무것도 그리지 않는다(이전 게시물 그림이 남을 자리도 없다).
    if (url.isBlank()) return
    val context = LocalContext.current
    val density = LocalDensity.current
    // 48dp·86dp 어디에 쓰이든 2배 밀도 화면에서 충분한 크기로 한 번만 디코드한다.
    val targetPx = remember(density) { with(density) { 120.dp.roundToPx() } }
    // 1.8.6 수정: produceState 는 key1 이 바뀌어도 내부 상태를 initialValue 로 되돌리지 않고
    // 직전 값을 그대로 들고 있다(내부 remember 에 키가 없다). 그래서 목록·상세 창에서 게시물이
    // 바뀌어도 이전 게시물 그림이 남았고, 값이 null 이 아니라 새 그림도 받지 않았다.
    // url 을 키로 상태를 통째로 새로 만들면, 캐시에 없는 새 주소는 첫 프레임부터 빈 판이고
    // 캐시에 있는 주소는 첫 프레임부터 바로 그려진다.
    var bitmap by remember(url) { mutableStateOf(ThumbnailLoader.peek(url)) }
    LaunchedEffect(url) {
        if (ThumbnailKey.shouldLoad(url, bitmap)) {
            bitmap = ThumbnailLoader.load(context.applicationContext, url, targetPx, targetPx)
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(placeholder),
    ) {
        bitmap?.let { image ->
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
