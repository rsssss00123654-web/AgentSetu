package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Test

class AppStorageEvidenceTest {
    @Test fun reportsIndependentNonNegativeAndroidCounters() {
        val evidence = AppStorageEvidence(500L, 100L, 20L)
        assertEquals(500L, evidence.appBytes)
        assertEquals(100L, evidence.dataBytes)
        assertEquals(20L, evidence.cacheBytes)
        assertThrows(IllegalArgumentException::class.java) { AppStorageEvidence(1, -1, 0) }
    }
}
