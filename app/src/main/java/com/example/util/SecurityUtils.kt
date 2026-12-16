package com.example.util

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object SecurityUtils {
    private const val PBKDF2_ITERATIONS = 120_000
    private const val PBKDF2_KEY_BITS_256 = 256
    private const val PBKDF2_KEY_BITS_160 = 160

    fun newUuid(): String = UUID.randomUUID().toString()

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, salt: String, expectedHash: String): Boolean {
        val computed = hashPin(pin, salt)
        return constantTimeEquals(computed, expectedHash)
    }

    fun hashPassword(password: String, salt: String): String {
        val chars = password.toCharArray()
        val saltBytes = salt.toByteArray(Charsets.UTF_8)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val spec = PBEKeySpec(chars, saltBytes, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS_256)
            val derived = factory.generateSecret(spec).encoded
            "v2$" + derived.joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
            val spec = PBEKeySpec(chars, saltBytes, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS_160)
            val derived = factory.generateSecret(spec).encoded
            "v1$" + derived.joinToString("") { "%02x".format(it) }
        }
    }

    fun verifyPassword(password: String, salt: String, expectedHash: String): Boolean {
        if (expectedHash.isBlank() || salt.isBlank()) return false
        val chars = password.toCharArray()
        val saltBytes = salt.toByteArray(Charsets.UTF_8)
        val computed = when {
            expectedHash.startsWith("v2$") -> {
                runCatching {
                    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    val spec = PBEKeySpec(chars, saltBytes, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS_256)
                    "v2$" + factory.generateSecret(spec).encoded.joinToString("") { "%02x".format(it) }
                }.getOrNull() ?: return false
            }
            expectedHash.startsWith("v1$") -> {
                runCatching {
                    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
                    val spec = PBEKeySpec(chars, saltBytes, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS_160)
                    "v1$" + factory.generateSecret(spec).encoded.joinToString("") { "%02x".format(it) }
                }.getOrNull() ?: return false
            }
            else -> hashPin(password, salt)
        }
        return constantTimeEquals(computed, expectedHash)
    }

    fun sha256Short(input: String, length: Int = 8): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }.take(length)
    }

    fun shopLookupId(loginEmail: String): String {
        val normalized = loginEmail.trim().lowercase()
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("electropos_shop_v1:$normalized".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }
}
