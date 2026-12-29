package com.moonvpn.app.core

import android.content.Context

object Engines {
    const val XRAY = "xray"
    const val WARP = "warp"
    const val PSIPHON = "psiphon"

    val BUILT_IN = listOf(PSIPHON, WARP, XRAY)

    fun normalize(value: String?): String = when (value) {
        WARP, PSIPHON, XRAY -> value
        else -> XRAY
    }

    fun labelRes(engine: String): Int = when (engine) {
        WARP -> com.moonvpn.app.R.string.engine_warp
        PSIPHON -> com.moonvpn.app.R.string.engine_psiphon
        else -> com.moonvpn.app.R.string.engine_xray
    }

    fun descriptionRes(engine: String): Int = when (engine) {
        WARP -> com.moonvpn.app.R.string.engine_warp_desc
        PSIPHON -> com.moonvpn.app.R.string.engine_psiphon_desc
        else -> com.moonvpn.app.R.string.engine_xray_desc
    }

    fun engine(context: Context): String = normalize(Prefs.engine(context))
}
