package com.moonvpn.app.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GephConfigTest {

    private fun keysOf(o: JSONObject): Set<String> {
        val out = HashSet<String>()
        val it = o.keys()
        while (it.hasNext()) out.add(it.next())
        return out
    }

    private fun build(dryRun: Boolean = false) =
        GephConfig.build(
            socksPort = if (dryRun) null else 1080,
            controlSocket = "/data/user/0/com.moonvpn.app/no_backup/geph/ctl.sock",
            cacheFile = "/data/user/0/com.moonvpn.app/no_backup/geph/cache/db-1",
            secret = "123456789012345678901234",
            dryRun = dryRun
        )

    @Test
    fun writesOnlyKeysTheEngineAccepts() {
        val cfg = build()
        assertEquals(GephConfig.KEYS.toSet(), keysOf(cfg))
    }

    @Test
    fun queryEngineHasNoTunnel() {
        val cfg = build(dryRun = true)
        assertTrue(cfg.isNull("socks5_listen"))
        assertTrue(cfg.getBoolean("dry_run"))
        assertTrue(cfg.isNull("control_listen"))
        assertEquals("123456789012345678901234", cfg.getJSONObject("credentials").getString("secret"))
    }

    @Test
    fun mainEngineListensOnLoopbackSocks() {
        val cfg = build()
        assertEquals("127.0.0.1:1080", cfg.getString("socks5_listen"))
        assertFalse(cfg.getBoolean("dry_run"))
        assertEquals("auto", cfg.getString("exit_constraint"))
        assertTrue(cfg.getJSONArray("port_forward").length() == 0)
    }

    @Test
    fun brokerAndKeysAreComplete() {
        val cfg = build()
        val race = cfg.getJSONObject("broker").getJSONObject("priority_race")
        assertEquals(setOf("2500", "1500", "500", "0"), keysOf(race))
        assertEquals(
            "geph-lambda-bouncer",
            race.getJSONObject("2500").getJSONObject("aws_lambda").getString("function_name")
        )
        assertEquals(
            "https://broker.geph.io",
            cfg.getJSONObject("tunneled_broker").getString("direct")
        )
        assertEquals(
            setOf("master", "mizaru_free", "mizaru_plus", "mizaru_bw"),
            keysOf(cfg.getJSONObject("broker_keys"))
        )
    }

    @Test
    fun cacheTagIsPerAccount() {
        assertNotEquals(GephConfig.cacheTag("1"), GephConfig.cacheTag("2"))
        assertEquals(32, GephConfig.cacheTag("1").length)
    }

    @Test
    fun configIsValidJson() {
        val text = build().toString()
        assertEquals(GephConfig.KEYS.size, JSONObject(text).length())
    }
}
