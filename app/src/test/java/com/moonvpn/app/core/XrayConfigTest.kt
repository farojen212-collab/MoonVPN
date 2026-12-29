package com.moonvpn.app.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class XrayConfigTest {

    private val vlessReality =
        "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=xhttp&security=reality&pbk=abcdefghijklmnopqrstuvwxyz0123456789ABCDEFG&fp=chrome&sni=www.example.com&sid=abcd&spx=%2F&mode=auto&path=%2Fxyz#Test%20Reality"
    private val vlessWs =
        "vless://11111111-2222-3333-4444-555555555555@1.2.3.4:443?type=ws&security=tls&path=%2Fws%3Fed%3D2048&host=cdn.example.com&sni=cdn.example.com&fp=chrome&alpn=h2%2Chttp%2F1.1#WS%20Node"
    private val vlessVision =
        "vless://11111111-2222-3333-4444-555555555555@example.org:443?type=tcp&security=tls&flow=xtls-rprx-vision&sni=example.org&fp=chrome#Vision"
    private val trojanWs =
        "trojan://secret-pass@tr.example.com:443?type=ws&path=%2Ftr&host=tr.example.com&sni=tr.example.com#Trojan"

    private fun vmessLink(obj: String): String =
        "vmess://" + Base64.getEncoder().encodeToString(obj.toByteArray(Charsets.UTF_8))

    @Test
    fun fullConfigRealityXhttpWithResolvedHost() {
        val json = XrayConfig.buildFullConfig(
            vlessReality,
            mapOf("example.com" to listOf("10.0.0.1", "10.0.0.2")),
            XrayConfig.Options()
        )
        assertNotNull(json)
        val root = JSONObject(json!!)
        assertEquals("tun", root.getJSONArray("inbounds").getJSONObject(0).getString("protocol"))
        assertEquals(1500, root.getJSONArray("inbounds").getJSONObject(0).getJSONObject("settings").getInt("MTU"))

        val proxy = root.getJSONArray("outbounds").getJSONObject(0)
        assertEquals("proxy", proxy.getString("tag"))
        assertEquals("vless", proxy.getString("protocol"))
        val user = proxy.getJSONObject("settings").getJSONArray("vnext").getJSONObject(0)
            .getJSONArray("users").getJSONObject(0)
        assertEquals("11111111-2222-3333-4444-555555555555", user.getString("id"))
        assertEquals("none", user.getString("encryption"))
        assertFalse(user.has("flow"))
        val stream = proxy.getJSONObject("streamSettings")
        assertEquals("xhttp", stream.getString("network"))
        assertEquals("reality", stream.getString("security"))
        val reality = stream.getJSONObject("realitySettings")
        assertEquals("abcdefghijklmnopqrstuvwxyz0123456789ABCDEFG", reality.getString("publicKey"))
        assertEquals("abcd", reality.getString("shortId"))
        assertEquals("www.example.com", reality.getString("serverName"))
        assertEquals("chrome", reality.getString("fingerprint"))
        assertEquals("/", reality.getString("spiderX"))
        assertFalse(reality.has("show"))
        val xhttp = stream.getJSONObject("xhttpSettings")
        assertEquals("/xyz", xhttp.getString("path"))
        assertEquals("auto", xhttp.getString("mode"))
        assertEquals("UseIP", stream.getJSONObject("sockopt").getString("domainStrategy"))

        val dnsHosts = root.getJSONObject("dns").getJSONObject("hosts")
        assertEquals(2, dnsHosts.getJSONArray("example.com").length())

        val tags = (0 until root.getJSONArray("outbounds").length()).map {
            root.getJSONArray("outbounds").getJSONObject(it).getString("tag")
        }
        assertEquals(listOf("proxy", "direct", "block", "dns-out"), tags)
        assertEquals(0, root.getJSONObject("stats").length())
        assertNotNull(root.getJSONObject("policy").getJSONObject("levels").optJSONObject("8"))
    }

    @Test
    fun vlessWsTls() {
        val out = XrayConfig.buildOutbound(vlessWs)!!
        val stream = out.getJSONObject("streamSettings")
        assertEquals("ws", stream.getString("network"))
        assertEquals("tls", stream.getString("security"))
        assertEquals("/ws?ed=2048", stream.getJSONObject("wsSettings").getString("path"))
        assertEquals("cdn.example.com", stream.getJSONObject("wsSettings").getString("host"))
        val tls = stream.getJSONObject("tlsSettings")
        assertEquals("cdn.example.com", tls.getString("serverName"))
        assertEquals(2, tls.getJSONArray("alpn").length())
        assertFalse(stream.has("sockopt"))
    }

    @Test
    fun vlessVisionFlow() {
        val out = XrayConfig.buildOutbound(vlessVision)!!
        val user = out.getJSONObject("settings").getJSONArray("vnext").getJSONObject(0)
            .getJSONArray("users").getJSONObject(0)
        assertEquals("xtls-rprx-vision", user.getString("flow"))
        val stream = out.getJSONObject("streamSettings")
        assertEquals("tcp", stream.getString("network"))
        assertEquals("example.org", stream.getJSONObject("tlsSettings").getString("serverName"))
    }

    @Test
    fun vmessWsAndTcpHttp() {
        val wsJson = """{"v":"2","ps":"vmess ws","add":"vm.example.com","port":"443","id":"11111111-2222-3333-4444-555555555555","aid":"0","scy":"auto","net":"ws","type":"none","host":"vm.example.com","path":"/vm","tls":"tls","sni":"vm.example.com","fp":"chrome"}"""
        val ws = XrayConfig.buildOutbound(vmessLink(wsJson))!!
        assertEquals("vmess", ws.getString("protocol"))
        val wu = ws.getJSONObject("settings").getJSONArray("vnext").getJSONObject(0)
            .getJSONArray("users").getJSONObject(0)
        assertEquals(0, wu.getInt("alterId"))
        assertEquals("auto", wu.getString("security"))
        val wsStream = ws.getJSONObject("streamSettings")
        assertEquals("ws", wsStream.getString("network"))
        assertEquals("tls", wsStream.getString("security"))
        assertEquals("/vm", wsStream.getJSONObject("wsSettings").getString("path"))

        val tcpJson = """{"v":"2","ps":"vmess tcp","add":"9.9.9.9","port":8080,"id":"11111111-2222-3333-4444-555555555555","aid":"0","net":"tcp","type":"http","host":"a.com","path":"/b","tls":""}"""
        val tcp = XrayConfig.buildOutbound(vmessLink(tcpJson))!!
        val tcpStream = tcp.getJSONObject("streamSettings")
        assertEquals("tcp", tcpStream.getString("network"))
        assertFalse(tcpStream.has("security"))
        val header = tcpStream.getJSONObject("tcpSettings").getJSONObject("header")
        assertEquals("http", header.getString("type"))
        assertEquals("a.com", header.getJSONObject("request").getJSONObject("headers").getJSONArray("Host").getString(0))
        assertEquals("/b", header.getJSONObject("request").getJSONArray("path").getString(0))
    }

    @Test
    fun trojanWs() {
        val out = XrayConfig.buildOutbound(trojanWs)!!
        assertEquals("trojan", out.getString("protocol"))
        val server = out.getJSONObject("settings").getJSONArray("servers").getJSONObject(0)
        assertEquals("secret-pass", server.getString("password"))
        assertEquals("tr.example.com", server.getString("address"))
        val stream = out.getJSONObject("streamSettings")
        assertEquals("tls", stream.getString("security"))
        assertEquals("ws", stream.getString("network"))
    }

    @Test
    fun shadowsocks() {
        val user = Base64.getEncoder().encodeToString("aes-256-gcm:password".toByteArray())
        val out = XrayConfig.buildOutbound("ss://$user@ss.example.com:8388#SS")!!
        assertEquals("shadowsocks", out.getString("protocol"))
        val server = out.getJSONObject("settings").getJSONArray("servers").getJSONObject(0)
        assertEquals("aes-256-gcm", server.getString("method"))
        assertEquals("password", server.getString("password"))
        assertEquals(8388, server.getInt("port"))
    }

    @Test
    fun grpcAndHttpupgradeAndKcp() {
        val grpc = XrayConfig.buildOutbound(
            "vless://uuid@1.1.1.1:443?type=grpc&security=tls&serviceName=mygrpc&mode=multi&sni=a.com#g"
        )!!
        val gs = grpc.getJSONObject("streamSettings")
        assertEquals("grpc", gs.getString("network"))
        assertEquals("mygrpc", gs.getJSONObject("grpcSettings").getString("serviceName"))
        assertTrue(gs.getJSONObject("grpcSettings").getBoolean("multiMode"))

        val hu = XrayConfig.buildOutbound(
            "vless://uuid@1.1.1.1:443?type=httpupgrade&security=tls&path=%2Fhu&host=a.com#h"
        )!!
        assertEquals("httpupgrade", hu.getJSONObject("streamSettings").getString("network"))
        assertEquals("/hu", hu.getJSONObject("streamSettings").getJSONObject("httpupgradeSettings").getString("path"))

        val kcp = XrayConfig.buildOutbound(
            "vless://uuid@1.1.1.1:443?type=kcp&headerType=wechat-video&seed=abc#k"
        )!!
        val ks = kcp.getJSONObject("streamSettings")
        assertEquals("kcp", ks.getString("network"))
        val mask = ks.getJSONObject("finalmask").getJSONArray("udp").getJSONObject(0)
        assertEquals("mkcp-legacy", mask.getString("type"))
        assertEquals("wechat", mask.getJSONObject("settings").getString("header"))
        assertEquals("abc", mask.getJSONObject("settings").getString("value"))
    }

    @Test
    fun bypassIranRouting() {
        val json = XrayConfig.buildFullConfig(vlessWs, emptyMap(), XrayConfig.Options(bypassIran = true))!!
        val rules = JSONObject(json).getJSONObject("routing").getJSONArray("rules")
        var hasIrDomain = false
        var hasIrIp = false
        for (i in 0 until rules.length()) {
            val r = rules.getJSONObject(i)
            val domain = r.optJSONArray("domain")
            val ip = r.optJSONArray("ip")
            if (domain != null && (0 until domain.length()).any { domain.getString(it) == "geosite:category-ir" }) hasIrDomain = true
            if (ip != null && (0 until ip.length()).any { ip.getString(it) == "geoip:ir" }) hasIrIp = true
        }
        assertTrue(hasIrDomain)
        assertTrue(hasIrIp)
    }

    @Test
    fun localDnsRuleAndServers() {
        val json = XrayConfig.buildFullConfig(
            vlessWs, emptyMap(), XrayConfig.Options(localDns = true, dnsServers = listOf("1.1.1.1", "8.8.8.8"))
        )!!
        val root = JSONObject(json)
        val rules = root.getJSONObject("routing").getJSONArray("rules")
        assertEquals("dns-out", rules.getJSONObject(0).getString("outboundTag"))
        assertEquals("53", rules.getJSONObject(0).getString("port"))
        assertEquals(2, root.getJSONObject("dns").getJSONArray("servers").length())
    }

    @Test
    fun invalidLinkGivesNull() {
        assertNull(XrayConfig.buildOutbound("vless://uuid@example.com:443?security=reality#x"))
        assertNull(XrayConfig.buildOutbound("unknown://x"))
        assertNull(XrayConfig.buildFullConfig("vmess://notbase64!!", emptyMap(), XrayConfig.Options()))
    }
}
