package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class Phase3SafetyTest {
    @get:Rule val temp = TemporaryFolder()
    private val scope = ProjectScope("owner/repo", "feature/test", "Goal", requireMockApproval = true)
    private fun store() = WorkflowStore(temp.newFolder())

    @Test fun mockApprovalConsumesOnceBeforeSending() {
        val sends = AtomicInteger()
        val bridge = object : MockCodingBridge by FakeCodingBridge() {
            override fun submit(runId: String, task: Int, attempt: Int): TaskReceipt {
                sends.incrementAndGet()
                return FakeCodingBridge().submit(runId, task, attempt)
            }
        }
        val c = CodingOrchestrator(store(), bridge)
        c.start(scope)
        val waiting = c.step()
        assertEquals(WorkflowPhase.AWAITING_APPROVAL, waiting.phase)
        assertEquals(0, sends.get())
        assertEquals(waiting, c.step())
        val running = c.approve(waiting.runId, waiting.version, waiting.approval!!.id)
        assertEquals(WorkflowPhase.RUNNING, running.phase)
        assertNull(running.approval)
        assertThrows(IllegalStateException::class.java) {
            c.approve(waiting.runId, waiting.version, waiting.approval!!.id)
        }
        assertEquals(1, sends.get())
    }

    @Test fun deniedApprovalNeverSubmits() {
        val c = CodingOrchestrator(store())
        c.start(scope)
        val s = c.step()
        assertEquals(WorkflowPhase.FAILED, c.deny(s.runId, s.version, s.approval!!.id).phase)
        assertNull(c.snapshot()!!.receipt)
    }

    @Test fun wrongTicketOrRunRejected() {
        val c = CodingOrchestrator(store())
        c.start(scope)
        val s = c.step()
        assertThrows(IllegalStateException::class.java) { c.approve("other", s.version, s.approval!!.id) }
        assertThrows(IllegalStateException::class.java) { c.approve(s.runId, s.version, "wrong") }
        assertThrows(IllegalStateException::class.java) { c.approve(s.runId, s.version-1, s.approval!!.id) }
        assertEquals(WorkflowPhase.AWAITING_APPROVAL, c.snapshot()!!.phase)
    }

    @Test fun expiryAndClockRollbackBlockApproval() {
        for (delta in listOf(MockApprovalTicket.TTL_MS, -1L)) {
            var time = 10_000L
            val c = CodingOrchestrator(store(), now = { time })
            c.start(scope)
            val s = c.step()
            time += delta
            assertEquals(WorkflowPhase.FAILED, c.approve(s.runId, s.version, s.approval!!.id).phase)
        }
    }

    @Test fun approvalInvalidatedAfterRestart() {
        val st = store()
        val c = CodingOrchestrator(st)
        c.start(scope)
        val s = c.step()
        val restored = CodingOrchestrator(st)
        val recovered = restored.recover()!!
        assertEquals(WorkflowPhase.PAUSED, recovered.phase)
        assertNull(recovered.approval)
        restored.resume()
        val fresh = restored.step()
        assertNotEquals(s.approval!!.id, fresh.approval!!.id)
        assertThrows(IllegalStateException::class.java) { restored.approve(s.runId, s.version, s.approval!!.id) }
    }

    @Test fun fingerprintChangesWithTaskContent() {
        val c = CodingOrchestrator(store())
        c.start(scope)
        val s = c.step()
        val edited = s.copy(proposal = s.proposal!!.copy(objective = "Changed objective"))
        assertFalse(s.approval!!.validBinding(edited))
        assertThrows(IllegalArgumentException::class.java) { edited.validate() }
    }

    @Test fun nativeRiskSignalBlocksEvenWithoutManualApproval() {
        val planner = object : MockPlannerBridge {
            override fun plan(s: WorkflowSnapshot) = FakePlannerBridge().plan(s).copy(objective = "Delete all data")
        }
        val c = CodingOrchestrator(store(), planner = planner)
        c.start(scope.copy(requireMockApproval = false))
        assertEquals(WorkflowPhase.FAILED, c.step().phase)
        assertNull(c.snapshot()!!.receipt)
    }

    @Test fun stopWhileMockSubmitInFlightDiscardsLateReceipt() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val bridge = object : MockCodingBridge by FakeCodingBridge() {
            override fun submit(runId: String, task: Int, attempt: Int): TaskReceipt {
                entered.countDown()
                check(release.await(5, TimeUnit.SECONDS))
                return FakeCodingBridge().submit(runId, task, attempt)
            }
        }
        val st = store()
        val c = CodingOrchestrator(st, bridge)
        val s = c.start(scope.copy(requireMockApproval = false))
        val pool = Executors.newFixedThreadPool(2)
        try {
            val pending = pool.submit<WorkflowSnapshot> { c.step() }
            assertTrue(entered.await(3, TimeUnit.SECONDS))
            val stopped = pool.submit<WorkflowSnapshot> { c.stop(s.runId) }.get(2, TimeUnit.SECONDS)
            assertEquals(WorkflowPhase.STOPPED, stopped.phase)
            release.countDown()
            assertEquals(WorkflowPhase.STOPPED, pending.get(3, TimeUnit.SECONDS).phase)
            assertNull(st.load()!!.receipt)
        } finally {
            release.countDown()
            pool.shutdownNow()
        }
    }

    @Test fun staleStopCannotStopNextRun() {
        val c = CodingOrchestrator(store())
        val first = c.start(scope)
        c.stop(first.runId)
        val second = c.start(scope)
        assertThrows(IllegalStateException::class.java) { c.stop(first.runId) }
        assertEquals(second, c.snapshot())
    }

    @Test fun deadlineCheckedAfterCollection() {
        var time = 1000L
        val bridge = object : MockCodingBridge by FakeCodingBridge() {
            override fun collect(receipt: TaskReceipt): TaskEvidence {
                time += 60_000
                return FakeCodingBridge().collect(receipt)
            }
        }
        val c = CodingOrchestrator(store(), bridge, now = { time })
        c.start(scope.copy(requireMockApproval = false, maxMinutes = 1))
        c.step()
        assertEquals(WorkflowPhase.FAILED, c.step().phase)
        assertNull(c.snapshot()!!.evidence)
    }

    @Test fun historyDoesNotEchoUntrustedContent() {
        val s = WorkflowSnapshot(runId = "r", version = 0, scope = scope,
            events = listOf("Mock receipt stored", "secret token synthetic-123"))
        assertEquals(listOf("Mock receipt stored", "[redacted]"), SafeHistory.events(s))
    }
}
