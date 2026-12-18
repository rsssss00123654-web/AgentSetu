package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlinx.coroutines.runBlocking

class OfflinePolicyTest {
    @get:Rule val temp = TemporaryFolder()
    private val scope = ProjectScope("owner/repo", "feature/test", "Goal")
    private fun store() = WorkflowStore(temp.newFolder())

    @Test fun allExternalActionsDeniedEvenWithMatchingScope() {
        for (action in listOf(CodingAction.NETWORK, CodingAction.SHELL, CodingAction.PUSH, CodingAction.MERGE, CodingAction.UNKNOWN))
            assertFalse(CodingApprovalPolicy.allows(scope, scope.repository, scope.branch, action))
        assertFalse(CodingApprovalPolicy.allows(scope, "wrong/repo", scope.branch, CodingAction.PLAN))
        assertFalse(CodingApprovalPolicy.allows(scope, scope.repository, "main", CodingAction.SIMULATE_SUBMIT))
    }
    @Test fun wrongPlannerScopeBlocksBeforeSubmit() {
        val planner = object : MockPlannerBridge {
            override fun plan(s: WorkflowSnapshot) = FakePlannerBridge().plan(s).copy(branch = "wrong")
        }
        val c = CodingOrchestrator(store(), planner = planner)
        c.start(scope)
        assertEquals(WorkflowPhase.FAILED, c.step().phase)
        assertNull(c.snapshot()!!.receipt)
    }
    @Test fun fakeAcceptanceWithoutTestsIsRejected() {
        val bridge = object : MockCodingBridge by FakeCodingBridge() {
            override fun collect(receipt: TaskReceipt) = TaskEvidence(receipt.task, receipt.attempt, receipt.id, true, 0)
        }
        val reviewer = object : MockReviewerBridge {
            override fun review(s: WorkflowSnapshot, evidence: TaskEvidence) = ReviewDecision(s.runId, s.task, s.attempt, ReviewVerdict.ACCEPT_TASK)
        }
        val c = CodingOrchestrator(store(), bridge, reviewer = reviewer)
        c.start(scope)
        repeat(3) { c.step() }
        assertEquals(WorkflowPhase.FAILED, c.snapshot()!!.phase)
        assertEquals(0, c.snapshot()!!.accepted)
    }
    @Test fun wrongReviewIdentityRejected() {
        val reviewer = object : MockReviewerBridge {
            override fun review(s: WorkflowSnapshot, evidence: TaskEvidence) = ReviewDecision("wrong", s.task, s.attempt, ReviewVerdict.ACCEPT_TASK)
        }
        val c = CodingOrchestrator(store(), reviewer = reviewer)
        c.start(scope)
        repeat(3) { c.step() }
        assertEquals(WorkflowPhase.FAILED, c.snapshot()!!.phase)
    }
    @Test fun budgetExhaustsBeforeBridgeCall() {
        val c = CodingOrchestrator(store())
        c.start(scope.copy(maxOperations = 1))
        val s = c.step()
        assertEquals(WorkflowPhase.FAILED, s.phase)
        assertEquals(0, s.operations)
        assertNull(s.receipt)
    }
    @Test fun deadlineCannotBeExtendedByRestart() {
        var time = 1000L
        val store = store()
        val c = CodingOrchestrator(store, now = { time })
        c.start(scope.copy(maxMinutes = 1))
        c.step()
        time += 60_000
        val restored = CodingOrchestrator(store, now = { time })
        restored.recover()
        assertEquals(WorkflowPhase.FAILED, restored.resume().phase)
    }
    @Test fun mismatchedEvidencePausesWithoutCheckpoint() {
        val bridge = object : MockCodingBridge by FakeCodingBridge() {
            override fun collect(receipt: TaskReceipt) = TaskEvidence(receipt.task, receipt.attempt, "wrong", true, 1)
        }
        val c = CodingOrchestrator(store(), bridge)
        c.start(scope)
        c.step()
        assertEquals(WorkflowPhase.PAUSED, c.step().phase)
        assertTrue(c.snapshot()!!.checkpoints.isEmpty())
    }
    @Test fun correctionUsesSameProposalAndNewReceipt() {
        val bridge = object : MockCodingBridge by FakeCodingBridge() {
            override fun collect(receipt: TaskReceipt) = TaskEvidence(receipt.task, receipt.attempt, receipt.id, receipt.attempt > 1, 1)
        }
        val c = CodingOrchestrator(store(), bridge)
        c.start(scope.copy(maxTasks = 1))
        val first = c.step()
        c.step()
        c.step()
        val second = c.step()
        assertEquals(first.proposal, second.proposal)
        assertNotEquals(first.receipt, second.receipt)
        c.step()
        assertEquals(WorkflowPhase.COMPLETED, c.step().phase)
    }
    @Test fun coroutineControllerRunsOfflineFlow() = runBlocking {
        val c = CoroutineWorkflowController(CodingOrchestrator(store()))
        c.start(scope.copy(maxTasks = 1))
        repeat(3) { c.step() }
        assertEquals(WorkflowPhase.COMPLETED, c.step().phase)
    }
}
