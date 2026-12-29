package com.moonvpn.app.service

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.moonvpn.app.R
import com.moonvpn.app.core.ConfigStore
import com.moonvpn.app.core.CoreRuntime
import com.moonvpn.app.core.HostResolver
import com.moonvpn.app.core.Prefs
import com.moonvpn.app.core.Profile
import com.moonvpn.app.core.ShareLinkParser
import com.moonvpn.app.core.XrayConfig
import com.moonvpn.app.util.Notifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import libv2ray.CoreController

class MoonVpnService : VpnService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val commandMutex = Mutex()
    private var statsJob: Job? = null
    private var tunInterface: ParcelFileDescriptor? = null
    private var controller: CoreController? = null
    private var running = false
    private var lastNotifText = ""

    override fun onCreate() {
        super.onCreate()
        Notifier.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            promoteToForeground(getString(R.string.notif_stopping), "")
            scope.launch {
                commandMutex.withLock { stopVpn() }
            }
            return START_NOT_STICKY
        }
        promoteToForeground(getString(R.string.notif_connecting), "")
        val profileId = intent?.getStringExtra(EXTRA_PROFILE_ID)?.takeIf { it.isNotBlank() }
            ?: Prefs.selectedId(this)
        scope.launch {
            commandMutex.withLock { startVpn(profileId) }
        }
        return START_STICKY
    }

    override fun onRevoke() {
        scope.launch {
            commandMutex.withLock { stopVpn() }
        }
        super.onRevoke()
    }

    override fun onDestroy() {
        val c = controller
        val pfd = tunInterface
        controller = null
        tunInterface = null
        running = false
        statsJob?.cancel()
        statsJob = null
        scope.cancel()
        if (c != null) runCatching { c.stopLoop() }
        if (pfd != null) runCatching { pfd.close() }
        if (VpnState.status.value.phase != VpnState.Phase.STOPPED) {
            VpnState.set(VpnState.Status())
        }
        super.onDestroy()
    }

    private fun promoteToForeground(title: String, text: String) {
        lastNotifText = title
        val n = Notifier.buildStatus(this, getString(R.string.app_name), if (text.isBlank()) title else "$title • $text", showStop = true)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(this, Notifier.NOTIF_STATUS, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                ServiceCompat.startForeground(this, Notifier.NOTIF_STATUS, n, 0)
            }
        } catch (_: Exception) {
        }
    }

    private fun updateNotification(title: String, text: String) {
        val merged = if (text.isBlank()) title else "$title • $text"
        if (merged == lastNotifText) return
        lastNotifText = merged
        val n: Notification = Notifier.buildStatus(this, getString(R.string.app_name), merged, showStop = true)
        try {
            val nm = getSystemService(NOTIFICATION_SERVICE) as? android.app.NotificationManager
            nm?.notify(Notifier.NOTIF_STATUS, n)
        } catch (_: Exception) {
        }
    }

    private suspend fun startVpn(profileId: String) {
        val current = VpnState.status.value
        if (running && current.phase == VpnState.Phase.CONNECTED && current.profileId == profileId) {
            updateNotification(getString(R.string.notif_connected), current.profileName)
            return
        }
        try {
            if (running) stopCore()
            VpnState.set(VpnState.Status(phase = VpnState.Phase.STARTING, profileId = profileId))
            updateNotification(getString(R.string.notif_connecting), "")

            val profile = withContext(Dispatchers.IO) {
                ConfigStore.load(applicationContext).firstOrNull { it.id == profileId }
            }
            if (profile == null) {
                fail(getString(R.string.err_no_profile), profileId)
                return
            }
            VpnState.update {
                it.copy(profileName = profile.name, host = "${profile.host}:${profile.port}", protocol = profile.protocol, error = "")
            }

            val configJson = withContext(Dispatchers.IO) {
                val opts = XrayConfig.Options(
                    bypassIran = Prefs.bypassIran(applicationContext),
                    localDns = Prefs.localDns(applicationContext),
                    dnsServers = listOf(Prefs.vpnDns(applicationContext)),
                    mtu = MTU
                )
                XrayConfig.buildFullConfig(profile.raw, HostResolver.resolve(profile.host), opts)
            }
            if (configJson == null) {
                fail(getString(R.string.err_invalid_config), profile.id)
                return
            }

            if (prepare(this) != null) {
                fail(VpnState.ERROR_NEED_PERMISSION, profile.id)
                return
            }
            val pfd = establishTun(profile)
            if (pfd == null) {
                fail(getString(R.string.err_vpn_establish), profile.id)
                return
            }

            try {
                withContext(Dispatchers.IO) {
                    CoreRuntime.ensureEnv(applicationContext)
                    val c = CoreRuntime.newController()
                    try {
                        c.startLoop(configJson, pfd.fd)
                    } catch (e: Throwable) {
                        runCatching { c.stopLoop() }
                        throw e
                    }
                    controller = c
                    tunInterface = pfd
                    running = true
                }
            } catch (e: Throwable) {
                runCatching { pfd.close() }
                fail(e.message ?: e.javaClass.simpleName, profile.id)
                return
            }

            VpnState.set(
                VpnState.Status(
                    phase = VpnState.Phase.CONNECTED,
                    profileId = profile.id,
                    profileName = profile.name,
                    host = "${profile.host}:${profile.port}",
                    protocol = profile.protocol,
                    connectedAt = System.currentTimeMillis()
                )
            )
            updateNotification(getString(R.string.notif_connected), profile.name)
            startStatsLoop()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fail(e.message ?: e.javaClass.simpleName, profileId)
        }
    }

    private suspend fun fail(message: String, profileId: String) {
        stopCore()
        VpnState.set(VpnState.Status(phase = VpnState.Phase.STOPPED, profileId = profileId, error = message))
        shutdownService()
    }

    private suspend fun stopVpn() {
        val cur = VpnState.status.value
        if (cur.phase != VpnState.Phase.STOPPED) {
            VpnState.update { it.copy(phase = VpnState.Phase.STOPPING) }
        }
        stopCore()
        VpnState.set(VpnState.Status())
        shutdownService()
    }

    private fun shutdownService() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private suspend fun stopCore() {
        statsJob?.cancel()
        statsJob = null
        val c = controller
        val pfd = tunInterface
        controller = null
        tunInterface = null
        running = false
        withContext(Dispatchers.IO) {
            if (c != null) runCatching { c.stopLoop() }
            if (pfd != null) runCatching { pfd.close() }
        }
    }

    private fun establishTun(profile: Profile): ParcelFileDescriptor? {
        return try {
            val builder = Builder()
            builder.setMtu(MTU)
            builder.addAddress(VPN_IPV4, 30)
            builder.addRoute("0.0.0.0", 0)
            val dns = Prefs.vpnDns(applicationContext).let { if (ShareLinkParser.isIp(it)) it else "1.1.1.1" }
            builder.addDnsServer(dns)
            if (Prefs.ipv6(applicationContext)) {
                builder.addAddress(VPN_IPV6, 126)
                builder.addRoute("::", 0)
            }
            try {
                builder.addDisallowedApplication(packageName)
            } catch (_: PackageManager.NameNotFoundException) {
            }
            builder.setSession(getString(R.string.app_name))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false)
            }
            builder.establish()
        } catch (_: Exception) {
            null
        }
    }

    private fun startStatsLoop() {
        statsJob?.cancel()
        statsJob = scope.launch {
            var lastTime = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(1000)
                val c = controller ?: break
                val raw = try {
                    withContext(Dispatchers.IO) { c.queryAllOutboundTrafficStats() }
                } catch (_: Throwable) {
                    ""
                }
                var up = 0L
                var down = 0L
                for (part in raw.split(';')) {
                    val f = part.split(',')
                    if (f.size != 3 || f[0] != "proxy") continue
                    val value = f[2].toLongOrNull() ?: continue
                    when (f[1]) {
                        "uplink" -> up += value
                        "downlink" -> down += value
                    }
                }
                val now = SystemClock.elapsedRealtime()
                val dt = ((now - lastTime).coerceAtLeast(200)) / 1000.0
                lastTime = now
                val speedUp = (up / dt).toLong()
                val speedDown = (down / dt).toLong()
                VpnState.update {
                    it.copy(
                        speedUp = speedUp,
                        speedDown = speedDown,
                        totalUp = it.totalUp + up,
                        totalDown = it.totalDown + down
                    )
                }
            }
        }
    }

    companion object {
        const val ACTION_START = "com.moonvpn.app.action.START"
        const val ACTION_STOP = "com.moonvpn.app.action.STOP"
        const val EXTRA_PROFILE_ID = "profile_id"
        private const val MTU = 1500
        private const val VPN_IPV4 = "10.10.14.1"
        private const val VPN_IPV6 = "fc00::10:10:14:1"

        fun start(ctx: Context, profileId: String) {
            val i = Intent(ctx, MoonVpnService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_PROFILE_ID, profileId)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun stop(ctx: Context) {
            val i = Intent(ctx, MoonVpnService::class.java).setAction(ACTION_STOP)
            try {
                ContextCompat.startForegroundService(ctx, i)
            } catch (_: Exception) {
            }
        }

        fun reconnectIfActive(ctx: Context, newProfileId: String? = null) {
            val st = VpnState.status.value
            if (st.phase != VpnState.Phase.CONNECTED) return
            val id = newProfileId ?: st.profileId
            start(ctx, id)
        }
    }
}
