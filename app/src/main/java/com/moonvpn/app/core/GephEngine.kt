package com.moonvpn.app.core

import android.content.Context
import android.os.Build
import com.moonvpn.app.BuildConfig
import com.moonvpn.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Geph, run as a child process from the engine binary that ships in `assets/geph` (Geph's own
 * Android build, MPL-2.0). It opens a SOCKS5 port on loopback; Moon VPN's Xray core then carries
 * the tunnel traffic through it.
 *
 * The bundled engine is the 32-bit ARM build: the official 64-bit builds speak an older control
 * protocol, so the 32-bit one is used on every device and started through the system linker,
 * because Android refuses to exec a file from the app's data directory.
 *
 * The account is free: a proof-of-work puzzle solved on the phone, no e-mail and no password.
 */
object GephEngine {
    private const val ASSET = "geph/libgeph-arm.so"
    private const val CONTROL_TIMEOUT_MS = 30_000L
    private const val CONNECT_TIMEOUT_MS = 90_000L
    private const val REGISTER_TIMEOUT_MS = 20 * 60_000L
    private const val TAIL = 25

    @Volatile
    private var process: Process? = null

    @Volatile
    private var control: GephControl? = null

    fun available(context: Context): Boolean =
        Build.SUPPORTED_32_BIT_ABIS.any { it.startsWith("armeabi") } &&
            runCatching { context.applicationContext.assets.open(ASSET).close() }.isSuccess &&
            File("/system/bin/linker").exists()

    fun running(): Boolean = NativeExec.isAlive(process)

    /** Starts the engine and returns its SOCKS5 port once it has a session to an exit. */
    suspend fun start(context: Context, onProgress: ((String) -> Unit)? = null): Int =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val dir = File(app.noBackupFilesDir, "geph").apply { mkdirs() }
            val engine = install(app, dir)
            val linker = NativeExec.linker(engine)
            if (!File(linker).exists()) {
                throw IllegalStateException(app.getString(R.string.err_geph_unavailable))
            }
            stop()
            val secret = Prefs.gephSecret(app).ifBlank { register(app, dir, engine, linker, onProgress) }

            val port = NativeExec.freePort()
            val socket = File(dir, "ctl.sock").apply { delete() }
            val cache = File(dir, "cache").apply { mkdirs() }
                .resolve("db-" + GephConfig.cacheTag(secret))
            val cfg = File(dir, "config.json").apply {
                writeText(GephConfig.build(port, socket.absolutePath, cache.absolutePath, secret, false).toString())
            }
            val tail = ArrayDeque<String>()
            val p = NativeExec.start(
                listOf(linker, engine.absolutePath, "--config", cfg.absolutePath),
                dir,
                env(app, dir)
            ) { line ->
                synchronized(tail) {
                    tail.addLast(line)
                    while (tail.size > TAIL) tail.removeFirst()
                }
            }
            process = p
            val c = GephControl(socket.absolutePath)
            control = c

            onProgress?.invoke(app.getString(R.string.geph_connecting))
            val controlDeadline = System.currentTimeMillis() + CONTROL_TIMEOUT_MS
            while (!c.reachable()) {
                checkAlive(app, p, tail)
                if (System.currentTimeMillis() > controlDeadline) {
                    stop()
                    throw IllegalStateException(app.getString(R.string.err_geph_timeout))
                }
                delay(300)
            }

            val connectDeadline = System.currentTimeMillis() + CONNECT_TIMEOUT_MS
            while (true) {
                checkAlive(app, p, tail)
                if (runCatching { c.connected(3_000) }.getOrDefault(false)) break
                if (System.currentTimeMillis() > connectDeadline) {
                    stop()
                    throw IllegalStateException(app.getString(R.string.err_geph_timeout))
                }
                delay(500)
            }
            port
        }

    fun stop() {
        val c = control
        val p = process
        control = null
        process = null
        runCatching { c?.stop() }
        NativeExec.stop(p)
    }

    /**
     * Makes a free account: the network's proof-of-work puzzle, solved on the phone. Runs a
     * dry-run engine (control socket only, no tunnel) to reach the broker.
     */
    private suspend fun register(
        app: Context,
        dir: File,
        engine: File,
        linker: String,
        onProgress: ((String) -> Unit)?
    ): String {
        val socket = File(dir, "query.sock").apply { delete() }
        val cache = File(dir, "cache").apply { mkdirs() }.resolve("query-db")
        val cfg = File(dir, "config-query.json").apply {
            writeText(GephConfig.build(null, socket.absolutePath, cache.absolutePath, "", true).toString())
        }
        val tail = ArrayDeque<String>()
        val p = NativeExec.start(
            listOf(linker, engine.absolutePath, "--config", cfg.absolutePath),
            dir,
            env(app, dir)
        ) { line ->
            synchronized(tail) {
                tail.addLast(line)
                while (tail.size > TAIL) tail.removeFirst()
            }
        }
        try {
            val c = GephControl(socket.absolutePath)
            val deadline = System.currentTimeMillis() + CONTROL_TIMEOUT_MS
            while (!c.reachable()) {
                checkAlive(app, p, tail)
                if (System.currentTimeMillis() > deadline) {
                    throw IllegalStateException(app.getString(R.string.err_geph_timeout))
                }
                delay(300)
            }
            val index = c.startRegistration()
            val end = System.currentTimeMillis() + REGISTER_TIMEOUT_MS
            while (System.currentTimeMillis() < end) {
                val (progress, secret) = c.pollRegistration(index)
                onProgress?.invoke(app.getString(R.string.geph_registering, (progress.coerceIn(0.0, 1.0) * 100).toInt()))
                if (secret != null) {
                    val code = secret.filter { it.isDigit() }
                    if (code.length !in 16..40) throw IllegalStateException(app.getString(R.string.err_geph_failed, secret))
                    Prefs.setGephSecret(app, code)
                    return code
                }
                delay(1200)
            }
            throw IllegalStateException(app.getString(R.string.err_geph_register_timeout))
        } finally {
            NativeExec.stop(p)
        }
    }

    private fun checkAlive(app: Context, p: Process, tail: ArrayDeque<String>) {
        if (NativeExec.isAlive(p)) return
        val last = synchronized(tail) { tail.lastOrNull() }.orEmpty()
        process = null
        throw IllegalStateException(app.getString(R.string.err_geph_failed, last))
    }

    private fun install(app: Context, dir: File): File {
        val out = File(dir, "libgeph.so")
        val marker = File(dir, "engine.version")
        val stamp = BuildConfig.VERSION_CODE.toString()
        if (!out.isFile || runCatching { marker.readText() }.getOrNull() != stamp) {
            app.assets.open(ASSET).use { input -> out.outputStream().use { input.copyTo(it) } }
            out.setExecutable(true)
            marker.writeText(stamp)
        }
        return out
    }

    private fun env(app: Context, dir: File): Map<String, String> = mapOf(
        "RUST_LOG" to "geph=info,geph5_client=info",
        "NO_COLOR" to "1",
        "CLICOLOR" to "0",
        "TERM" to "dumb",
        "HOME" to dir.absolutePath,
        "TMPDIR" to app.cacheDir.absolutePath
    )
}
