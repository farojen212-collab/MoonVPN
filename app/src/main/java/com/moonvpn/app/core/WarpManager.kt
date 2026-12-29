package com.moonvpn.app.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

/** Free Cloudflare WARP (WireGuard) account registration and persistence. */
object WarpManager {
    const val PUBLIC_KEY = "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo="
    private const val API_URL = "https://api.cloudflareclient.com/v0a884/reg"
    private const val API_UA = "1.1.1.1/2402101704.1 (Android 14; x86_64)"

    val ENDPOINTS = listOf(
        "162.159.192.1:2408", "162.159.192.2:2408", "162.159.192.3:2408", "162.159.192.4:2408",
        "162.159.192.5:2408", "162.159.192.6:2408", "162.159.192.7:2408", "162.159.192.8:2408",
        "162.159.195.1:2408", "162.159.195.2:2408",
        "188.114.96.1:2408", "188.114.97.1:2408", "188.114.98.1:2408", "188.114.99.1:2408"
    )

    data class Account(
        val privateKey: String,
        val publicKey: String,
        val ipv4: String,
        val ipv6: String,
        val reserved: List<Int>,
        val endpoint: String
    )

    /** Blocking network call. Call from an IO thread. */
    @Throws(Exception::class)
    fun register(random: SecureRandom = SecureRandom()): Account {
        val kp = X25519.generateKeyPair(random)
        val priv = Codec.base64Encode(kp.privateKey)
        val pub = Codec.base64Encode(kp.publicKey)
        val body = JSONObject()
            .put("key", pub)
            .put("install_id", "")
            .put("fcm_token", "")
            .put("tos", "2024-01-01T00:00:00.000Z")
            .put("model", "Android")
            .put("locale", "en_US")
            .toString()
        val response = Http.post(
            API_URL,
            body,
            "application/json",
            20000,
            mapOf("User-Agent" to API_UA, "Accept" to "application/json")
        )
        val endpoint = ENDPOINTS[random.nextInt(ENDPOINTS.size)]
        return parseRegistration(response, priv, pub, endpoint)
    }

    fun parseRegistration(response: String, privateKey: String, publicKey: String, endpoint: String): Account {
        val json = try {
            JSONObject(response)
        } catch (_: Exception) {
            throw IllegalStateException("invalid WARP registration")
        }
        val config = json.optJSONObject("config") ?: throw IllegalStateException("invalid WARP registration")
        val addresses = config.optJSONObject("interface")?.optJSONObject("addresses")
            ?: throw IllegalStateException("invalid WARP registration")
        val ipv4 = addresses.optString("v4", "").trim()
        val ipv6 = addresses.optString("v6", "").trim()
        val peers = config.optJSONArray("peers")
        if (ipv4.isEmpty() || peers == null || peers.length() == 0) {
            throw IllegalStateException("invalid WARP registration")
        }
        var reserved = listOf(0, 0, 0)
        val clientId = json.optString("client_id", "").ifBlank { config.optString("client_id", "") }
        if (clientId.isNotBlank()) {
            val decoded = Codec.base64Decode(clientId)
            if (decoded != null && decoded.size >= 3) {
                reserved = listOf(decoded[0].toInt() and 0xFF, decoded[1].toInt() and 0xFF, decoded[2].toInt() and 0xFF)
            }
        }
        return Account(privateKey, publicKey, ipv4, ipv6, reserved, endpoint)
    }

    fun saved(context: Context): Account? {
        val raw = Prefs.warpAccount(context)
        if (raw.isBlank()) return null
        return try {
            val o = JSONObject(raw)
            val endpoint = o.optString("endpoint", "").ifBlank { ENDPOINTS[0] }
            val reservedArray = o.optJSONArray("reserved") ?: JSONArray()
            val reserved = (0 until minOf(3, reservedArray.length())).map { reservedArray.optInt(it, 0) }
                .let { if (it.size == 3) it else listOf(0, 0, 0) }
            val acc = Account(
                o.getString("privateKey"),
                o.getString("publicKey"),
                o.getString("ipv4"),
                o.optString("ipv6", ""),
                reserved,
                endpoint
            )
            if (acc.privateKey.isBlank() || acc.ipv4.isBlank()) null else acc
        } catch (_: Exception) {
            null
        }
    }

    fun save(context: Context, account: Account) {
        val o = JSONObject()
            .put("privateKey", account.privateKey)
            .put("publicKey", account.publicKey)
            .put("ipv4", account.ipv4)
            .put("ipv6", account.ipv6)
            .put("reserved", JSONArray(account.reserved))
            .put("endpoint", account.endpoint)
        Prefs.setWarpAccount(context, o.toString())
    }

    fun ensureAccount(context: Context): Account {
        return saved(context) ?: register().also { save(context, it) }
    }

    fun refreshAccount(context: Context): Account {
        return register().also { save(context, it) }
    }

    fun buildConfig(account: Account, opts: XrayConfig.Options): String =
        XrayConfig.buildWarpConfig(account.privateKey, account.ipv4, account.ipv6, account.reserved, account.endpoint, opts)
}
