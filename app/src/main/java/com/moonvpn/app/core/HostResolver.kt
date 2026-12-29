package com.moonvpn.app.core

import java.net.InetAddress

object HostResolver {
    fun resolve(host: String): Map<String, List<String>> {
        val h = host.trim()
        if (h.isEmpty() || ShareLinkParser.isIp(h)) return emptyMap()
        return try {
            val ips = InetAddress.getAllByName(h)
                .mapNotNull { it.hostAddress?.substringBefore('%') }
                .filter { it.isNotBlank() }
                .sortedBy { if (it.contains(':')) 1 else 0 }
                .distinct()
                .take(4)
            if (ips.isEmpty()) emptyMap() else mapOf(h to ips)
        } catch (_: Exception) {
            emptyMap()
        }
    }
}
