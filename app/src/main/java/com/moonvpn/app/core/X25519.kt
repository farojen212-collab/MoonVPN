package com.moonvpn.app.core

import java.math.BigInteger
import java.security.SecureRandom

/** X25519 (Curve25519 Diffie-Hellman) for WireGuard / Cloudflare WARP keys. */
object X25519 {
    private val P: BigInteger = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
    private val A24: BigInteger = BigInteger.valueOf(121665)
    private val BASE_POINT = ByteArray(32).also { it[0] = 9 }

    data class KeyPair(val privateKey: ByteArray, val publicKey: ByteArray)

    private fun decodeLE(bytes: ByteArray): BigInteger {
        val copy = bytes.copyOf(32)
        copy[31] = (copy[31].toInt() and 0x7f).toByte()
        val be = ByteArray(32)
        for (i in 0 until 32) be[i] = copy[31 - i]
        return BigInteger(1, be)
    }

    private fun encodeLE(n: BigInteger): ByteArray {
        var v = n.mod(P)
        val out = ByteArray(32)
        val mask = BigInteger.valueOf(0xff)
        for (i in 0 until 32) {
            out[i] = v.and(mask).toInt().toByte()
            v = v.shiftRight(8)
        }
        return out
    }

    fun clamp(k: ByteArray): ByteArray {
        val c = ByteArray(32)
        for (i in 0 until 32) c[i] = if (i < k.size) k[i] else 0
        c[0] = (c[0].toInt() and 248).toByte()
        c[31] = ((c[31].toInt() and 127) or 64).toByte()
        return c
    }

    fun scalarMult(scalar: ByteArray, uBytes: ByteArray): ByteArray {
        val k = clamp(scalar)
        val x1 = decodeLE(uBytes)
        var x2 = BigInteger.ONE
        var z2 = BigInteger.ZERO
        var x3 = x1
        var z3 = BigInteger.ONE
        var swap = 0
        for (t in 254 downTo 0) {
            val kt = (k[t ushr 3].toInt() ushr (t and 7)) and 1
            swap = swap xor kt
            if (swap != 0) {
                val tx = x2; x2 = x3; x3 = tx
                val tz = z2; z2 = z3; z3 = tz
            }
            swap = kt
            val a = x2.add(z2).mod(P)
            val aa = a.multiply(a).mod(P)
            val b = x2.subtract(z2).mod(P)
            val bb = b.multiply(b).mod(P)
            val e = aa.subtract(bb).mod(P)
            val c = x3.add(z3).mod(P)
            val d = x3.subtract(z3).mod(P)
            val da = d.multiply(a).mod(P)
            val cb = c.multiply(b).mod(P)
            val daPlusCb = da.add(cb).mod(P)
            val daMinusCb = da.subtract(cb).mod(P)
            x3 = daPlusCb.multiply(daPlusCb).mod(P)
            z3 = x1.multiply(daMinusCb.multiply(daMinusCb).mod(P)).mod(P)
            x2 = aa.multiply(bb).mod(P)
            z2 = e.multiply(aa.add(A24.multiply(e).mod(P)).mod(P)).mod(P)
        }
        if (swap != 0) {
            val tx = x2; x2 = x3; x3 = tx
            val tz = z2; z2 = z3; z3 = tz
        }
        val inv = z2.modPow(P.subtract(BigInteger.TWO), P)
        return encodeLE(x2.multiply(inv).mod(P))
    }

    fun publicKey(privateKey: ByteArray): ByteArray = scalarMult(privateKey, BASE_POINT)

    fun generateKeyPair(random: SecureRandom = SecureRandom()): KeyPair {
        val priv = ByteArray(32)
        random.nextBytes(priv)
        return KeyPair(priv, publicKey(priv))
    }
}
