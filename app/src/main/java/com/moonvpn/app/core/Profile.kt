package com.moonvpn.app.core

import org.json.JSONObject

data class Profile(
    val id: String,
    val raw: String,
    val name: String,
    val protocol: String,
    val host: String,
    val port: Int,
    val source: String,
    val addedAt: Long = 0L
) {
    val displayName: String
        get() = name.trim().ifBlank { "${protocol.uppercase()} $host:$port" }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("raw", raw)
        put("name", name)
        put("protocol", protocol)
        put("host", host)
        put("port", port)
        put("source", source)
        put("addedAt", addedAt)
    }

    companion object {
        const val SOURCE_MANUAL = "manual"

        fun fromJson(o: JSONObject): Profile? {
            val raw = o.optString("raw")
            if (raw.isBlank()) return null
            val host = o.optString("host")
            val port = o.optInt("port")
            if (host.isBlank() || port <= 0) return null
            return Profile(
                id = o.optString("id").ifBlank { Codec.sha1Hex(raw) },
                raw = raw,
                name = o.optString("name"),
                protocol = o.optString("protocol"),
                host = host,
                port = port,
                source = o.optString("source").ifBlank { SOURCE_MANUAL },
                addedAt = o.optLong("addedAt")
            )
        }
    }
}
