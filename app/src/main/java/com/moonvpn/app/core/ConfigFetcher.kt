package com.moonvpn.app.core

import java.net.URI

object ConfigFetcher {
    private val LINK_REGEX = Regex("(?:vless|vmess|trojan|ss|wireguard)://[^\\s<>\"'\\\\]+")
    private val TRAILING = charArrayOf('.', ',', ';', '،', '؛', ')', ']', '>', '»', '"', '\'')
    private val CHANNEL_NAME = Regex("^[A-Za-z0-9_]{3,64}$")
    private val INVISIBLE = Regex("[\\u200b-\\u200f\\u2060\\ufeff]")

    const val MAX_FREE_WIREGUARD = 100

    /** Public lists of free WireGuard servers; only plain WireGuard links are usable. */
    val FREE_WIREGUARD_SOURCES = listOf(
        "https://raw.githubusercontent.com/morpheusadam/v2ray-config/main/subs/bundles/wireguard.txt",
        "https://raw.githubusercontent.com/Argh73/VpnConfigCollector/main/Splitted-By-Protocol/WireGuard.txt",
        "https://raw.githubusercontent.com/Argh94/Proxy-List/main/WireGuard.txt",
        "https://raw.githubusercontent.com/Argh94/V2RayAutoConfig/main/configs/WireGuard.txt",
        "https://raw.githubusercontent.com/10ium/VpnClashFaCollector/main/sub/all/wireguard.txt"
    )

    fun extractLinks(html: String): List<String> {
        val text = INVISIBLE.replace(Codec.htmlUnescape(html), "")
        val out = LinkedHashSet<String>()
        for (m in LINK_REGEX.findAll(text)) {
            val link = m.value.trim().trimEnd(*TRAILING)
            if (link.isNotEmpty()) out.add(link)
        }
        return out.toList()
    }

    fun decodeSubscription(body: String): List<String> {
        val text = body.trim()
        if (text.isEmpty()) return emptyList()
        val direct = text.lines().map { it.trim() }.filter {
            it.startsWith("vless://") || it.startsWith("vmess://") || it.startsWith("trojan://") ||
                it.startsWith("ss://") || it.startsWith("wireguard://")
        }
        if (direct.isNotEmpty()) return direct.distinct()
        val decoded = Codec.base64DecodeToString(text) ?: return emptyList()
        return decoded.lines().map { it.trim() }.filter { "://" in it }.distinct()
    }

    fun normalizeChannel(input: String): String? {
        var s = input.trim()
        if (s.isEmpty()) return null
        for (prefix in listOf("https://", "http://", "telegram.me/", "t.me/", "s/")) {
            if (s.startsWith(prefix, ignoreCase = true)) {
                s = s.substring(prefix.length)
            }
        }
        while (s.startsWith("s/")) s = s.substring(2)
        s = s.trim('/').removePrefix("@")
        if (s.startsWith("+") || s.startsWith("joinchat", ignoreCase = true)) return null
        if (!CHANNEL_NAME.matches(s)) return null
        return s
    }

    fun fetchChannel(channelInput: String): List<Profile> {
        val channel = normalizeChannel(channelInput) ?: throw IllegalArgumentException("invalid channel")
        val html = Http.get("https://t.me/s/$channel", timeoutMs = 15000)
        val source = "@$channel"
        return extractLinks(html).mapNotNull { ShareLinkParser.parse(it, source) }
    }

    fun fetchSubscription(url: String): List<Profile> {
        val u = url.trim()
        val body = Http.get(u, timeoutMs = 20000)
        val source = "sub:" + hostOf(u)
        return decodeSubscription(body).mapNotNull { ShareLinkParser.parse(it, source) }
    }

    fun fetchWireGuardList(url: String): List<Profile> =
        fetchSubscription(url).filter { it.protocol == "wireguard" }

    fun hostOf(url: String): String {
        return try {
            URI(url).host?.removePrefix("www.") ?: url.take(40)
        } catch (_: Exception) {
            url.take(40)
        }
    }
}
