package com.moonvpn.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject
import java.util.Base64

class ShareLinkParserTest {

    private val vlessReality =
        "vless://11111111-2222-3333-4444-555555555555@example.com:443?type=xhttp&security=reality&pbk=abcdefghijklmnopqrstuvwxyz0123456789ABCDEFG&fp=chrome&sni=www.example.com&sid=abcd&spx=%2F&mode=auto&path=%2Fxyz#Test%20Reality"

    private val vlessWs =
        "vless://11111111-2222-3333-4444-555555555555@1.2.3.4:443?type=ws&security=tls&path=%2Fws%3Fed%3D2048&host=cdn.example.com&sni=cdn.example.com&fp=chrome&alpn=h2%2Chttp%2F1.1#WS%20Node"

    private val vlessVision =
        "vless://11111111-2222-3333-4444-555555555555@example.org:443?type=tcp&security=tls&flow=xtls-rprx-vision&sni=example.org&fp=chrome#Vision"

    private fun vmessLink(obj: String): String {
        return "vmess://" + Base64.getEncoder().encodeToString(obj.toByteArray(Charsets.UTF_8))
    }

    @Test
    fun parseVlessRealityXhttp() {
        val p = ShareLinkParser.parse(vlessReality, "@chan")!!
        assertEquals("vless", p.protocol)
        assertEquals("example.com", p.host)
        assertEquals(443, p.port)
        assertEquals("Test Reality", p.name)
        assertEquals("@chan", p.source)
    }

    @Test
    fun parseVlessWs() {
        val p = ShareLinkParser.parse(vlessWs)!!
        assertEquals("vless", p.protocol)
        assertEquals("1.2.3.4", p.host)
        assertEquals(443, p.port)
        assertEquals("WS Node", p.name)
    }

    @Test
    fun parseVlessVision() {
        val p = ShareLinkParser.parse(vlessVision)!!
        assertEquals("example.org", p.host)
        assertEquals("Vision", p.name)
    }

    @Test
    fun rejectRealityWithoutPbk() {
        val bad = "vless://uuid@example.com:443?type=tcp&security=reality&sni=a.com#bad"
        assertNull(ShareLinkParser.parse(bad))
    }

    @Test
    fun rejectUnknownNetworkAndGarbage() {
        assertNull(ShareLinkParser.parse("vless://uuid@example.com:443?type=foobar#x"))
        assertNull(ShareLinkParser.parse("vless://@example.com:443#x"))
        assertNull(ShareLinkParser.parse("http://example.com"))
        assertNull(ShareLinkParser.parse("vless://uuid@example.com#x"))
        assertNull(ShareLinkParser.parse(""))
    }

    @Test
    fun parseVmessWs() {
        val json = """{"v":"2","ps":"vmess ws","add":"vm.example.com","port":"443","id":"11111111-2222-3333-4444-555555555555","aid":"0","scy":"auto","net":"ws","type":"none","host":"vm.example.com","path":"/vm","tls":"tls","sni":"vm.example.com","fp":"chrome"}"""
        val p = ShareLinkParser.parse(vmessLink(json), "@c")!!
        assertEquals("vmess", p.protocol)
        assertEquals("vm.example.com", p.host)
        assertEquals(443, p.port)
        assertEquals("vmess ws", p.name)
    }

    @Test
    fun parseVmessTcpHttpObfs() {
        val json = """{"v":"2","ps":"vmess tcp","add":"9.9.9.9","port":8080,"id":"11111111-2222-3333-4444-555555555555","aid":"0","net":"tcp","type":"http","host":"a.com","path":"/b","tls":""}"""
        val p = ShareLinkParser.parse(vmessLink(json))!!
        assertEquals("9.9.9.9", p.host)
        assertEquals(8080, p.port)
    }

    @Test
    fun parseTrojanWsDefaultTls() {
        val p = ShareLinkParser.parse("trojan://secret-pass@tr.example.com:443?type=ws&path=%2Ftr&host=tr.example.com&sni=tr.example.com#Trojan")!!
        assertEquals("trojan", p.protocol)
        assertEquals("tr.example.com", p.host)
        assertEquals("Trojan", p.name)
    }

    @Test
    fun parseSsSip002() {
        val user = Base64.getEncoder().encodeToString("aes-256-gcm:password".toByteArray())
        val p = ShareLinkParser.parse("ss://$user@ss.example.com:8388#SS%20Node")!!
        assertEquals("ss", p.protocol)
        assertEquals("ss.example.com", p.host)
        assertEquals(8388, p.port)
        assertEquals("SS Node", p.name)
        val parts = ShareLinkParser.parseSsParts("ss://$user@ss.example.com:8388#SS%20Node")!!
        assertEquals("aes-256-gcm", parts.method)
        assertEquals("password", parts.password)
    }

    @Test
    fun parseSsLegacy() {
        val body = Base64.getEncoder().encodeToString("chacha20-ietf-poly1305:pw@ss.example.com:8388".toByteArray())
        val parts = ShareLinkParser.parseSsParts("ss://$body#legacy")!!
        assertEquals("ss.example.com", parts.host)
        assertEquals(8388, parts.port)
        assertEquals("chacha20-ietf-poly1305", parts.method)
        assertEquals("pw", parts.password)
        assertEquals("legacy", parts.name)
    }

    @Test
    fun rejectSsWithPlugin() {
        val user = Base64.getEncoder().encodeToString("aes-256-gcm:password".toByteArray())
        assertNull(ShareLinkParser.parseSsParts("ss://$user@ss.example.com:8388?plugin=obfs-local%3Bobfs%3Dhttp#x"))
    }

    @Test
    fun parseIpv6Host() {
        val p = ShareLinkParser.parse("trojan://pw@[2001:db8::1]:443?type=tcp#v6")!!
        assertEquals("2001:db8::1", p.host)
        assertEquals(443, p.port)
    }

    @Test
    fun codecBasics() {
        assertEquals("aes-256-gcm:password", Codec.base64DecodeToString("YWVzLTI1Ni1nY206cGFzc3dvcmQ="))
        assertEquals("aes-256-gcm:password", Codec.base64DecodeToString("YWVzLTI1Ni1nY206cGFzc3dvcmQ"))
        assertEquals("a&b=c", Codec.percentDecode("a%26b%3Dc"))
        assertEquals("a<b>&\"'", Codec.htmlUnescape("a&lt;b&gt;&amp;&quot;&#39;"))
        assertEquals(40, Codec.sha1Hex("abc").length)
        val key = Codec.base64UrlEncodeNoPad(ByteArray(32) { 7 })
        assertFalse(key.contains('='))
        assertFalse(key.contains('+'))
        assertFalse(key.contains('/'))
    }

    @Test
    fun profileJsonRoundtrip() {
        val p = ShareLinkParser.parse(vlessWs, "@src")!!
        val back = Profile.fromJson(p.toJson())
        assertNotNull(back)
        assertEquals(p, back)
        assertNull(Profile.fromJson(JSONObject()))
    }
}
