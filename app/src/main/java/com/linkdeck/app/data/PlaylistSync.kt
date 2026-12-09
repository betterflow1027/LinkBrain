package com.linkdeck.app.data

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** 등록된 유튜브 재생목록 하나. */
data class PlaylistSource(
    /** 앱 안에서만 쓰는 고유 키 */
    val id: String,
    /** `PL…`, `UU…` 같은 유튜브 재생목록 ID */
    val playlistId: String,
    /** 사용자가 붙인 이름 (비어 있으면 재생목록 제목) */
    val label: String = "",
    /** 새로 들어오는 영상에 붙일 태그 (비어 있으면 분류기가 붙이는 태그만) */
    val tag: String = "",
    /** 새로 들어오는 영상의 카테고리 (비어 있으면 분류기 판단: 보통 `영상`) */
    val category: String = "",
    val enabled: Boolean = true,
    /** 마지막으로 동기화를 시도한 시각 (성공·실패 모두) */
    val lastSyncAt: Long = 0L,
    /** 마지막 동기화에서 새로 들어간 영상 수 */
    val lastAdded: Int = 0,
    /** 마지막 동기화 실패 안내. 비어 있으면 정상. */
    val lastError: String = "",
    /** 피드가 알려준 재생목록 제목 */
    val feedTitle: String = "",
) {
    val displayName: String get() = label.ifBlank { feedTitle }.ifBlank { playlistId }

    val shortId: String
        get() = if (playlistId.length > 14) playlistId.take(12) + "…" else playlistId
}

/** 재생목록 동기화 설정. */
data class PlaylistSettings(
    /** 앱을 열 때 자동으로 한 번 읽어올지 */
    val autoOnOpen: Boolean = true,
    /** 백그라운드 주기(시간). 0 이면 끔. */
    val intervalHours: Int = 3,
) {
    val intervalLabel: String get() = if (intervalHours <= 0) "끔" else "${intervalHours}시간"

    companion object {
        /** 고를 수 있는 백그라운드 주기. 0 = 끔 */
        val INTERVALS = listOf(0, 1, 3, 6, 12)

        fun labelOf(hours: Int): String = if (hours <= 0) "끔" else "${hours}시간"
    }
}

/** 저장 단위. */
data class PlaylistData(
    val items: List<PlaylistSource> = emptyList(),
    val settings: PlaylistSettings = PlaylistSettings(),
    /** 앱 전체 기준 마지막 동기화 시각(앱 열 때 중복 실행을 막는 용도) */
    val lastRunAt: Long = 0L,
    /** 백그라운드 알람을 잡아 둔 시각(이미 잡혀 있으면 다시 잡지 않는다) */
    val scheduledAt: Long = 0L,
)

/** 한 번의 동기화 결과. */
data class PlaylistSyncReport(
    val synced: Int = 0,
    val added: Int = 0,
    val failed: Int = 0,
    val firstError: String = "",
    val items: List<PlaylistSource> = emptyList(),
    val skipped: Boolean = false,
) {
    val changed: Boolean get() = added > 0
}

/** 재생목록 추가 결과. */
data class PlaylistAddResult(
    val ok: Boolean,
    val message: String,
    val source: PlaylistSource? = null,
    val added: Int = 0,
    val total: Int = 0,
    val items: List<PlaylistSource> = emptyList(),
)

/**
 * 재생목록 설정 저장소.
 *
 * DB 스키마를 올리지 않고 SharedPreferences 에 JSON 한 덩어리로 둔다.
 * 항목이 많지 않고(보통 몇 개), 통째로 읽고 쓰므로 마이그레이션 위험이 없다.
 * 안드로이드 자동 백업에도 함께 실린다.
 */
class PlaylistStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): PlaylistData {
        val raw = prefs.getString(KEY, null) ?: return PlaylistData()
        return runCatching { read(JSONObject(raw)) }.getOrDefault(PlaylistData())
    }

    fun save(data: PlaylistData) {
        prefs.edit().putString(KEY, write(data).toString()).apply()
    }

    private fun read(root: JSONObject): PlaylistData {
        val settingsJson = root.optJSONObject("settings")
        val settings = PlaylistSettings(
            autoOnOpen = settingsJson?.optBoolean("autoOnOpen", true) ?: true,
            intervalHours = settingsJson?.optInt("intervalHours", 3) ?: 3,
        )
        val array = root.optJSONArray("items") ?: JSONArray()
        val items = buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val playlistId = item.optString("playlistId", "")
                if (playlistId.isBlank()) continue
                add(
                    PlaylistSource(
                        id = item.optString("id", "").ifBlank { "pl-$playlistId" },
                        playlistId = playlistId,
                        label = item.optString("label", ""),
                        tag = item.optString("tag", ""),
                        category = item.optString("category", ""),
                        enabled = item.optBoolean("enabled", true),
                        lastSyncAt = item.optLong("lastSyncAt", 0L),
                        lastAdded = item.optInt("lastAdded", 0),
                        lastError = item.optString("lastError", ""),
                        feedTitle = item.optString("feedTitle", ""),
                    ),
                )
            }
        }
        return PlaylistData(
            items = items,
            settings = settings,
            lastRunAt = root.optLong("lastRunAt", 0L),
            scheduledAt = root.optLong("scheduledAt", 0L),
        )
    }

    private fun write(data: PlaylistData): JSONObject {
        val array = JSONArray()
        for (item in data.items) {
            array.put(JSONObject().apply {
                put("id", item.id)
                put("playlistId", item.playlistId)
                put("label", item.label)
                put("tag", item.tag)
                put("category", item.category)
                put("enabled", item.enabled)
                put("lastSyncAt", item.lastSyncAt)
                put("lastAdded", item.lastAdded)
                put("lastError", item.lastError)
                put("feedTitle", item.feedTitle)
            })
        }
        return JSONObject().apply {
            put("version", 1)
            put("items", array)
            put("settings", JSONObject().apply {
                put("autoOnOpen", data.settings.autoOnOpen)
                put("intervalHours", data.settings.intervalHours)
            })
            put("lastRunAt", data.lastRunAt)
            put("scheduledAt", data.scheduledAt)
        }
    }

    companion object {
        private const val PREFS = "linkdeck-playlists"
        private const val KEY = "playlist_sync_v1"
    }
}

/**
 * 유튜브 재생목록 RSS 다운로드.
 * 로그인·API 키 없이 공개/일부공개 재생목록만 읽는다.
 */
class PlaylistFetcher {

    /** (피드, 오류 안내) — 둘 중 하나만 채워진다. */
    data class Result(val feed: PlaylistFeed?, val error: String = "")

    fun fetch(playlistId: String): Result {
        val request = Request.Builder()
            .url(YouTubePlaylist.feedUrl(playlistId))
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/atom+xml,application/xml,text/xml;q=0.9,*/*;q=0.8")
            .get()
            .build()
        val response = try {
            client.newCall(request).execute()
        } catch (e: Exception) {
            return Result(null, "네트워크에 연결하지 못했어요. 연결을 확인한 뒤 다시 시도해 주세요.")
        }
        response.use { res ->
            if (!res.isSuccessful) {
                return Result(null, errorFor(res.code))
            }
            val body = try {
                res.body?.string().orEmpty()
            } catch (e: Exception) {
                return Result(null, "응답을 읽지 못했어요. 다시 시도해 주세요.")
            }
            val feed = PlaylistRss.parse(body)
                ?: return Result(
                    null,
                    "재생목록 피드를 읽지 못했어요. '공개' 또는 '일부공개' 재생목록인지 확인해 주세요.",
                )
            return Result(feed)
        }
    }

    private fun errorFor(code: Int): String = when (code) {
        404 -> "재생목록을 찾을 수 없어요. 비공개이거나 삭제된 재생목록이에요. " +
            "유튜브에서 '공개' 또는 '일부공개'로 바꾼 뒤 다시 시도해 주세요."
        403, 429 -> "유튜브가 잠시 요청을 막았어요(HTTP $code). 조금 뒤에 다시 시도해 주세요."
        in 500..599 -> "유튜브 쪽에 문제가 생겼어요(HTTP $code). 조금 뒤에 다시 시도해 주세요."
        else -> "재생목록을 읽지 못했어요(HTTP $code)."
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/126.0 Mobile Safari/537.36"

        /** 재생목록 몇 개를 읽는 데만 쓰므로 연결·읽기 시간을 짧게 잡는다. */
        private val client: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .callTimeout(25, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()
        }
    }
}
