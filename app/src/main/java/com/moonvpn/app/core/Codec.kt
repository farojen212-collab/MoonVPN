package com.moonvpn.app.core

import java.io.ByteArrayOutputStream
import java.security.MessageDigest

object Codec {

    fun base64Decode(input: String): ByteArray? {
        val s = input.trim().replace('-', '+').replace('_', '/')
        val out = ByteArrayOutputStream(s.length * 3 / 4 + 3)
        var buffer = 0
        var bits = 0
        for (c in s) {
            if (c.isWhitespace()) continue
            if (c == '=') break
            val v = when (c) {
                in 'A'..'Z' -> c - 'A'
                in 'a'..'z' -> c - 'a' + 26
                in '0'..'9' -> c - '0' + 52
                '+' -> 62
                '/' -> 63
                else -> return null
            }
            buffer = (buffer shl 6) or v
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out.write((buffer shr bits) and 0xFF)
            }
        }
        return out.toByteArray()
    }

    fun base64DecodeToString(input: String): String? {
        return base64Decode(input)?.toString(Charsets.UTF_8)
    }

    fun base64UrlEncodeNoPad(bytes: ByteArray): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        val sb = StringBuilder((bytes.size * 4 + 2) / 3)
        var i = 0
        while (i + 2 < bytes.size) {
            val n = ((bytes[i].toInt() and 0xFF) shl 16) or ((bytes[i + 1].toInt() and 0xFF) shl 8) or (bytes[i + 2].toInt() and 0xFF)
            sb.append(alphabet[(n shr 18) and 63]).append(alphabet[(n shr 12) and 63])
                .append(alphabet[(n shr 6) and 63]).append(alphabet[n and 63])
            i += 3
        }
        when (bytes.size - i) {
            1 -> {
                val n = (bytes[i].toInt() and 0xFF) shl 16
                sb.append(alphabet[(n shr 18) and 63]).append(alphabet[(n shr 12) and 63])
            }
            2 -> {
                val n = ((bytes[i].toInt() and 0xFF) shl 16) or ((bytes[i + 1].toInt() and 0xFF) shl 8)
                sb.append(alphabet[(n shr 18) and 63]).append(alphabet[(n shr 12) and 63]).append(alphabet[(n shr 6) and 63])
            }
        }
        return sb.toString()
    }

    fun base64Encode(bytes: ByteArray): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val sb = StringBuilder((bytes.size * 4 + 2) / 3)
        var i = 0
        while (i + 2 < bytes.size) {
            val n = ((bytes[i].toInt() and 0xFF) shl 16) or ((bytes[i + 1].toInt() and 0xFF) shl 8) or (bytes[i + 2].toInt() and 0xFF)
            sb.append(alphabet[(n shr 18) and 63]).append(alphabet[(n shr 12) and 63])
                .append(alphabet[(n shr 6) and 63]).append(alphabet[n and 63])
            i += 3
        }
        when (bytes.size - i) {
            1 -> {
                val n = (bytes[i].toInt() and 0xFF) shl 16
                sb.append(alphabet[(n shr 18) and 63]).append(alphabet[(n shr 12) and 63]).append("==")
            }
            2 -> {
                val n = ((bytes[i].toInt() and 0xFF) shl 16) or ((bytes[i + 1].toInt() and 0xFF) shl 8)
                sb.append(alphabet[(n shr 18) and 63]).append(alphabet[(n shr 12) and 63])
                    .append(alphabet[(n shr 6) and 63]).append('=')
            }
        }
        return sb.toString()
    }

    fun percentDecode(s: String): String {
        if ('%' !in s) return s
        val sb = StringBuilder(s.length)
        val pending = ByteArrayOutputStream()
        var i = 0
        fun flush() {
            if (pending.size() > 0) {
                sb.append(pending.toByteArray().toString(Charsets.UTF_8))
                pending.reset()
            }
        }
        while (i < s.length) {
            val c = s[i]
            if (c == '%' && i + 2 < s.length) {
                val v = s.substring(i + 1, i + 3).toIntOrNull(16)
                if (v != null) {
                    pending.write(v)
                    i += 3
                    continue
                }
            }
            flush()
            sb.append(c)
            i++
        }
        flush()
        return sb.toString()
    }

    private val ENTITY = Regex("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);")

    fun htmlUnescape(s: String): String {
        if ('&' !in s) return s
        return ENTITY.replace(s) { m ->
            val e = m.groupValues[1]
            when {
                e.startsWith("#x", ignoreCase = true) ->
                    e.substring(2).toIntOrNull(16)?.let { String(Character.toChars(it)) } ?: m.value
                e.startsWith("#") ->
                    e.substring(1).toIntOrNull()?.let { String(Character.toChars(it)) } ?: m.value
                e == "amp" -> "&"
                e == "lt" -> "<"
                e == "gt" -> ">"
                e == "quot" -> "\""
                e == "apos" -> "'"
                e == "nbsp" -> " "
                else -> m.value
            }
        }
    }

    fun sha1Hex(s: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(s.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
