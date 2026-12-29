package com.moonvpn.app.core

import android.content.Context
import go.Seq
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import java.util.concurrent.atomic.AtomicBoolean

object CoreRuntime {
    private val initialized = AtomicBoolean(false)

    fun ensureEnv(context: Context) {
        if (initialized.get()) return
        synchronized(this) {
            if (initialized.get()) return
            val app = context.applicationContext
            Seq.setContext(app)
            val assetPath = app.getDir("assets", Context.MODE_PRIVATE).absolutePath
            Libv2ray.initCoreEnv(assetPath, Prefs.xudpKey(app))
            initialized.set(true)
        }
    }

    fun version(): String {
        return try {
            Libv2ray.checkVersionX()
        } catch (_: Throwable) {
            ""
        }
    }

    private object NoopCallback : CoreCallbackHandler {
        override fun onEmitStatus(p0: Long, p1: String?): Long = 0L
        override fun shutdown(): Long = 0L
        override fun startup(): Long = 0L
    }

    fun newController(): CoreController = Libv2ray.newCoreController(NoopCallback)

    private const val PING_URL = "https://www.gstatic.com/generate_204"

    /** Blocking latency probe through [profile] in milliseconds, or -1 on failure. Call from an IO thread. */
    fun ping(context: Context, profile: Profile): Long {
        return try {
            ensureEnv(context)
            val config = XrayConfig.buildFullConfig(
                profile.raw,
                HostResolver.resolve(profile.host),
                XrayConfig.Options()
            ) ?: return -1L
            val r = Libv2ray.measureOutboundDelay(config, PING_URL)
            if (r > 0) r else -1L
        } catch (_: Throwable) {
            -1L
        }
    }
}
