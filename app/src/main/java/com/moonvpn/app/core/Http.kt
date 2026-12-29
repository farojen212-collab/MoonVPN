package com.moonvpn.app.core

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

object Http {
    private const val UA =
        "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

    @Throws(IOException::class)
    fun post(
        url: String,
        body: String,
        contentType: String = "application/json",
        timeoutMs: Int = 15000,
        headers: Map<String, String> = emptyMap()
    ): String = request("POST", url, body, contentType, timeoutMs, headers)

    @Throws(IOException::class)
    fun get(url: String, timeoutMs: Int = 15000, headers: Map<String, String> = emptyMap()): String =
        request("GET", url, null, null, timeoutMs, headers)

    @Throws(IOException::class)
    private fun request(
        method: String,
        url: String,
        body: String?,
        contentType: String?,
        timeoutMs: Int,
        headers: Map<String, String>
    ): String {
        var current = URL(url)
        var redirects = 0
        while (true) {
            val conn = current.openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = timeoutMs
                conn.readTimeout = timeoutMs
                conn.instanceFollowRedirects = false
                conn.requestMethod = method
                conn.setRequestProperty("User-Agent", UA)
                conn.setRequestProperty("Accept", "*/*")
                conn.setRequestProperty("Accept-Encoding", "gzip")
                for ((k, v) in headers) conn.setRequestProperty(k, v)
                if (body != null) {
                    conn.doOutput = true
                    if (contentType != null) conn.setRequestProperty("Content-Type", contentType)
                    conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location") ?: throw IOException("HTTP $code")
                    if (++redirects > 5) throw IOException("too many redirects")
                    current = URL(current, loc)
                    continue
                }
                if (code !in 200..299) throw IOException("HTTP $code")
                val encoding = conn.contentEncoding
                val stream: InputStream = conn.inputStream
                val bytes = if (encoding != null && encoding.contains("gzip", ignoreCase = true)) {
                    GZIPInputStream(stream).use { it.readAllCompat() }
                } else {
                    stream.use { it.readAllCompat() }
                }
                return bytes.toString(Charsets.UTF_8)
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun InputStream.readAllCompat(): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
