package com.moonvpn.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class ConfigFetcherTest {

    @Test
    fun extractLinksFromTelegramHtml() {
        val html = """
            <div class="tgme_widget_message_text">لینک تست:
            <a href="vless://uuid@a.com:443?type=ws&amp;security=tls#n1">vless://uuid@a.com:443?type=ws&amp;security=tls#n1</a>
            <code>trojan://pw@b.com:443?type=tcp#n2</code>
            &nbsp;vless://uuid@c.com:443?type=grpc&amp;security=tls#n3.
            </div>
        """.trimIndent()
        val links = ConfigFetcher.extractLinks(html)
        assertEquals(3, links.size)
        assertTrue(links[0].contains("&security=tls"))
        assertTrue(links.any { it.startsWith("trojan://pw@b.com") })
        assertTrue(links.any { it.endsWith("#n3") && !it.endsWith(".") })
    }

    @Test
    fun decodeBase64Subscription() {
        val body = Base64.getEncoder().encodeToString(
            "vless://uuid@a.com:443?type=ws&security=tls#a\ntrojan://pw@b.com:443#b\n".toByteArray()
        )
        val links = ConfigFetcher.decodeSubscription(body)
        assertEquals(2, links.size)
    }

    @Test
    fun decodePlainSubscription() {
        val links = ConfigFetcher.decodeSubscription("  ss://abc@d.com:8388#s  \n\nvless://u@e.com:443#e\n")
        assertEquals(2, links.size)
        assertTrue(ConfigFetcher.decodeSubscription("not-a-subscription").isEmpty())
    }

    @Test
    fun normalizeChannel() {
        assertEquals("v2ray_configs_pool", ConfigFetcher.normalizeChannel("@v2ray_configs_pool"))
        assertEquals("v2ray_configs", ConfigFetcher.normalizeChannel("https://t.me/v2ray_configs"))
        assertEquals("v2rayngvpn", ConfigFetcher.normalizeChannel("t.me/s/v2rayngvpn"))
        assertEquals("DirectVPN", ConfigFetcher.normalizeChannel("DirectVPN"))
        assertNull(ConfigFetcher.normalizeChannel("https://t.me/+AbCdEf"))
        assertNull(ConfigFetcher.normalizeChannel("https://t.me/joinchat/xyz"))
        assertNull(ConfigFetcher.normalizeChannel(""))
        assertNull(ConfigFetcher.normalizeChannel("bad name"))
    }

    @Test
    fun hostOfUrl() {
        assertEquals("example.com", ConfigFetcher.hostOf("https://www.example.com/sub?token=1"))
        assertEquals("sub.example.org", ConfigFetcher.hostOf("https://sub.example.org:8443/x"))
    }
}
