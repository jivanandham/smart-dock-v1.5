package com.example

import android.app.Application
import com.example.core.DockLog
import com.example.data.net.DockHttp

class SmartDockApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        DockHttp.init(this)
        com.example.premium.PremiumManager.init(this)
        DockLog.i("app", "started", "version" to BuildConfig.VERSION_NAME, "debug" to BuildConfig.DEBUG)
    }
}
