package com.weiqi.start

import android.app.Application
import com.weiqi.start.core.AppLauncherHelper
import com.weiqi.start.data.WeiQiPrefs

class WeiQiApplication : Application() {
    lateinit var prefs: WeiQiPrefs
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = WeiQiPrefs(this)
        if (prefs.aiAppPackage.isNullOrBlank()) {
            prefs.aiAppPackage = AppLauncherHelper.findDefaultInstalledAiApp(this)
        }
    }
}
