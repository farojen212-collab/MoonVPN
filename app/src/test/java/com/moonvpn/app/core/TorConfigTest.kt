package com.moonvpn.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TorConfigTest {

    @Test
    fun torrcPinsSocksAndDataDirectory() {
        val dir = File("/data/user/0/com.moonvpn.app/no_backup/tor")
        val lines = TorEngine.torrc(dir, 19050).trim().lines()
        assertEquals("SocksPort 127.0.0.1:19050", lines.first())
        assertTrue(lines.contains("DataDirectory ${dir.absolutePath}"))
        assertTrue(lines.contains("ClientOnly 1"))
        assertTrue(lines.contains("SocksPolicy accept 127.0.0.0/8"))
        assertTrue(lines.contains("SocksPolicy reject *"))
        assertTrue(lines.contains("Log notice stdout"))
        assertTrue(lines.contains("AvoidDiskWrites 1"))
    }

    @Test
    fun torrcHasNoBridges() {
        val text = TorEngine.torrc(File("/tmp/tor"), 9050)
        assertTrue(!text.contains("UseBridges"))
        assertTrue(!text.contains("ClientTransportPlugin"))
    }
}
