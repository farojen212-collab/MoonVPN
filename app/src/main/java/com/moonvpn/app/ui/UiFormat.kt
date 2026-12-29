package com.moonvpn.app.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object UiFormat {
    fun speed(bytesPerSec: Long): String {
        val b = bytesPerSec.coerceAtLeast(0)
        if (b < 1024) return "$b B/s"
        val kb = b / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB/s", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.2f MB/s", mb)
        return String.format(Locale.US, "%.2f GB/s", mb / 1024.0)
    }

    fun bytes(b: Long): String {
        val v = b.coerceAtLeast(0)
        if (v < 1024) return "$v B"
        val kb = v / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }

    fun duration(ms: Long): String {
        val s = ms.coerceAtLeast(0) / 1000
        return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
    }

    fun dateTime(ts: Long): String {
        if (ts <= 0) return ""
        return try {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ts))
        } catch (_: Exception) {
            ""
        }
    }
}
