package com.snapmedia.app.core.util

import java.security.MessageDigest
import java.security.SecureRandom

object SecurityUtils {

    private val hexChars = "0123456789abcdef".toCharArray()

    fun generateSalt(byteCount: Int = 16): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return bytes.toHex()
    }

    fun hashPin(pin: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$saltHex:$pin".toByteArray(Charsets.UTF_8)
        return digest.digest(input).toHex()
    }

    fun verifyPin(pin: String, expectedHash: String, saltHex: String): Boolean {
        val computed = hashPin(pin, saltHex)
        return MessageDigest.isEqual(
            computed.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }

    private fun ByteArray.toHex(): String {
        val result = CharArray(size * 2)
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            result[i * 2] = hexChars[v ushr 4]
            result[i * 2 + 1] = hexChars[v and 0x0F]
        }
        return String(result)
    }
}
