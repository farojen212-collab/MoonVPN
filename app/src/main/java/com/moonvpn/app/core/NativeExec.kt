package com.moonvpn.app.core

import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.ServerSocket
import java.util.concurrent.TimeUnit

/**
 * Runs a native engine binary as a child process.
 *
 * Android 10+ refuses to exec a file that lives in the app's data directory, so an engine either
 * ships in `jniLibs` (extracted to nativeLibraryDir) or is started through the system linker,
 * which loads the file itself.
 */
object NativeExec {
    private val ANSI = Regex("\u001B\\[[0-9;]*[A-Za-z]")

    fun nativeLib(context: android.content.Context, name: String): File? {
        val dir = context.applicationInfo.nativeLibraryDir ?: return null
        val f = File(dir, name)
        return if (f.isFile && f.length() > 0L) f else null
    }

    fun linker(file: File): String {
        val is64 = runCatching {
            file.inputStream().use { s ->
                val head = ByteArray(5)
                s.read(head) == 5 && head[0] == 0x7f.toByte() && head[1] == 'E'.code.toByte() &&
                    head[2] == 'L'.code.toByte() && head[3] == 'F'.code.toByte() && head[4] == 2.toByte()
            }
        }.getOrDefault(false)
        return if (is64) "/system/bin/linker64" else "/system/bin/linker"
    }

    fun start(cmd: List<String>, workDir: File, env: Map<String, String>, onLine: (String) -> Unit): Process {
        val pb = ProcessBuilder(cmd).directory(workDir).redirectErrorStream(true)
        pb.environment().putAll(env)
        val process = pb.start()
        Thread({
            try {
                BufferedReader(InputStreamReader(process.inputStream, Charsets.UTF_8)).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        val clean = ANSI.replace(line, "").trim()
                        if (clean.isNotEmpty()) onLine(clean)
                    }
                }
            } catch (_: Exception) {
            }
        }, "native-exec-log").apply { isDaemon = true }.start()
        return process
    }

    fun freePort(): Int = ServerSocket(0).use { it.localPort }

    fun isAlive(process: Process?): Boolean =
        process != null && runCatching { process.exitValue(); false }.getOrDefault(true)

    fun stop(process: Process?) {
        if (process == null) return
        runCatching { process.destroy() }
        if (!runCatching { process.waitFor(1500, TimeUnit.MILLISECONDS) }.getOrDefault(false)) {
            runCatching { process.destroyForcibly() }
        }
    }
}
