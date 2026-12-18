package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CodingOrchestratorTest {
    @get:Rule val temp = TemporaryFolder()
    private val scope = ProjectScope("owner/repo", "feature/test", "Synthetic goal", maxAttempts = 2)
    @Test fun twoTasksCompleteWithDurableEvidence() {
        val store = WorkflowStore(temp.newFolder())
        val c = CodingOrchestrator(store)
        c.start(scope)
        repeat(6) { c.step() }
        val s = store.load()!!
        assertEquals(WorkflowPhase.COMPLETED, s.phase)
        assertEquals(2, s.accepted)
        assertEquals(15, s.events.size)
        assertEquals(8, s.operations)
        assertEquals(2, s.checkpoints.size)
    }
    @Test fun pauseResumeAndStop() {
        val c = CodingOrchestrator(WorkflowStore(temp.newFolder()))
        c.start(scope)
        c.step()
        assertEquals(WorkflowPhase.PAUSED, c.pause().phase)
        assertEquals(WorkflowPhase.PAUSED, c.step().phase)
        assertEquals(WorkflowPhase.RUNNING, c.resume().phase)
        assertEquals(WorkflowPhase.STOPPED, c.stop().phase)
        assertEquals(WorkflowPhase.STOPPED, c.step().phase)
    }
    @Test fun interruptedSubmissionCannotRepeat() {
        val store = WorkflowStore(temp.newFolder())
        val s = store.create(scope, "r")
        store.transition(s, "intent", s.copy(phase = WorkflowPhase.SUBMITTING))
        val c = CodingOrchestrator(store)
        assertEquals(WorkflowPhase.PAUSED, c.recover()!!.phase)
        assertNull(c.snapshot()!!.resumePhase)
        assertThrows(IllegalStateException::class.java) { c.resume() }
        assertEquals(WorkflowPhase.PAUSED, c.step().phase)
    }
    @Test fun staleTransitionRejected() {
        val store = WorkflowStore(temp.newFolder())
        val s = store.create(scope, "r")
        store.transition(s, "intent", s.copy(phase = WorkflowPhase.SUBMITTING))
        assertThrows(IllegalStateException::class.java) { store.transition(s, "duplicate", s) }
    }
    @Test fun failedEvidenceRequestsCorrectionThenStopsAtLimit() {
        val bridge = object : MockCodingBridge {
            override fun submit(runId: String, task: Int, attempt: Int) = TaskReceipt("$runId:$task:$attempt", task, attempt)
            override fun collect(receipt: TaskReceipt) = TaskEvidence(receipt.task, receipt.attempt, receipt.id, false, 1)
        }
        val c = CodingOrchestrator(WorkflowStore(temp.newFolder()), bridge)
        c.start(scope)
        repeat(3) { c.step() }
        assertEquals(2, c.snapshot()!!.attempt)
        repeat(3) { c.step() }
        assertEquals(WorkflowPhase.FAILED, c.snapshot()!!.phase)
    }
    @Test fun activeWorkflowCannotBeReplaced() {
        val c = CodingOrchestrator(WorkflowStore(temp.newFolder()))
        c.start(scope)
        assertThrows(IllegalStateException::class.java) { c.start(scope) }
    }
    @Test fun invalidScopeRejected() {
        val c = CodingOrchestrator(WorkflowStore(temp.newFolder()))
        assertThrows(IllegalArgumentException::class.java) { c.start(scope.copy(branch = "../main")) }
    }
    @Test fun corruptedStoreFailsClosed() {
        val dir = temp.newFolder()
        val store = WorkflowStore(dir)
        val file = java.io.File(dir, "workflow.json")
        file.writeText("not JSON")
        assertThrows(Exception::class.java) { store.create(scope, "r") }
        assertEquals("not JSON", file.readText())
    }
    @Test fun acceptedReceiptMismatchBlocksWithoutRetry() {
        var sends = 0
        val bridge = object : MockCodingBridge {
            override fun submit(runId: String, task: Int, attempt: Int): TaskReceipt {
                sends++
                return TaskReceipt("wrong", task, attempt)
            }
            override fun collect(receipt: TaskReceipt) = error("must not collect")
        }
        val c = CodingOrchestrator(WorkflowStore(temp.newFolder()), bridge)
        c.start(scope)
        assertEquals(WorkflowPhase.PAUSED, c.step().phase)
        assertNull(c.snapshot()!!.resumePhase)
        assertEquals(WorkflowPhase.PAUSED, c.step().phase)
        assertEquals(1, sends)
    }
}
