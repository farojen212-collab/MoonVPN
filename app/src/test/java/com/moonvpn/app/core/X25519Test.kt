package com.moonvpn.app.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.security.SecureRandom

class X25519Test {

    private fun hex(s: String): ByteArray {
        val out = ByteArray(s.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(s[i * 2], 16)
            val lo = Character.digit(s[i * 2 + 1], 16)
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    @Test
    fun rfc7748Vector1() {
        val scalar = hex("a546e36bf0527c9d3b16154b82465edd62144c0ac1fc5a18506a2244ba449ac4")
        val u = hex("e6db6867583030db3594c1a424b15f7c726624ec26b3353b10a903a6d0ab1c4c")
        val expected = hex("c3da55379de9c6908e94ea4df28d084f32eccf03491c71f754b4075577a28552")
        assertArrayEquals(expected, X25519.scalarMult(scalar, u))
    }

    @Test
    fun rfc7748Vector2() {
        val scalar = hex("4b66e9d4d1b4673c5ad22691957d6af5c11b6421e0ea01d42ca4169e7918ba0d")
        val u = hex("e5210f12786811d3f4b7959d0538ae2c31dbe7106fc03c3efc4cd549c715a493")
        val expected = hex("95cbde9476e8907d7aade45cb4b873f88b595a68799fa152e6f8f7647aac7957")
        assertArrayEquals(expected, X25519.scalarMult(scalar, u))
    }

    @Test
    fun matchesRealCloudflareWarpRegistration() {
        val privateKey = hex("382ea1a37ebfc670e09811d2dd09e9ba83d141062b8914ba1d5e2b2f3f4e4c4f")
        assertEquals("OC6ho36/xnDgmBHS3QnpuoPRQQYriRS6HV4rLz9OTE8=", Codec.base64Encode(privateKey))
        assertEquals(
            "SAmKZ/ZPa5UVGO+PGMS7xkHZnEvk7nvsAr4dBZXjVh0=",
            Codec.base64Encode(X25519.publicKey(privateKey))
        )
    }

    @Test
    fun sharedSecretIsSymmetric() {
        val a = X25519.generateKeyPair(SecureRandom())
        val b = X25519.generateKeyPair(SecureRandom())
        assertArrayEquals(
            X25519.scalarMult(a.privateKey, b.publicKey),
            X25519.scalarMult(b.privateKey, a.publicKey)
        )
    }
}
