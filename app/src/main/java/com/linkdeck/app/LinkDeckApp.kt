package com.linkdeck.app

import android.app.Application
import com.linkdeck.app.data.LinkRepository
import com.linkdeck.app.data.PlaylistScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class LinkDeckApp : Application() {

    val repository: LinkRepository by lazy { LinkRepository(this) }

    override fun onCreate() {
        super.onCreate()
        // 앱 프로세스가 새로 뜰 때마다 재생목록 반복 알람을 다시 잡는다.
        // 업데이트·강제 종료 뒤에는 안드로이드가 알람을 지우므로, 여기서 복구하지 않으면
        // 다음 설정 변경 전까지 백그라운드 동기화가 멈춘 채로 남는다(보관함은 앱을 열 때 채워짐).
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { PlaylistScheduler.reschedule(this@LinkDeckApp, force = true) }
        }
    }
}
