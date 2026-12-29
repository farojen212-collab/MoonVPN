package com.moonvpn.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.moonvpn.app.R
import com.moonvpn.app.core.Engines

object ExternalApps {
    enum class Kind { EMBEDDED, INSTALLABLE, PROPRIETARY }

    data class App(
        val id: String,
        val nameRes: Int,
        val descRes: Int,
        val iconRes: Int,
        val colorRes: Int,
        val kind: Kind,
        val badgeRes: Int,
        val packages: List<String> = emptyList(),
        val website: String? = null,
        val engine: String? = null
    )

    val BUILT_IN = listOf(
        App(
            "psiphon", R.string.tile_psiphon, R.string.apps_embedded_psiphon_desc, R.drawable.ic_shield,
            R.color.tile_purple, Kind.EMBEDDED, R.string.apps_free_badge, engine = Engines.PSIPHON
        ),
        App(
            "warp", R.string.tile_warp, R.string.apps_embedded_warp_desc, R.drawable.ic_bolt,
            R.color.tile_orange, Kind.EMBEDDED, R.string.apps_free_badge, engine = Engines.WARP
        ),
        App(
            "tor", R.string.tile_tor, R.string.apps_embedded_tor_desc, R.drawable.ic_globe,
            R.color.tile_teal, Kind.EMBEDDED, R.string.apps_free_badge, engine = Engines.TOR
        ),
        App(
            "geph", R.string.tile_geph, R.string.apps_embedded_geph_desc, R.drawable.ic_bolt,
            R.color.tile_red, Kind.EMBEDDED, R.string.apps_free_badge, engine = Engines.GEPH
        ),
        App(
            "xray", R.string.tile_xray, R.string.apps_embedded_xray_desc, R.drawable.ic_server,
            R.color.tile_blue, Kind.EMBEDDED, R.string.apps_free_badge, engine = Engines.XRAY
        )
    )

    val EXTERNAL = listOf(
        App(
            "orbot", R.string.ext_orbot_name, R.string.ext_orbot_desc, R.drawable.ic_globe,
            R.color.tile_blue, Kind.INSTALLABLE, R.string.apps_free_badge,
            listOf("org.torproject.android"), "https://orbot.app"
        ),
        App(
            "gephapp", R.string.ext_geph_name, R.string.ext_geph_desc, R.drawable.ic_bolt,
            R.color.tile_purple, Kind.INSTALLABLE, R.string.apps_free_badge,
            listOf("io.geph.android"), "https://geph.io"
        ),
        App(
            "lantern", R.string.ext_lantern_name, R.string.ext_lantern_desc, R.drawable.ic_radio,
            R.color.tile_orange, Kind.INSTALLABLE, R.string.apps_free_badge,
            listOf("org.getlantern.lantern"), "https://lantern.io"
        ),
        App(
            "turbovpn", R.string.ext_turbo_name, R.string.ext_turbo_desc, R.drawable.ic_bolt,
            R.color.tile_cyan, Kind.INSTALLABLE, R.string.apps_proprietary_badge,
            listOf("free.vpn.unblock.proxy.turbovpn", "free.vpn.unblock.proxy.turbovpn.lite"), "https://turbovpn.com"
        ),
        App(
            "proton", R.string.ext_proton_name, R.string.ext_proton_desc, R.drawable.ic_shield,
            R.color.tile_indigo, Kind.INSTALLABLE, R.string.apps_proprietary_badge,
            listOf("ch.protonvpn.android"), "https://protonvpn.com"
        ),
        App(
            "windscribe", R.string.ext_windscribe_name, R.string.ext_windscribe_desc, R.drawable.ic_globe,
            R.color.tile_teal, Kind.INSTALLABLE, R.string.apps_proprietary_badge,
            listOf("com.windscribe.vpn"), "https://windscribe.com"
        ),
        App(
            "outline", R.string.ext_outline_name, R.string.ext_outline_desc, R.drawable.ic_shield,
            R.color.tile_green, Kind.INSTALLABLE, R.string.apps_free_badge,
            listOf("org.outline.android.client"), "https://getoutline.org"
        ),
        App(
            "openvpn", R.string.ext_openvpn_name, R.string.ext_openvpn_desc, R.drawable.ic_shield,
            R.color.tile_slate, Kind.INSTALLABLE, R.string.apps_proprietary_badge,
            listOf("net.openvpn.openvpn"), "https://openvpn.net/"
        ),
        App(
            "argo", R.string.ext_argo_name, R.string.ext_argo_desc, R.drawable.ic_bolt,
            R.color.tile_amber, Kind.PROPRIETARY, R.string.apps_proprietary_badge
        ),
        App(
            "mami", R.string.ext_mami_name, R.string.ext_mami_desc, R.drawable.ic_shield,
            R.color.tile_pink, Kind.PROPRIETARY, R.string.apps_proprietary_badge
        )
    )

    val ALL: List<App> = BUILT_IN + EXTERNAL

    fun find(id: String): App? = ALL.firstOrNull { it.id == id }

    /** Returns the package name if a launchable app from [App.packages] is installed. */
    fun installedPackage(ctx: Context, app: App): String? {
        for (pkg in app.packages) {
            if (runCatching { ctx.packageManager.getLaunchIntentForPackage(pkg) }.getOrNull() != null) return pkg
        }
        return null
    }

    fun openPackage(ctx: Context, pkg: String): Boolean {
        val intent = runCatching { ctx.packageManager.getLaunchIntentForPackage(pkg) }.getOrNull() ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { ctx.startActivity(intent) }.isSuccess
    }

    fun openPlay(ctx: Context, query: String): Boolean {
        val encoded = Uri.encode(query)
        if (start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$encoded")))) return true
        return start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=$encoded&c=apps")))
    }

    fun openUrl(ctx: Context, url: String): Boolean = start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    private fun start(ctx: Context, intent: Intent): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { ctx.startActivity(intent) }.isSuccess
    }
}
