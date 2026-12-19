package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Test

class ProviderBackupTest {
    private val pass = "fixture-password-123".toCharArray()
    private val profile = ProviderProfile("fixture", ProviderKind.FREEMODEL, "fixture-model")
    private val cfg = ProviderSettings(profiles = listOf(profile), keys = mapOf(profile.id to "synthetic-fixture"),
        planner = ProviderRoute(profileIds = listOf(profile.id)), maxCalls = 3)

    @Test fun defaultExportExcludesKeysAndKeepsRoutes() {
        val bytes = ProviderBackup.encode(cfg, pass)
        assertEquals(cfg.copy(keys = emptyMap()), ProviderBackup.decode(bytes, pass))
    }
    @Test fun optionalKeysEncryptedAndRoundTrip() {
        val one = ProviderBackup.encode(cfg, pass, true)
        val two = ProviderBackup.encode(cfg, pass, true)
        assertFalse(one.contentEquals(two))
        assertFalse(one.toString(Charsets.UTF_8).contains("synthetic-fixture"))
        assertEquals(cfg, ProviderBackup.decode(one, pass))
    }
    @Test fun incorrectPasswordAndTamperingReject() {
        val bytes = ProviderBackup.encode(cfg, pass, true)
        assertThrows(Exception::class.java) { ProviderBackup.decode(bytes, "wrong-password-000".toCharArray()) }
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        assertThrows(Exception::class.java) { ProviderBackup.decode(bytes, pass) }
    }
    @Test fun badHeaderShortPasswordOversizeReject() {
        assertThrows(IllegalArgumentException::class.java) { ProviderBackup.encode(cfg, "short".toCharArray()) }
        assertThrows(IllegalArgumentException::class.java) { ProviderBackup.decode(ByteArray(ProviderBackup.MAX_BYTES + 1), pass) }
        assertThrows(IllegalArgumentException::class.java) { ProviderBackup.decode(ByteArray(64), pass) }
    }
}
