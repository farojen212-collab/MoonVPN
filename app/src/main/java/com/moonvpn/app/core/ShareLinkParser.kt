package com.moonvpn.app.core

import org.json.JSONObject

object ShareLinkParser {

    data class ParsedUri(
        val userInfo: String,
        val host: String,
        val port: Int,
        val query: Map<String, String>,
        val fragment: String
    )

    data class SsParts(
        val host: String,
        val port: Int,
        val method: String,
        val password: String,
        val name: String
    )

    data class WgParts(
        val privateKey: String,
        val host: String,
        val port: Int,
        val publicKey: String,
        val addresses: List<String>,
        val reserved: List<Int>,
        val mtu: Int,
        val preSharedKey: String,
        val name: String
    )

    private val IPV4 = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
    private val SS_METHOD = Regex("^[a-z0-9\\-_]+$")
    private val WG_KEY = Regex("^[A-Za-z0-9+/=_-]{43,44}$")
    private val INVISIBLE = Regex("[\\u200b-\\u200f\\u202a-\\u202e\\u2060-\\u2069\\ufeff]")

    fun isIp(host: String): Boolean {
        val h = host.trim().removeSurrounding("[", "]")
        if (IPV4.matches(h)) return true
        return ':' in h && h.all { it.isDigit() || it in "abcdefABCDEF:." }
    }

    fun normalizeNetwork(type: String?): String? {
        return when (type?.trim()?.lowercase().orEmpty().ifBlank { "tcp" }) {
            "tcp", "raw" -> "tcp"
            "ws", "websocket" -> "ws"
            "grpc", "gun" -> "grpc"
            "xhttp", "splithttp" -> "xhttp"
            "httpupgrade" -> "httpupgrade"
            "h2", "http" -> "h2"
            "kcp", "mkcp" -> "kcp"
            else -> null
        }
    }

    fun normalizeSecurity(raw: String?): String {
        return when (raw?.trim()?.lowercase().orEmpty()) {
            "tls", "xtls" -> "tls"
            "reality" -> "reality"
            else -> "none"
        }
    }

    fun cleanName(raw: String?, fallback: String): String {
        val n = INVISIBLE.replace(raw.orEmpty(), "").trim()
        return n.ifBlank { fallback }.take(80)
    }

    fun parse(link: String, source: String = ""): Profile? {
        val l = link.trim()
        if ("://" !in l) return null
        return try {
            when (l.substringBefore("://").lowercase()) {
                "vless" -> parseVless(l, source)
                "vmess" -> parseVmess(l, source)
                "trojan" -> parseTrojan(l, source)
                "ss" -> parseSs(l, source)
                "wireguard" -> parseWireGuardProfile(l, source)
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseVless(link: String, source: String): Profile? {
        val u = parseUri(link) ?: return null
        val id = u.userInfo.trim()
        if (id.isEmpty()) return null
        normalizeNetwork(u.query["type"]) ?: return null
        val sec = normalizeSecurity(u.query["security"])
        if (sec == "reality" && u.query["pbk"].isNullOrBlank()) return null
        val name = cleanName(u.fragment, "VLESS ${u.host}")
        return Profile(Codec.sha1Hex(link), link, name, "vless", u.host, u.port, source, System.currentTimeMillis())
    }

    private fun parseVmess(link: String, source: String): Profile? {
        val o = decodeVmess(link) ?: return null
        val host = o.optString("add").trim().trim('[', ']')
        val port = o.optString("port").trim().toIntOrNull() ?: return null
        val id = o.optString("id").trim()
        if (host.isBlank() || id.isBlank() || port !in 1..65535) return null
        normalizeNetwork(o.optString("net")) ?: return null
        val name = cleanName(o.optString("ps"), "VMess $host")
        return Profile(Codec.sha1Hex(link), link, name, "vmess", host, port, source, System.currentTimeMillis())
    }

    private fun parseTrojan(link: String, source: String): Profile? {
        val u = parseUri(link) ?: return null
        if (u.userInfo.isBlank()) return null
        normalizeNetwork(u.query["type"]) ?: return null
        val secRaw = u.query["security"]?.trim()?.lowercase()
        val sec = if (secRaw.isNullOrEmpty()) "tls" else normalizeSecurity(secRaw)
        if (sec == "reality" && u.query["pbk"].isNullOrBlank()) return null
        val name = cleanName(u.fragment, "Trojan ${u.host}")
        return Profile(Codec.sha1Hex(link), link, name, "trojan", u.host, u.port, source, System.currentTimeMillis())
    }

    private fun parseSs(link: String, source: String): Profile? {
        val p = parseSsParts(link) ?: return null
        return Profile(Codec.sha1Hex(link), link, p.name, "ss", p.host, p.port, source, System.currentTimeMillis())
    }

    private fun parseWireGuardProfile(link: String, source: String): Profile? {
        val p = parseWireGuard(link) ?: return null
        return Profile(Codec.sha1Hex(link), link, p.name, "wireguard", p.host, p.port, source, System.currentTimeMillis())
    }

    /**
     * A `wireguard://` share link. AmneziaWG's obfuscation parameters are rejected: they need
     * their own client, Xray's wireguard outbound cannot speak them.
     */
    fun parseWireGuard(link: String): WgParts? {
        val u = parseUri(link) ?: return null
        val q = u.query
        if (q.keys.any { it.startsWith("wnoise") || it == "wpayloadsize" }) return null
        val privateKey = u.userInfo.trim()
        if (!WG_KEY.matches(privateKey)) return null
        val publicKey = (q["publickey"] ?: q["pubkey"]).orEmpty().trim()
        if (!WG_KEY.matches(publicKey)) return null
        val addresses = q["address"].orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (addresses.isEmpty()) return null
        val reserved = q["reserved"].orEmpty().split(",").mapNotNull { it.trim().toIntOrNull() }
        if (reserved.any { it !in 0..255 }) return null
        val mtu = q["mtu"]?.trim()?.toIntOrNull()?.takeIf { it in 576..1500 } ?: 1280
        return WgParts(
            privateKey = privateKey,
            host = u.host,
            port = u.port,
            publicKey = publicKey,
            addresses = addresses,
            reserved = reserved,
            mtu = mtu,
            preSharedKey = q["presharedkey"].orEmpty().trim(),
            name = cleanName(u.fragment, "WireGuard ${u.host}")
        )
    }

    fun decodeVmess(link: String): JSONObject? {
        val body = link.trim().removePrefix("vmess://").substringBefore("#").trim()
        if (body.isEmpty()) return null
        val text = Codec.base64DecodeToString(body) ?: return null
        return try {
            JSONObject(text).takeIf { it.has("add") && it.has("id") }
        } catch (_: Exception) {
            null
        }
    }

    fun parseUri(link: String): ParsedUri? {
        val noFragment = link.substringBefore("#")
        val fragment = Codec.percentDecode(link.substringAfter("#", ""))
        val main = noFragment.substringAfter("://", "")
        val qIndex = main.indexOf('?')
        val queryStr = if (qIndex >= 0) main.substring(qIndex + 1) else ""
        val beforeQuery = (if (qIndex >= 0) main.substring(0, qIndex) else main).trim().trimEnd('/')
        val at = beforeQuery.lastIndexOf('@')
        if (at < 0) return null
        val userInfo = Codec.percentDecode(beforeQuery.substring(0, at).trim())
        val hp = splitHostPort(beforeQuery.substring(at + 1)) ?: return null
        val query = HashMap<String, String>()
        if (queryStr.isNotEmpty()) {
            for (pair in queryStr.split('&')) {
                if (pair.isEmpty()) continue
                val k = Codec.percentDecode(pair.substringBefore('=')).trim().lowercase()
                val v = Codec.percentDecode(pair.substringAfter('=', ""))
                if (k.isNotEmpty()) query[k] = v
            }
        }
        return ParsedUri(userInfo, hp.first, hp.second, query, fragment)
    }

    fun parseSsParts(link: String): SsParts? {
        val body = link.trim().removePrefix("ss://")
        if (body.isEmpty()) return null
        val fragment = Codec.percentDecode(body.substringAfter("#", ""))
        val mainAll = body.substringBefore("#")
        val qIndex = mainAll.indexOf('?')
        val queryStr = if (qIndex >= 0) mainAll.substring(qIndex + 1) else ""
        val main = (if (qIndex >= 0) mainAll.substring(0, qIndex) else mainAll).trim().trimEnd('/')
        if (main.isEmpty()) return null
        if (queryStr.isNotEmpty()) {
            for (pair in queryStr.split('&')) {
                val k = pair.substringBefore('=').trim().lowercase()
                if (k == "plugin") return null
            }
        }
        val host: String
        val port: Int
        val method: String
        val password: String
        val at = main.lastIndexOf('@')
        if (at >= 0) {
            val userPart = main.substring(0, at)
            val hp = splitHostPort(main.substring(at + 1)) ?: return null
            host = hp.first
            port = hp.second
            var decodedUser = Codec.percentDecode(userPart)
            if (':' !in decodedUser) {
                decodedUser = Codec.base64DecodeToString(userPart) ?: return null
            }
            val colon = decodedUser.indexOf(':')
            if (colon <= 0) return null
            method = decodedUser.substring(0, colon).trim().lowercase()
            password = decodedUser.substring(colon + 1)
        } else {
            val decoded = Codec.base64DecodeToString(main) ?: return null
            val at2 = decoded.lastIndexOf('@')
            if (at2 < 0) return null
            val hp = splitHostPort(decoded.substring(at2 + 1)) ?: return null
            host = hp.first
            port = hp.second
            val cred = decoded.substring(0, at2)
            val colon = cred.indexOf(':')
            if (colon <= 0) return null
            method = cred.substring(0, colon).trim().lowercase()
            password = cred.substring(colon + 1)
        }
        if (host.isBlank() || port !in 1..65535 || password.isEmpty()) return null
        if (!SS_METHOD.matches(method)) return null
        return SsParts(host, port, method, password, cleanName(fragment, "SS $host"))
    }

    private fun splitHostPort(raw: String): Pair<String, Int>? {
        val t = raw.trim().trimEnd('/')
        if (t.startsWith("[")) {
            val end = t.indexOf(']')
            if (end < 0) return null
            val rest = t.substring(end + 1)
            if (!rest.startsWith(":")) return null
            val port = rest.substring(1).toIntOrNull() ?: return null
            val host = t.substring(1, end)
            return if (host.isBlank() || port !in 1..65535) null else host to port
        }
        val c = t.lastIndexOf(':')
        if (c < 0) return null
        val host = t.substring(0, c).trim()
        val port = t.substring(c + 1).toIntOrNull() ?: return null
        return if (host.isBlank() || port !in 1..65535) null else host to port
    }
}
