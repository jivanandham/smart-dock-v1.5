package com.example

import android.app.Application
import com.example.core.DockLog
import com.example.data.net.DockHttp

@dagger.hilt.android.HiltAndroidApp
class SmartDockApp : Application(), androidx.work.Configuration.Provider {
    @javax.inject.Inject lateinit var workerFactory: androidx.hilt.work.HiltWorkerFactory

    override val workManagerConfiguration: androidx.work.Configuration
        get() = androidx.work.Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        DockHttp.init(this)
        com.example.premium.PremiumManager.init(this)
        com.example.data.sync.WeatherSyncWorker.schedule(this)
        DockLog.i("app", "started", "version" to BuildConfig.VERSION_NAME, "debug" to BuildConfig.DEBUG)
    }
}
