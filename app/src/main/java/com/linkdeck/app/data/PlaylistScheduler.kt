package com.linkdeck.app.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import com.linkdeck.app.LinkDeckApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * 재생목록 백그라운드 동기화 예약.
 *
 * WorkManager 를 새로 넣지 않고 AlarmManager 의 반복 알람으로 처리한다.
 * (앱 크기·R8 빌드 시간을 늘리지 않으려는 선택. 1시간 이상 간격이라 반복 알람으로 충분하다)
 *
 * 주의: 안드로이드는 배터리 절약(도즈)에서 이런 알람을 늦출 수 있다.
 * 그래서 앱을 열 때도 한 번 더 확인하고(10분에 한 번), 필요하면 시트의 `지금 동기화`로 즉시 실행한다.
 */
object PlaylistScheduler {

    const val ACTION_SYNC = "com.linkdeck.app.action.SYNC_PLAYLISTS"
    private const val REQUEST = 1600
    private const val TAG = "PlaylistScheduler"

    /**
     * 설정된 주기로 반복 알람을 잡는다.
     * [force] 가 false 면 이미 잡아 둔 예약이 남아 있을 때 다시 잡지 않는다
     * (앱을 열 때마다 예약이 미뤄지지 않게).
     */
    fun reschedule(context: Context, force: Boolean = false) {
        val store = PlaylistStore(context)
        val data = store.load()
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = pendingIntent(context)
        val hours = data.settings.intervalHours

        if (hours <= 0) {
            runCatching { manager.cancel(pending) }
            if (data.scheduledAt != 0L) store.save(data.copy(scheduledAt = 0L))
            return
        }

        val now = System.currentTimeMillis()
        if (!force && data.scheduledAt > now) return

        val interval = TimeUnit.HOURS.toMillis(hours.toLong())
        val scheduled = runCatching {
            manager.setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + interval,
                interval,
                pending,
            )
        }
        if (scheduled.isSuccess) {
            store.save(data.copy(scheduledAt = now + interval))
        } else {
            Log.w(TAG, "재생목록 알람을 잡지 못했습니다.", scheduled.exceptionOrNull())
        }
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, PlaylistSyncReceiver::class.java).setAction(ACTION_SYNC)
        return PendingIntent.getBroadcast(
            context,
            REQUEST,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

/** 알람이 울리면 등록된 재생목록을 한 번 읽어 보관함에 넣는다. */
class PlaylistSyncReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? LinkDeckApp ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.repository.syncPlaylists(manual = false)
            } catch (t: Throwable) {
                Log.w("PlaylistSyncReceiver", "재생목록 동기화에 실패했습니다.", t)
            } finally {
                runCatching { pending.finish() }
            }
        }
    }
}

/** 재부팅하면 알람이 사라지므로 다시 잡는다. */
class PlaylistBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        runCatching { PlaylistScheduler.reschedule(context, force = true) }
    }
}
