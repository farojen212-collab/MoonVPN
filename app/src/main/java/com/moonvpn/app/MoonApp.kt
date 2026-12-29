package com.moonvpn.app

import android.app.Application
import com.moonvpn.app.update.DailyWorker
import com.moonvpn.app.util.Notifier

class MoonApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.ensureChannels(this)
        DailyWorker.schedule(this)
    }
}
