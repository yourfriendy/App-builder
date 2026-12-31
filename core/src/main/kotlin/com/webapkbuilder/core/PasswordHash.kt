package com.webapkbuilder.core

import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** "pbkdf2$iterations$salt$hash" (SHA-256, hex). The Python and PHP servers verify the same format. */
object PasswordHash {
    const val MIN_LENGTH = 8
    private const val ITERATIONS = 60000

    fun create(password: String, salt: ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }): String {
        require(password.length >= MIN_LENGTH) { "The admin password needs at least $MIN_LENGTH characters" }
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        val hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return "pbkdf2\$$ITERATIONS\$${hex(salt)}\$${hex(hash)}"
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
}
