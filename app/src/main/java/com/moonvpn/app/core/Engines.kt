package com.moonvpn.app.core

import android.content.Context

object Engines {
    const val XRAY = "xray"
    const val WARP = "warp"
    const val PSIPHON = "psiphon"
    const val TOR = "tor"
    const val GEPH = "geph"

    val BUILT_IN = listOf(PSIPHON, WARP, TOR, GEPH, XRAY)

    fun normalize(value: String?): String = when (value) {
        WARP, PSIPHON, XRAY, TOR, GEPH -> value
        else -> XRAY
    }

    fun labelRes(engine: String): Int = when (engine) {
        WARP -> com.moonvpn.app.R.string.engine_warp
        PSIPHON -> com.moonvpn.app.R.string.engine_psiphon
        TOR -> com.moonvpn.app.R.string.engine_tor
        GEPH -> com.moonvpn.app.R.string.engine_geph
        else -> com.moonvpn.app.R.string.engine_xray
    }

    fun descriptionRes(engine: String): Int = when (engine) {
        WARP -> com.moonvpn.app.R.string.engine_warp_desc
        PSIPHON -> com.moonvpn.app.R.string.engine_psiphon_desc
        TOR -> com.moonvpn.app.R.string.engine_tor_desc
        GEPH -> com.moonvpn.app.R.string.engine_geph_desc
        else -> com.moonvpn.app.R.string.engine_xray_desc
    }

    fun available(context: Context, engine: String): Boolean = when (engine) {
        TOR -> TorEngine.available(context)
        GEPH -> GephEngine.available(context)
        else -> true
    }

    fun engine(context: Context): String = normalize(Prefs.engine(context))
}
