package com.phoneuse.coding

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

internal object HostProofProtocol {
    fun hex(bytes: ByteArray): String = bytes.joinToString("") {
        (it.toInt() and 255).toString(16).padStart(2, '0')
    }
    fun sha256(bytes: ByteArray): String = hex(MessageDigest.getInstance("SHA-256").digest(bytes))
    fun canonical(method: String, path: String, token: String, nonce: String, body: ByteArray): ByteArray =
        listOf("agentsetu-device-v1", method, path, sha256(token.toByteArray(Charsets.US_ASCII)),
            nonce, sha256(body)).joinToString("\n").toByteArray(Charsets.US_ASCII)
}

internal interface HostDeviceSigner {
    fun publicKey(): String
    fun sign(message: ByteArray): String
}

/** App-specific, per-origin P-256 key. No private key or account token is exported.
 * Android Keystore may be software-backed; this is proof of possession, not hardware attestation.
 */
internal class AndroidHostDeviceSigner(origin: String) : HostDeviceSigner {
    private val alias = "agentsetu.host.device.v1." + HostProofProtocol.sha256(origin.toByteArray())
    private val encoder = Base64.getUrlEncoder().withoutPadding()

    private fun keys(): KeyStore = synchronized(lock) {
        KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
            if (!containsAlias(alias)) {
                KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").apply {
                    initialize(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                        .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                        .setDigests(KeyProperties.DIGEST_SHA256).build())
                    generateKeyPair()
                }
            }
            check(containsAlias(alias))
        }
    }

    override fun publicKey(): String = encoder.encodeToString(
        checkNotNull(keys().getCertificate(alias)).publicKey.encoded)

    override fun sign(message: ByteArray): String {
        val key = keys().getKey(alias, null) as? PrivateKey ?: error("Device key unavailable")
        val signature = Signature.getInstance("SHA256withECDSA")
        signature.initSign(key)
        signature.update(message)
        return encoder.encodeToString(signature.sign())
    }

    companion object { private val lock = Any() }
}

internal fun hostNonce(): String = HostProofProtocol.hex(ByteArray(16).also { SecureRandom().nextBytes(it) })
