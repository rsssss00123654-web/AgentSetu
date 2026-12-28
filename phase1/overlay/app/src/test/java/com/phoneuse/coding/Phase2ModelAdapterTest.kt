package com.phoneuse.coding

import com.phoneuse.app.AuthMode
import com.phoneuse.app.ModelBackend
import com.phoneuse.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.*
import org.junit.Test

class Phase2ModelAdapterTest {
    private val project = ProjectScope("owner/repo", "feature/test", "Synthetic goal")
    private val snapshot = WorkflowSnapshot(runId = "r", version = 0, scope = project)
    private val proposal = TaskProposal("r", 1, "owner/repo", "feature/test", "Edit fixture", "Test passes", "Fixture test")
    private val receipt = TaskReceipt("r:1:1", 1, 1)
    private val evidence = TaskEvidence(1, 1, receipt.id, true, 1)
    private val reviewing = snapshot.copy(phase = WorkflowPhase.REVIEWING, proposal = proposal, receipt = receipt, evidence = evidence)
    private val planText = """{"runId":"r","task":1,"repository":"owner/repo","branch":"feature/test","objective":"Edit fixture","acceptance":"Test passes","testPlan":"Fixture test"}"""
    private fun adapter(response: String?, calls: List<InputItem.FunctionCall> = emptyList()): Phase2ModelAdapter =
        Phase2ModelAdapter(object : ModelClient {
            override suspend fun next(instructions: String, input: List<InputItem>, tools: List<ToolSpec>,
                                      onTextDelta: (String) -> Unit): ModelTurn {
                assertTrue(tools.isEmpty())
                assertEquals(1, input.size)
                return ModelTurn(response, calls, Usage(10, 5))
            }
        })

    @Test fun structuredPlanAndUsage() = runBlocking {
        val result = adapter(planText).plan(snapshot)
        assertEquals(proposal, result.value)
        assertEquals(10, result.usage?.inputTokens)
    }
    @Test fun wrongBranchRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { adapter(planText.replace("feature/test", "main")).plan(snapshot) }
        }
    }
    @Test fun invalidJsonRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { adapter("not JSON").plan(snapshot) }
        }
    }
    @Test fun unexpectedToolsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { adapter(planText, listOf(InputItem.FunctionCall("id", "shell", "{}"))).plan(snapshot) }
        }
    }
    @Test fun reportedResultCannotCreateRealAcceptance() = runBlocking {
        val result = adapter("""{"runId":"r","task":1,"attempt":1,"verdict":"ACCEPT_TASK"}""").reviewReported(reviewing, evidence)
        assertEquals(ReviewVerdict.BLOCKED, result.value.verdict)
    }
    @Test fun correctionRemainsAdvisory() = runBlocking {
        val result = adapter("""{"runId":"r","task":1,"attempt":1,"verdict":"REQUEST_CHANGES"}""").reviewReported(reviewing, evidence)
        assertEquals(ReviewVerdict.REQUEST_CHANGES, result.value.verdict)
    }
    @Test fun wrongReviewAttemptRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                adapter("""{"runId":"r","task":1,"attempt":2,"verdict":"ACCEPT_TASK"}""").reviewReported(reviewing, evidence)
            }
        }
    }
    @Test fun ownDeadlineIsUnknownNotSilentCancellation() {
        val slow = Phase2ModelAdapter(object : ModelClient {
            override suspend fun next(instructions: String, input: List<InputItem>, tools: List<ToolSpec>,
                                      onTextDelta: (String) -> Unit): ModelTurn {
                delay(1_000)
                return ModelTurn("late", emptyList(), Usage(1, 1))
            }
        }, timeoutMs = 10)
        assertThrows(ProviderRequestTimedOut::class.java) {
            runBlocking { slow.chat("Fixture", emptyList()) }
        }
    }

    @Test fun externalCancellationStillPropagates() {
        val cancelled = Phase2ModelAdapter(object : ModelClient {
            override suspend fun next(instructions: String, input: List<InputItem>, tools: List<ToolSpec>,
                                      onTextDelta: (String) -> Unit): ModelTurn {
                throw CancellationException("fixture")
            }
        })
        assertThrows(CancellationException::class.java) {
            runBlocking { cancelled.chat("Fixture", emptyList()) }
        }
    }

    @Test fun liveGateAndPaidFallbackDenied() {
        val backend = ModelBackend.Claude("synthetic-not-a-key")
        val options = ModelOptions("synthetic-model", false, "low")
        assertThrows(IllegalStateException::class.java) {
            Phase2ModelAdapter.prepareAuthorizedPlanBackend(backend, options, OkHttpClient())
        }
        assertThrows(IllegalArgumentException::class.java) {
            Phase2ModelAdapter.prepareAuthorizedPlanBackend(backend, options, OkHttpClient(), true)
        }
    }
}
