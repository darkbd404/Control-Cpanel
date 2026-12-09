package com.example.auth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordHasher {
    private const val ITERATIONS = 65_536
    private const val KEY_LENGTH_BITS = 256
    private val random = SecureRandom()

    data class SaltedHash(
        val saltBase64: String,
        val hashBase64: String
    )

    fun hashSecret(secret: CharArray): SaltedHash {
        val salt = ByteArray(16)
        random.nextBytes(salt)
        val hash = pbkdf2(secret, salt)
        return SaltedHash(
            saltBase64 = Base64.getEncoder().encodeToString(salt),
            hashBase64 = Base64.getEncoder().encodeToString(hash)
        )
    }

    fun verifySecret(secret: CharArray, saltBase64: String, expectedHashBase64: String): Boolean {
        return try {
            val salt = Base64.getDecoder().decode(saltBase64)
            val expected = Base64.getDecoder().decode(expectedHashBase64)
            val actual = pbkdf2(secret, salt)
            MessageDigest.isEqual(actual, expected)
        } catch (_: Exception) {
            false
        }
    }

    fun generateSixDigitCode(): String {
        val code = 100_000 + random.nextInt(900_000)
        return code.toString()
    }

    private fun pbkdf2(secret: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(secret, salt, ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }
}
