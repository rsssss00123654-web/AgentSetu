package com.phoneuse.coding

import kotlinx.serialization.json.Json
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Versioned portable settings backup. Password and keys never appear in a plaintext file. */
internal object ProviderBackup {
    private val magic = byteArrayOf(65, 71, 83, 66, 1) // AGSB, version 1
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val TAG_SIZE = 16
    const val MAX_BYTES = 256_000
    private const val ITERATIONS = 600_000
    private val json = Json { ignoreUnknownKeys = false; isLenient = false }

    private fun key(password: CharArray, salt: ByteArray): ByteArray {
        require(password.size in 12..256)
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }

    fun encode(settings: ProviderSettings, password: CharArray, includeKeys: Boolean = false): ByteArray {
        settings.validate()
        val plain = json.encodeToString(ProviderSettings.serializer(),
            if (includeKeys) settings else settings.copy(keys = emptyMap())).toByteArray(Charsets.UTF_8)
        try {
            require(plain.size + magic.size + SALT_SIZE + IV_SIZE + TAG_SIZE <= MAX_BYTES)
            val random = SecureRandom()
            val salt = ByteArray(SALT_SIZE).also { random.nextBytes(it) }
            val iv = ByteArray(IV_SIZE).also { random.nextBytes(it) }
            val header = magic + salt + iv
            val secret = key(password, salt)
            try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(secret, "AES"), GCMParameterSpec(128, iv))
                cipher.updateAAD(header)
                return header + cipher.doFinal(plain)
            } finally { secret.fill(0) }
        } finally { plain.fill(0) }
    }

    fun decode(bytes: ByteArray, password: CharArray): ProviderSettings {
        val headerSize = magic.size + SALT_SIZE + IV_SIZE
        require(bytes.size in (headerSize + TAG_SIZE + 1)..MAX_BYTES)
        require(bytes.copyOfRange(0, magic.size).contentEquals(magic))
        val salt = bytes.copyOfRange(magic.size, magic.size + SALT_SIZE)
        val iv = bytes.copyOfRange(magic.size + SALT_SIZE, headerSize)
        val secret = key(password, salt)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(secret, "AES"), GCMParameterSpec(128, iv))
            cipher.updateAAD(bytes.copyOfRange(0, headerSize))
            val plain = cipher.doFinal(bytes, headerSize, bytes.size - headerSize)
            return try {
                json.decodeFromString(ProviderSettings.serializer(), plain.toString(Charsets.UTF_8)).also { it.validate() }
            } finally { plain.fill(0) }
        } finally { secret.fill(0) }
    }
}
