package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class HostContractTest {
    @Test fun privatePromptRequiresApprovalAndAValidDestination() {
        val chat = "https://chatgpt.com/c/conversation-id"
        assertTrue(projectPromptShareAllowed(true, chat, busy = false, uncertain = false))
        assertFalse(projectPromptShareAllowed(false, chat, busy = false, uncertain = false))
        assertFalse(projectPromptShareAllowed(true, chat, busy = true, uncertain = false))
        assertFalse(projectPromptShareAllowed(true, chat, busy = false, uncertain = true))
        assertFalse(projectPromptShareAllowed(true, "https://chatgpt.com.example.org/c/id", busy = false, uncertain = false))
    }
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
    @Test fun automaticCompletionRequiresBoundedCheckpointsAndMatchingDigest() {
        val checkpoint = HostCheckpoint(1, "f".repeat(64), job.digest, 2)
        val complete = job.copy(automatic=true, loopPhase="COMPLETE", taskNumber=2,
            maxTasks=3, modelCalls=7, checkpoints=listOf(checkpoint))
        HostStatus(scope,complete).validate()
        assertThrows(IllegalArgumentException::class.java) { HostStatus(scope,complete.copy(modelCalls=18)).validate() }
        assertThrows(IllegalArgumentException::class.java) { HostStatus(scope,complete.copy(checkpoints=emptyList())).validate() }
        assertThrows(IllegalArgumentException::class.java) { HostStatus(scope,complete.copy(checkpoints=listOf(checkpoint.copy(digest="a".repeat(64))))).validate() }
        assertThrows(IllegalArgumentException::class.java) { HostStatus(scope,complete.copy(loopPhase="REVIEWER")).validate() }
        assertThrows(IllegalArgumentException::class.java) { HostStatus(scope,complete.copy(checkpoints=listOf(checkpoint.copy(task=2)))).validate() }
    }
    @Test fun completionRejectsUnaccountedOrOverBudgetUsage() {
        val checkpoint = HostCheckpoint(1, "f".repeat(64), job.digest, 1)
        val complete = job.copy(automatic=true,loopPhase="COMPLETE",taskNumber=2,maxTasks=3,
            modelCalls=5,checkpoints=listOf(checkpoint),tokenBudget=100,inputTokens=40,outputTokens=20)
        HostStatus(scope,complete).validate()
        assertThrows(IllegalArgumentException::class.java) { HostStatus(scope,complete.copy(usageUnknown=true)).validate() }
        assertThrows(IllegalArgumentException::class.java) { HostStatus(scope,complete.copy(outputTokens=70)).validate() }
        assertThrows(IllegalArgumentException::class.java) { HostStatus(scope,complete.copy(paused=true)).validate() }
        assertThrows(IllegalArgumentException::class.java) { HostStatus(scope,complete.copy(estimatedBudgetMicros=10,estimatedMicros=11)).validate() }
    }
    @Test fun contextReceiptRequiresExactApprovedContextAndHostRoute() {
        val context = "Owner context: fixture instructions"
        val digest = HostProofProtocol.sha256(context.toByteArray(Charsets.UTF_8))
        val running = job.copy(automatic=true, plannerMode="HOST", maxTasks=3, loopPhase="PRECHECK",
            state="RUNNING", projectContextSha256=digest)
        val payload = buildJsonObject { put("id", running.id); put("projectContext", context); put("projectContextApproved", true) }
        HostStatus(scope, running).validate().validateRequestReceipt("auto", payload)
        assertThrows(IllegalArgumentException::class.java) {
            HostStatus(scope, running.copy(projectContextSha256="f".repeat(64))).validateRequestReceipt("auto", payload)
        }
        assertThrows(IllegalArgumentException::class.java) {
            HostStatus(scope, running.copy(plannerMode="PROJECT_RELAY")).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            HostStatus(scope, running.copy(id="00000000-0000-0000-0000-000000000002")).validateRequestReceipt("auto", payload)
        }
    }
    @Test fun onlyExactChatGptConversationOriginsAccepted() {
        assertTrue(validProjectConversation("https://chatgpt.com/g/g-p-fixture/c/conversation-id"))
        assertTrue(validProjectConversation("https://chatgpt.com/c/conversation-id"))
        assertFalse(validProjectConversation("https://chatgpt.com.evil.invalid/c/conversation-id"))
        assertFalse(validProjectConversation("https://evil.invalid@chatgpt.com/c/conversation-id"))
        assertFalse(validProjectConversation("https://chatgpt.com/c/conversation-id?other=1"))
        assertFalse(validProjectConversation("https://chatgpt.com/g/g-p-fixture"))
    }
    @Test fun onlyExplicitFeatureBranchIsValid() {
        assertThrows(IllegalArgumentException::class.java) { scope.copy(branch="main").validate() }
        assertThrows(IllegalArgumentException::class.java) { scope.copy(branch="feat/../main").validate() }
    }
    @Test fun approvedPathsRejectReservedOrUnexpectedWrites() {
        assertTrue(HostPathPolicy.validRoots(listOf("app", "README.md")))
        assertFalse(HostPathPolicy.validRoots(listOf(".github")))
        assertFalse(HostPathPolicy.contains("app/.env.local", listOf("app")))
        assertFalse(HostPathPolicy.contains("app2/file.kt", listOf("app")))
        assertTrue(HostPathPolicy.contains("app/file.kt", listOf("app")))
    }

    @Test fun hostSessionRejectsInvalidTokenAndTtl() {
        val scope = HostScope("owner/repo", "feat/test", "model", false)
        assertEquals(scope, HostSession("a".repeat(43), 900, scope).validate().scope)
        assertThrows(IllegalArgumentException::class.java) { HostSession("bad", 900, scope).validate() }
        assertThrows(IllegalArgumentException::class.java) { HostSession("a".repeat(43), 0, scope).validate() }
        assertThrows(IllegalArgumentException::class.java) { HostSession("a".repeat(43), 3601, scope).validate() }
    }

    @Test fun deviceProofCanonicalVectorMatchesPythonHost() {
        val expected = listOf("agentsetu-device-v1", "POST", "/v1/status",
            "66d34fba71f8f450f7e45598853e53bfc23bbd129027cbb131a2f4ffd7878cd0",
            "0".repeat(32), "44136fa355b3678a1146ad16f7e8649e94fb4fc21fe77e8310c060f61caaff8a").joinToString("\n")
        assertEquals(expected, HostProofProtocol.canonical("POST", "/v1/status", "a".repeat(43),
            "0".repeat(32), "{}".toByteArray()).toString(Charsets.US_ASCII))
    }

    @Test fun hostUrlRejectsCleartextCredentialsAndPath() {
        val token = "x".repeat(43)
        assertThrows(IllegalArgumentException::class.java) { HostClient("http://example.invalid",token) }
        assertThrows(IllegalArgumentException::class.java) { HostClient("https://user@example.invalid",token) }
        assertThrows(IllegalArgumentException::class.java) { HostClient("https://example.invalid/path",token) }
        assertThrows(IllegalArgumentException::class.java) { HostClient("https://example.invalid","short") }
    }
}

