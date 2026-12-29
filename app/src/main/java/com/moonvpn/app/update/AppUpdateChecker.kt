package com.moonvpn.app.update

import android.content.Context
import android.os.Build
import com.moonvpn.app.BuildConfig
import com.moonvpn.app.core.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object AppUpdateChecker {
    const val REPO = "farojen212-collab/MoonVPN"

    data class ReleaseInfo(
        val version: String,
        val notes: String,
        val apkUrl: String,
        val htmlUrl: String,
        val size: Long = 0L
    )

    fun compareVersions(a: String, b: String): Int {
        val pa = a.trim().removePrefix("v").removePrefix("V").substringBefore('-').split('.')
        val pb = b.trim().removePrefix("v").removePrefix("V").substringBefore('-').split('.')
        val n = maxOf(pa.size, pb.size)
        for (i in 0 until n) {
            val x = pa.getOrNull(i)?.toIntOrNull() ?: 0
            val y = pb.getOrNull(i)?.toIntOrNull() ?: 0
            if (x != y) return if (x > y) 1 else -1
        }
        return 0
    }

    suspend fun check(context: Context): ReleaseInfo? = withContext(Dispatchers.IO) {
        val body = Http.get(
            "https://api.github.com/repos/$REPO/releases/latest",
            timeoutMs = 12000,
            headers = mapOf("Accept" to "application/vnd.github+json")
        )
        val o = JSONObject(body)
        val tag = o.optString("tag_name").trim().removePrefix("v").removePrefix("V").trim()
        if (tag.isEmpty()) return@withContext null
        if (compareVersions(tag, BuildConfig.VERSION_NAME) <= 0) return@withContext null
        val assets = o.optJSONArray("assets") ?: return@withContext null
        var arm64: JSONObject? = null
        var v7: JSONObject? = null
        var universal: JSONObject? = null
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val name = a.optString("name").lowercase()
            if (!name.endsWith(".apk")) continue
            when {
                "arm64" in name -> arm64 = a
                "armeabi" in name || "armv7" in name -> v7 = a
                "universal" in name || "all" in name -> universal = a
            }
        }
        val abis = try {
            Build.SUPPORTED_ABIS?.toList().orEmpty()
        } catch (_: Throwable) {
            emptyList()
        }
        val pick = when {
            abis.any { it.startsWith("arm64") } -> arm64 ?: universal ?: v7
            abis.any { it.startsWith("armeabi") || it.startsWith("armv7") } -> v7 ?: universal ?: arm64
            else -> universal ?: arm64 ?: v7
        } ?: return@withContext null
        ReleaseInfo(
            version = tag,
            notes = o.optString("body").take(3000),
            apkUrl = pick.optString("browser_download_url"),
            htmlUrl = o.optString("html_url"),
            size = pick.optLong("size")
        )
    }

    fun updatesDir(ctx: Context): File = File(ctx.filesDir, "updates").apply { mkdirs() }

    fun apkFile(ctx: Context, version: String): File = File(updatesDir(ctx), "MoonVPN-$version.apk")

    suspend fun download(
        ctx: Context,
        info: ReleaseInfo,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): File = withContext(Dispatchers.IO) {
        val dest = apkFile(ctx, info.version)
        if (dest.exists() && dest.length() > 1024 * 1024) return@withContext dest
        val tmp = File(dest.parentFile, dest.name + ".part")
        var current = URL(info.apkUrl)
        var redirects = 0
        while (true) {
            val conn = current.openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15000
                conn.readTimeout = 30000
                conn.instanceFollowRedirects = false
                conn.setRequestProperty("User-Agent", "MoonVPN")
                conn.setRequestProperty("Accept", "application/octet-stream")
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location") ?: error("HTTP $code")
                    if (++redirects > 6) error("too many redirects")
                    current = URL(current, loc)
                    continue
                }
                if (code !in 200..299) error("HTTP $code")
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.size
                var done = 0L
                conn.inputStream.use { input ->
                    FileOutputStream(tmp).use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            onProgress(done, total)
                        }
                    }
                }
                if (done < 1024) error("empty download")
                if (dest.exists()) dest.delete()
                if (!tmp.renameTo(dest)) {
                    tmp.copyTo(dest, overwrite = true)
                    tmp.delete()
                }
                return@withContext dest
            } finally {
                conn.disconnect()
            }
        }
        error("unreachable")
    }
}
