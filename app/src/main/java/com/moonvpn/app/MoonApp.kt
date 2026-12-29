package com.moonvpn.app

import android.app.Application
import android.os.Build
import com.moonvpn.app.update.DailyWorker
import com.moonvpn.app.util.Notifier
import java.io.File

class MoonApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // The Psiphon tunnel runs in its own process and must not schedule work or notifications there.
        if (processName().endsWith(":psiphon")) return
        Notifier.ensureChannels(this)
        DailyWorker.schedule(this)
    }

    private fun processName(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) return Application.getProcessName()
        return runCatching {
            File("/proc/self/cmdline").readBytes().takeWhile { it != 0.toByte() }.toByteArray().toString(Charsets.UTF_8)
        }.getOrDefault("")
    }
}
