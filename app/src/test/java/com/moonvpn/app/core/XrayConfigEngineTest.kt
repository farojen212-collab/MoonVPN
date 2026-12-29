package com.moonvpn.app.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XrayConfigEngineTest {

    private val opts = XrayConfig.Options()

    private fun rulesOf(root: JSONObject) = root.getJSONObject("routing").getJSONArray("rules")

    @Test
    fun warpConfigHasWireguardOutbound() {
        val json = XrayConfig.buildWarpConfig(
            "cHJpdmF0ZS1rZXk=",
            "172.16.0.2",
            "2606:4700:110:8b8c:7b41:1966:9eb9:4017",
            listOf(198, 48, 116),
            "162.159.192.4:2408",
            opts
        )
        val root = JSONObject(json)
        assertEquals("tun", root.getJSONArray("inbounds").getJSONObject(0).getString("tag"))

        val proxy = root.getJSONArray("outbounds").getJSONObject(0)
        assertEquals("proxy", proxy.getString("tag"))
        assertEquals("wireguard", proxy.getString("protocol"))

        val settings = proxy.getJSONObject("settings")
        assertEquals("cHJpdmF0ZS1rZXk=", settings.getString("secretKey"))
        assertEquals(2, settings.getJSONArray("address").length())
        assertEquals("172.16.0.2/32", settings.getJSONArray("address").getString(0))
        assertEquals(
            "2606:4700:110:8b8c:7b41:1966:9eb9:4017/128",
            settings.getJSONArray("address").getString(1)
        )
        assertEquals(1280, settings.getInt("mtu"))
        assertTrue(settings.getBoolean("noKernelTun"))
        assertEquals(3, settings.getJSONArray("reserved").length())
        assertEquals(198, settings.getJSONArray("reserved").getInt(0))

        val peer = settings.getJSONArray("peers").getJSONObject(0)
        assertEquals(WarpManager.PUBLIC_KEY, peer.getString("publicKey"))
        assertEquals("162.159.192.4:2408", peer.getString("endpoint"))
        assertEquals("0.0.0.0/0", peer.getJSONArray("allowedIPs").getString(0))

        val rules = rulesOf(root)
        var dnsRule = false
        for (i in 0 until rules.length()) {
            if (rules.getJSONObject(i).optString("outboundTag") == "dns-out") dnsRule = true
        }
        assertFalse(dnsRule)
    }

    @Test
    fun warpConfigSkipsBlankIpv6() {
        val json = XrayConfig.buildWarpConfig("key", "172.16.0.2", "", listOf(0, 0, 0), "162.159.192.1:2408", opts)
        val settings = JSONObject(json).getJSONArray("outbounds").getJSONObject(0).getJSONObject("settings")
        assertEquals(1, settings.getJSONArray("address").length())
        assertEquals("172.16.0.2/32", settings.getJSONArray("address").getString(0))
    }

    @Test
    fun psiphonConfigRoutesTrafficAndDnsThroughLocalSocks() {
        val json = XrayConfig.buildPsiphonConfig(1080, XrayConfig.Options())
        val root = JSONObject(json)

        val proxy = root.getJSONArray("outbounds").getJSONObject(0)
        assertEquals("socks", proxy.getString("protocol"))
        val server = proxy.getJSONObject("settings").getJSONArray("servers").getJSONObject(0)
        assertEquals("127.0.0.1", server.getString("address"))
        assertEquals(1080, server.getInt("port"))

        val dns = root.getJSONObject("dns")
        assertEquals(XrayConfig.PSIPHON_DNS_TAG, dns.getString("tag"))
        assertEquals("https://1.1.1.1/dns-query", dns.getJSONArray("servers").getString(0))
        assertEquals("https://8.8.8.8/dns-query", dns.getJSONArray("servers").getString(1))

        val rules = rulesOf(root)
        var tunDns = false
        var internalDnsToProxy = false
        for (i in 0 until rules.length()) {
            val rule = rules.getJSONObject(i)
            if (rule.optString("outboundTag") == "dns-out" && rule.optString("port") == "53") tunDns = true
            val inbound = rule.optJSONArray("inboundTag")
            if (rule.optString("outboundTag") == "proxy" &&
                inbound != null && inbound.optString(0) == XrayConfig.PSIPHON_DNS_TAG
            ) {
                internalDnsToProxy = true
            }
        }
        assertTrue(tunDns)
        assertTrue(internalDnsToProxy)
    }

    @Test
    fun psiphonConfigKeepsBypassIranRules() {
        val json = XrayConfig.buildPsiphonConfig(9050, XrayConfig.Options(bypassIran = true))
        val rules = rulesOf(JSONObject(json))
        var irDomain = false
        var irIp = false
        for (i in 0 until rules.length()) {
            val rule = rules.getJSONObject(i)
            if (rule.optString("outboundTag") != "direct") continue
            val domains = rule.optJSONArray("domain")
            if (domains != null && domains.optString(0) == "domain:ir") irDomain = true
            val ips = rule.optJSONArray("ip")
            if (ips != null && ips.optString(0) == "geoip:ir") irIp = true
        }
        assertTrue(irDomain)
        assertTrue(irIp)
    }
}
