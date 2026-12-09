package com.linkdeck.app

import android.app.Application
import com.linkdeck.app.data.LinkRepository

class LinkDeckApp : Application() {

    val repository: LinkRepository by lazy { LinkRepository(this) }
}
