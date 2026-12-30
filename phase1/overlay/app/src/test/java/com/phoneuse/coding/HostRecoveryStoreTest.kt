package com.phoneuse.coding

import com.phoneuse.security.SecretBox
import org.junit.Assert.*
import org.junit.Test

class HostRecoveryStoreTest {
    private val origin = "https://host.example/"
    private val scope = HostScope("owner/repo", "feat/test", "fixture", false)
    private val receipt = HostRecoveryReceipt(origin, scope, "12345678-1234-1234-1234-123456789012")

    @Test fun storesOnlyValidatedRecoverableMetadataAndAllowsClearing() {
        var sealedContent = ""
        var stored: String? = null
        val box = object : SecretBox {
            override fun seal(plain: String): String = "ciphertext-fixture".also { sealedContent = plain }
            override fun open(sealed: String): String? = sealedContent.takeIf { sealed == "ciphertext-fixture" }
        }
        val store = HostRecoveryStore(box, { stored }, { stored = it; true })
        store.save(receipt)
        assertEquals("ciphertext-fixture", stored)
        assertEquals(receipt, store.load())
        assertFalse(sealedContent.contains("token", ignoreCase = true))
        assertThrows(IllegalArgumentException::class.java) { store.save(receipt.copy(origin = "http://host.example/")) }
        assertEquals(receipt, store.load())
        store.save(null)
        assertNull(store.load())
    }

    @Test fun savedOriginCannotSilentlyChangeScope() {
        assertTrue(receipt.matchesScope(origin, scope))
        assertFalse(receipt.matchesScope(origin, scope.copy(repository = "owner/other")))
        assertTrue(receipt.matchesScope("https://other.example/", scope))
    }
}
