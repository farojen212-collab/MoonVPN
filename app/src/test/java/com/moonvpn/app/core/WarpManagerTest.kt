package com.moonvpn.app.core

import org.junit.Assert.assertEquals
import org.junit.Test

class WarpManagerTest {

    private val response = """
        {
          "id": "a1b2c3",
          "type": "a",
          "key": "SAmKZ/ZPa5UVGO+PGMS7xkHZnEvk7nvsAr4dBZXjVh0=",
          "config": {
            "client_id": "xjB0",
            "peers": [
              {
                "public_key": "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo=",
                "endpoint": {
                  "v4": "162.159.192.4:0",
                  "host": "engage.cloudflareclient.com:2408",
                  "ports": [2408, 500, 1701, 4500]
                }
              }
            ],
            "interface": {
              "addresses": {
                "v4": "172.16.0.2",
                "v6": "2606:4700:110:8b8c:7b41:1966:9eb9:4017"
              }
            }
          }
        }
    """.trimIndent()

    @Test
    fun parsesRegistration() {
        val account = WarpManager.parseRegistration(response, "privateKey", "publicKey", "162.159.192.4:2408")
        assertEquals("privateKey", account.privateKey)
        assertEquals("publicKey", account.publicKey)
        assertEquals("172.16.0.2", account.ipv4)
        assertEquals("2606:4700:110:8b8c:7b41:1966:9eb9:4017", account.ipv6)
        assertEquals(listOf(198, 48, 116), account.reserved)
        assertEquals("162.159.192.4:2408", account.endpoint)
    }

    @Test
    fun fallsBackToZeroReservedWithoutClientId() {
        val withoutClientId = response.replace("\"client_id\": \"xjB0\",", "")
        val account = WarpManager.parseRegistration(withoutClientId, "privateKey", "publicKey", "162.159.192.1:2408")
        assertEquals(listOf(0, 0, 0), account.reserved)
    }

    @Test(expected = IllegalStateException::class)
    fun rejectsResponseWithoutAddresses() {
        WarpManager.parseRegistration("""{"config":{"peers":[{"public_key":"x"}]}}""", "k", "p", "162.159.192.1:2408")
    }

    @Test
    fun buildsWireguardConfigForAccount() {
        val account = WarpManager.Account("secret", "pub", "172.16.0.2", "", listOf(1, 2, 3), "162.159.195.1:2408")
        val json = WarpManager.buildConfig(account, XrayConfig.Options())
        assertEquals(true, json.contains("\"endpoint\":\"162.159.195.1:2408\""))
        assertEquals(true, json.contains("\"secretKey\":\"secret\""))
    }
}
