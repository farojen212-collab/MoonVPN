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
import com.moonvpn.app.core.Engines
import com.moonvpn.app.core.GephEngine
import com.moonvpn.app.core.HostResolver
import com.moonvpn.app.core.Prefs
import com.moonvpn.app.core.ShareLinkParser
import com.moonvpn.app.core.TorEngine
import com.moonvpn.app.core.WarpManager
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
import kotlinx.coroutines.withTimeout
import libv2ray.CoreController

class MoonVpnService : VpnService() {

    private data class Target(val config: String, val name: String, val host: String, val protocol: String)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val commandMutex = Mutex()
    private var statsJob: Job? = null
    private var psiphonWatchJob: Job? = null
    private var processWatchJob: Job? = null
    private var tunInterface: ParcelFileDescriptor? = null
    private var controller: CoreController? = null
    private var psiphon: PsiphonClient? = null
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
        val engine = Engines.normalize(intent?.getStringExtra(EXTRA_ENGINE) ?: Prefs.engine(this))
        val profileId = intent?.getStringExtra(EXTRA_PROFILE_ID)?.takeIf { it.isNotBlank() }
            ?: Prefs.selectedId(this)
        scope.launch {
            commandMutex.withLock { startVpn(profileId, engine) }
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
        val client = psiphon
        controller = null
        tunInterface = null
        psiphon = null
        running = false
        statsJob?.cancel()
        statsJob = null
        psiphonWatchJob?.cancel()
        psiphonWatchJob = null
        processWatchJob?.cancel()
        processWatchJob = null
        scope.cancel()
        if (c != null) runCatching { c.stopLoop() }
        if (pfd != null) runCatching { pfd.close() }
        client?.stop()
        TorEngine.stop()
        GephEngine.stop()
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

    private suspend fun startVpn(requestedProfileId: String, requestedEngine: String) {
        val engine = Engines.normalize(requestedEngine)
        val profileId = if (engine == Engines.XRAY) requestedProfileId else engine
        val current = VpnState.status.value
        if (running && current.phase == VpnState.Phase.CONNECTED && current.engine == engine && current.profileId == profileId) {
            updateNotification(getString(R.string.notif_connected), current.profileName)
            return
        }
        try {
            if (running) stopCore()
            VpnState.set(VpnState.Status(phase = VpnState.Phase.STARTING, profileId = profileId, engine = engine))
            updateNotification(getString(R.string.notif_connecting), "")

            var socksPort = 0
            var client: PsiphonClient? = null
            if (engine == Engines.PSIPHON) {
                val c = PsiphonClient(this)
                psiphon = c
                client = c
                socksPort = try {
                    withTimeout(PSIPHON_PORT_TIMEOUT_MS) { c.start().await() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    fail(getString(R.string.err_psiphon_failed, e.message ?: ""), profileId, engine)
                    return
                }
            } else if (engine == Engines.TOR) {
                socksPort = try {
                    withTimeout(TOR_START_TIMEOUT_MS) {
                        TorEngine.start(this@MoonVpnService) { pct ->
                            updateNotification(getString(R.string.notif_connecting), getString(R.string.tor_bootstrap, pct))
                        }
                    }
                } catch (e: CancellationException) {
                    TorEngine.stop()
                    throw e
                } catch (e: Exception) {
                    fail(e.message ?: e.javaClass.simpleName, profileId, engine)
                    return
                }
            } else if (engine == Engines.GEPH) {
                socksPort = try {
                    withTimeout(GEPH_START_TIMEOUT_MS) {
                        GephEngine.start(this@MoonVpnService) { text ->
                            updateNotification(getString(R.string.notif_connecting), text)
                        }
                    }
                } catch (e: CancellationException) {
                    GephEngine.stop()
                    throw e
                } catch (e: Exception) {
                    fail(e.message ?: e.javaClass.simpleName, profileId, engine)
                    return
                }
            }

            val opts = XrayConfig.Options(
                bypassIran = Prefs.bypassIran(applicationContext),
                localDns = Prefs.localDns(applicationContext),
                dnsServers = listOf(Prefs.vpnDns(applicationContext)),
                mtu = MTU
            )
            val target = try {
                withContext(Dispatchers.IO) { buildTarget(engine, profileId, opts, socksPort) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(e.message ?: e.javaClass.simpleName, profileId, engine)
                return
            }
            VpnState.update {
                it.copy(profileName = target.name, host = target.host, protocol = target.protocol, error = "")
            }

            if (prepare(this) != null) {
                fail(VpnState.ERROR_NEED_PERMISSION, profileId, engine)
                return
            }
            val pfd = establishTun()
            if (pfd == null) {
                fail(getString(R.string.err_vpn_establish), profileId, engine)
                return
            }

            try {
                withContext(Dispatchers.IO) {
                    CoreRuntime.ensureEnv(applicationContext)
                    val c = CoreRuntime.newController()
                    try {
                        c.startLoop(target.config, pfd.fd)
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
                fail(e.message ?: e.javaClass.simpleName, profileId, engine)
                return
            }

            if (client != null) {
                updateNotification(getString(R.string.notif_connecting), target.name)
                watchPsiphon(client, profileId, target)
            } else {
                markConnected(profileId, engine, target)
                if (engine == Engines.TOR || engine == Engines.GEPH) watchProcess(engine, profileId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fail(e.message ?: e.javaClass.simpleName, profileId, engine)
        }
    }

    private fun buildTarget(engine: String, profileId: String, opts: XrayConfig.Options, socksPort: Int): Target {
        return when (engine) {
            Engines.WARP -> {
                val account = try {
                    WarpManager.ensureAccount(applicationContext)
                } catch (e: Exception) {
                    throw IllegalStateException(getString(R.string.err_warp_failed, e.message ?: ""))
                }
                Target(
                    WarpManager.buildConfig(account, opts),
                    getString(R.string.engine_warp),
                    account.endpoint,
                    "wireguard"
                )
            }
            Engines.PSIPHON -> Target(
                XrayConfig.buildSocksConfig(socksPort, opts),
                getString(R.string.engine_psiphon),
                "127.0.0.1:$socksPort",
                "socks"
            )
            Engines.TOR -> Target(
                XrayConfig.buildSocksConfig(socksPort, opts),
                getString(R.string.engine_tor),
                "127.0.0.1:$socksPort",
                "socks"
            )
            Engines.GEPH -> Target(
                XrayConfig.buildSocksConfig(socksPort, opts),
                getString(R.string.engine_geph),
                "127.0.0.1:$socksPort",
                "socks"
            )
            else -> {
                val profile = ConfigStore.load(applicationContext).firstOrNull { it.id == profileId }
                    ?: throw IllegalStateException(getString(R.string.err_no_profile))
                val config = XrayConfig.buildFullConfig(profile.raw, HostResolver.resolve(profile.host), opts)
                    ?: throw IllegalStateException(getString(R.string.err_invalid_config))
                Target(config, profile.name, "${profile.host}:${profile.port}", profile.protocol)
            }
        }
    }

    private fun markConnected(profileId: String, engine: String, target: Target) {
        VpnState.set(
            VpnState.Status(
                phase = VpnState.Phase.CONNECTED,
                profileId = profileId,
                engine = engine,
                profileName = target.name,
                host = target.host,
                protocol = target.protocol,
                connectedAt = System.currentTimeMillis()
            )
        )
        updateNotification(getString(R.string.notif_connected), target.name)
        startStatsLoop()
    }

    private fun watchPsiphon(client: PsiphonClient, profileId: String, target: Target) {
        psiphonWatchJob?.cancel()
        psiphonWatchJob = scope.launch {
            val startedAt = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(500)
                when (client.state) {
                    PsiphonIpc.STATE_CONNECTED -> {
                        markConnected(profileId, Engines.PSIPHON, target)
                        return@launch
                    }
                    PsiphonIpc.STATE_ERROR, PsiphonIpc.STATE_STOPPED -> {
                        psiphonWatchJob = null
                        commandMutex.withLock {
                            fail(getString(R.string.err_psiphon_failed, client.message), profileId, Engines.PSIPHON)
                        }
                        return@launch
                    }
                }
                if (SystemClock.elapsedRealtime() - startedAt > PSIPHON_CONNECT_TIMEOUT_MS) {
                    psiphonWatchJob = null
                    commandMutex.withLock {
                        fail(getString(R.string.err_psiphon_timeout), profileId, Engines.PSIPHON)
                    }
                    return@launch
                }
            }
        }
    }

    private fun watchProcess(engine: String, profileId: String) {
        processWatchJob?.cancel()
        processWatchJob = scope.launch {
            while (isActive) {
                delay(2000)
                val alive = when (engine) {
                    Engines.TOR -> TorEngine.running()
                    Engines.GEPH -> GephEngine.running()
                    else -> true
                }
                if (!alive) {
                    // stopCore() cancels this job, so drop the reference first or fail() would be
                    // cancelled before it can publish the error.
                    processWatchJob = null
                    commandMutex.withLock {
                        fail(getString(R.string.err_engine_died, getString(Engines.labelRes(engine))), profileId, engine)
                    }
                    return@launch
                }
            }
        }
    }

    private suspend fun fail(message: String, profileId: String, engine: String) {
        stopCore()
        VpnState.set(VpnState.Status(phase = VpnState.Phase.STOPPED, profileId = profileId, engine = engine, error = message))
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
        psiphonWatchJob?.cancel()
        psiphonWatchJob = null
        processWatchJob?.cancel()
        processWatchJob = null
        val c = controller
        val pfd = tunInterface
        val client = psiphon
        controller = null
        tunInterface = null
        psiphon = null
        running = false
        client?.stop()
        withContext(Dispatchers.IO) {
            if (c != null) runCatching { c.stopLoop() }
            if (pfd != null) runCatching { pfd.close() }
            TorEngine.stop()
            GephEngine.stop()
        }
    }

    private fun establishTun(): ParcelFileDescriptor? {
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
        const val EXTRA_ENGINE = "engine"
        private const val MTU = 1500
        private const val VPN_IPV4 = "10.10.14.1"
        private const val VPN_IPV6 = "fc00::10:10:14:1"
        private const val PSIPHON_PORT_TIMEOUT_MS = 60_000L
        private const val PSIPHON_CONNECT_TIMEOUT_MS = 120_000L
        private const val TOR_START_TIMEOUT_MS = 180_000L
        private const val GEPH_START_TIMEOUT_MS = 25 * 60_000L

        fun start(ctx: Context, engine: String, profileId: String? = null) {
            val i = Intent(ctx, MoonVpnService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_ENGINE, Engines.normalize(engine))
                .putExtra(EXTRA_PROFILE_ID, profileId.orEmpty())
            ContextCompat.startForegroundService(ctx, i)
        }

        fun stop(ctx: Context) {
            val i = Intent(ctx, MoonVpnService::class.java).setAction(ACTION_STOP)
            try {
                ContextCompat.startForegroundService(ctx, i)
            } catch (_: Exception) {
            }
        }

        fun reconnectIfActive(ctx: Context, newProfileId: String? = null, engine: String? = null) {
            val st = VpnState.status.value
            if (st.phase != VpnState.Phase.CONNECTED && st.phase != VpnState.Phase.STARTING) return
            start(ctx, engine ?: st.engine.ifBlank { Engines.engine(ctx) }, newProfileId ?: st.profileId)
        }
    }
}
