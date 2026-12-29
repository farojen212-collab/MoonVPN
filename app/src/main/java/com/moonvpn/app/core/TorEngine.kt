package com.moonvpn.app.core

import android.content.Context
import com.moonvpn.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * Tor, run as a child process from the `libtor.so` that ships in `jniLibs` (Orbot's own build of
 * tor 0.4.9, BSD-3-Clause). It opens a SOCKS5 port on loopback; Moon VPN's Xray core then carries
 * the tunnel traffic through it.
 *
 * There is no pluggable transport in the app, so this is direct Tor only: no obfs4, meek,
 * snowflake or webtunnel bridges.
 */
object TorEngine {
    private val BOOTSTRAP = Regex("Bootstrapped (\\d+)%")
    private const val TIMEOUT_MS = 150_000L
    private const val TAIL = 25

    @Volatile
    private var process: Process? = null

    fun available(context: Context): Boolean = NativeExec.nativeLib(context, "libtor.so") != null

    fun running(): Boolean = NativeExec.isAlive(process)

    fun torrc(dataDir: File, socksPort: Int): String = listOf(
        "SocksPort 127.0.0.1:$socksPort",
        "DataDirectory ${dataDir.absolutePath}",
        "ClientOnly 1",
        "SocksPolicy accept 127.0.0.0/8",
        "SocksPolicy reject *",
        "Log notice stdout",
        "SafeLogging 0",
        "AvoidDiskWrites 1",
        "DormantClientTimeout 2419200",
        "NumEntryGuards 1",
        "CircuitBuildTimeout 60",
        "KeepalivePeriod 30",
        "ClientUseIPv4 1",
        "ClientUseIPv6 1",
        "ClientPreferIPv6ORPort auto"
    ).joinToString("\n") + "\n"

    /** Starts tor and returns its SOCKS5 port once the circuits are built. */
    suspend fun start(context: Context, onProgress: ((Int) -> Unit)? = null): Int =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val bin = NativeExec.nativeLib(app, "libtor.so")
                ?: throw IllegalStateException(app.getString(R.string.err_tor_unavailable))
            stop()
            val dir = File(app.noBackupFilesDir, "tor").apply { mkdirs() }
            File(dir, "lock").delete()
            val port = NativeExec.freePort()
            val cfg = File(dir, "torrc").apply { writeText(torrc(dir, port)) }

            val progress = AtomicInteger(0)
            val tail = ArrayDeque<String>()
            val p = NativeExec.start(
                listOf(bin.absolutePath, "-f", cfg.absolutePath),
                dir,
                mapOf("HOME" to dir.absolutePath)
            ) { line ->
                BOOTSTRAP.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { progress.set(it) }
                synchronized(tail) {
                    tail.addLast(line)
                    while (tail.size > TAIL) tail.removeFirst()
                }
            }
            process = p

            val deadline = System.currentTimeMillis() + TIMEOUT_MS
            var ready = false
            while (System.currentTimeMillis() < deadline) {
                onProgress?.invoke(progress.get())
                if (progress.get() >= 100) {
                    ready = true
                    break
                }
                if (!NativeExec.isAlive(p)) {
                    val last = synchronized(tail) { tail.lastOrNull() }.orEmpty()
                    process = null
                    throw IllegalStateException(app.getString(R.string.err_tor_failed, last))
                }
                delay(250)
            }
            if (!ready) {
                stop()
                throw IllegalStateException(app.getString(R.string.err_tor_timeout))
            }
            port
        }

    fun stop() {
        val p = process
        process = null
        NativeExec.stop(p)
    }
}
