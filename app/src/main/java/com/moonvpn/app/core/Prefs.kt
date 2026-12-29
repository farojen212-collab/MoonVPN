package com.moonvpn.app.core

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import java.security.SecureRandom

object Prefs {
    private const val NAME = "moon_prefs"

    val DEFAULT_CHANNELS = listOf(
        "v2ray_configs_pool",
        "v2ray_configs",
        "v2rayngvpn",
        "v2ray_free_conf",
        "DirectVPN"
    )

    private fun sp(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    private fun stringList(c: Context, key: String, def: List<String>): List<String> {
        val raw = sp(c).getString(key, null) ?: return def
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
        } catch (_: Exception) {
            def
        }
    }

    private fun putStringList(c: Context, key: String, list: List<String>) {
        sp(c).edit().putString(key, JSONArray(list).toString()).apply()
    }

    fun channels(c: Context): List<String> = stringList(c, "channels", DEFAULT_CHANNELS)
    fun setChannels(c: Context, list: List<String>) = putStringList(c, "channels", list)

    fun subscriptions(c: Context): List<String> = stringList(c, "subscriptions", emptyList())
    fun setSubscriptions(c: Context, list: List<String>) = putStringList(c, "subscriptions", list)

    fun autoUpdate(c: Context): Boolean = sp(c).getBoolean("auto_update", true)
    fun setAutoUpdate(c: Context, v: Boolean) = sp(c).edit().putBoolean("auto_update", v).apply()

    fun lastConfigUpdate(c: Context): Long = sp(c).getLong("last_update", 0L)
    fun setLastConfigUpdate(c: Context, v: Long) = sp(c).edit().putLong("last_update", v).apply()

    fun bypassIran(c: Context): Boolean = sp(c).getBoolean("bypass_iran", false)
    fun setBypassIran(c: Context, v: Boolean) = sp(c).edit().putBoolean("bypass_iran", v).apply()

    fun localDns(c: Context): Boolean = sp(c).getBoolean("local_dns", false)
    fun setLocalDns(c: Context, v: Boolean) = sp(c).edit().putBoolean("local_dns", v).apply()

    fun vpnDns(c: Context): String = sp(c).getString("vpn_dns", "1.1.1.1")?.ifBlank { "1.1.1.1" } ?: "1.1.1.1"
    fun setVpnDns(c: Context, v: String) = sp(c).edit().putString("vpn_dns", v.trim()).apply()

    fun ipv6(c: Context): Boolean = sp(c).getBoolean("ipv6", false)
    fun setIpv6(c: Context, v: Boolean) = sp(c).edit().putBoolean("ipv6", v).apply()

    fun selectedId(c: Context): String = sp(c).getString("selected_id", null).orEmpty()
    fun setSelectedId(c: Context, id: String?) = sp(c).edit().putString("selected_id", id.orEmpty()).apply()

    fun engine(c: Context): String = sp(c).getString("engine", Engines.XRAY).orEmpty().ifBlank { Engines.XRAY }
    fun setEngine(c: Context, engine: String) = sp(c).edit().putString("engine", engine).apply()

    fun warpAccount(c: Context): String = sp(c).getString("warp_account", null).orEmpty()
    fun setWarpAccount(c: Context, json: String?) = sp(c).edit().putString("warp_account", json.orEmpty()).apply()

    fun gephSecret(c: Context): String = sp(c).getString("geph_secret", null).orEmpty()
    fun setGephSecret(c: Context, secret: String) = sp(c).edit().putString("geph_secret", secret).apply()

    fun skippedUpdateVersion(c: Context): String = sp(c).getString("skipped_update", null).orEmpty()
    fun setSkippedUpdateVersion(c: Context, v: String?) = sp(c).edit().putString("skipped_update", v.orEmpty()).apply()

    fun xudpKey(c: Context): String {
        val s = sp(c)
        val existing = s.getString("xudp_key", null)
        if (!existing.isNullOrBlank()) return existing
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        val key = Codec.base64UrlEncodeNoPad(bytes)
        s.edit().putString("xudp_key", key).apply()
        return key
    }
}
