package com.moonvpn.app.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WireGuardTest {
    private val base =
        "wireguard://8JT37AR7Onu%2BtYQl7ltFjRrtAVzkL%2FwH%2BlUdySXb2k8%3D@162.159.192.17:4500" +
            "?address=172.16.0.2%2F32&reserved=249%2C24%2C151" +
            "&publickey=bmXOC%2BF1FxEMF9dyiK2H5%2F1SUtzH0JuVo51h2wPfgyo%3D&mtu=1280&keepalive=5"
    private val link = "$base#fast%20node"

    @Test
    fun parsesLink() {
        val p = ShareLinkParser.parseWireGuard(link)
        assertTrue(p != null)
        requireNotNull(p)
        assertEquals("8JT37AR7Onu+tYQl7ltFjRrtAVzkL/wH+lUdySXb2k8=", p.privateKey)
        assertEquals("bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo=", p.publicKey)
        assertEquals("162.159.192.17", p.host)
        assertEquals(4500, p.port)
        assertEquals(listOf("172.16.0.2/32"), p.addresses)
        assertEquals(listOf(249, 24, 151), p.reserved)
        assertEquals(1280, p.mtu)
        assertEquals("fast node", p.name)
    }

    @Test
    fun rejectsAmneziaWg() {
        assertNull(ShareLinkParser.parseWireGuard("$base&wnoise=random&wnoisecount=5"))
        assertNull(ShareLinkParser.parseWireGuard("$base&wpayloadsize=5-10"))
    }

    @Test
    fun rejectsIncompleteLinks() {
        assertNull(ShareLinkParser.parseWireGuard("wireguard://8JT37AR7Onu%2BtYQl7ltFjRrtAVzkL%2FwH%2BlUdySXb2k8%3D@#name"))
        assertNull(ShareLinkParser.parseWireGuard("wireguard://short@1.2.3.4:51820?address=172.16.0.2/32&publickey=abc"))
        assertNull(
            ShareLinkParser.parseWireGuard(
                "wireguard://8JT37AR7Onu%2BtYQl7ltFjRrtAVzkL%2FwH%2BlUdySXb2k8%3D@1.2.3.4:51820?address=172.16.0.2/32"
            )
        )
    }

    @Test
    fun buildsOutbound() {
        val out = XrayConfig.buildOutbound(link)
        assertTrue(out != null)
        requireNotNull(out)
        assertEquals("wireguard", out.getString("protocol"))
        val settings = out.getJSONObject("settings")
        assertEquals("8JT37AR7Onu+tYQl7ltFjRrtAVzkL/wH+lUdySXb2k8=", settings.getString("secretKey"))
        assertEquals(1280, settings.getInt("mtu"))
        assertTrue(settings.getBoolean("noKernelTun"))
        assertEquals(listOf(249, 24, 151), (0 until settings.getJSONArray("reserved").length()).map {
            settings.getJSONArray("reserved").getInt(it)
        })
        val peer = settings.getJSONArray("peers").getJSONObject(0)
        assertEquals("162.159.192.17:4500", peer.getString("endpoint"))
        assertEquals("bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo=", peer.getString("publicKey"))
    }

    @Test
    fun fullConfigKeepsWireGuard() {
        val json = XrayConfig.buildFullConfig(link, emptyMap(), XrayConfig.Options())
        assertTrue(json != null)
        val root = JSONObject(requireNotNull(json))
        assertEquals("wireguard", root.getJSONArray("outbounds").getJSONObject(0).getString("protocol"))
    }

    @Test
    fun profileAndSubscriptionKeepWireGuard() {
        val profile = ShareLinkParser.parse(link, "src")
        assertTrue(profile != null)
        assertEquals("wireguard", requireNotNull(profile).protocol)

        val body = "wireguard://8JT37AR7Onu%2BtYQl7ltFjRrtAVzkL%2FwH%2BlUdySXb2k8%3D@1.2.3.4:51820" +
            "?address=172.16.0.2/32&publickey=bmXOC%2BF1FxEMF9dyiK2H5%2F1SUtzH0JuVo51h2wPfgyo%3D\n" +
            "vless://id@example.com:443?type=tcp#x\n"
        val links = ConfigFetcher.decodeSubscription(body)
        assertEquals(2, links.size)
        assertTrue(links.any { it.startsWith("wireguard://") })
    }
}
