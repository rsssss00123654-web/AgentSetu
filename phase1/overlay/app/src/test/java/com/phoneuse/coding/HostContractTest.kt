package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Test

class HostContractTest {
    private val scope = HostScope("fixture/repo","feat/fixture","fixture-model",false)
    private val job = HostJob("00000000-0000-0000-0000-000000000001",scope.repository,scope.branch,
        "a".repeat(40),"b".repeat(64),"READY_FOR_REVIEW",1,"fixture",listOf("src/a"),"c".repeat(64),0,0,"")
    @Test fun reviewReceiptMustMatchTrustedScopeAndEvidence() {
        HostStatus(scope,job).validate()
        assertThrows(IllegalArgumentException::class.java) { HostStatus(scope,job.copy(branch="feat/other")).validate() }
        assertThrows(IllegalArgumentException::class.java) { HostStatus(scope,job.copy(testExit=1)).validate() }
        assertThrows(IllegalArgumentException::class.java) { HostStatus(scope,job.copy(digest="")).validate() }
        assertThrows(IllegalArgumentException::class.java) { HostStatus(scope,job.copy(state="PUSHED")).validate() }
    }
    @Test fun onlyExplicitFeatureBranchIsValid() {
        assertThrows(IllegalArgumentException::class.java) { scope.copy(branch="main").validate() }
        assertThrows(IllegalArgumentException::class.java) { scope.copy(branch="feat/../main").validate() }
    }
    @Test fun hostUrlRejectsCleartextCredentialsAndPath() {
        val token = "x".repeat(43)
        assertThrows(IllegalArgumentException::class.java) { HostClient("http://example.invalid",token) }
        assertThrows(IllegalArgumentException::class.java) { HostClient("https://user@example.invalid",token) }
        assertThrows(IllegalArgumentException::class.java) { HostClient("https://example.invalid/path",token) }
        assertThrows(IllegalArgumentException::class.java) { HostClient("https://example.invalid","short") }
    }
}
