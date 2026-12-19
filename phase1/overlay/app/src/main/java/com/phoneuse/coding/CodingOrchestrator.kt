package com.phoneuse.coding

import java.util.UUID

/** Mock only: no shell, network, account, API, repository writes or real agent invocation. */
interface MockCodingBridge {
    fun submit(runId: String, task: Int, attempt: Int): TaskReceipt
    fun collect(receipt: TaskReceipt): TaskEvidence
}

class FakeCodingBridge : MockCodingBridge {
    override fun submit(runId: String, task: Int, attempt: Int) = TaskReceipt("$runId:$task:$attempt", task, attempt)
    override fun collect(receipt: TaskReceipt) = TaskEvidence(receipt.task, receipt.attempt, receipt.id, true, 1)
}

/** One explicit step at a time; budget and submit intent are durable before mock invocation. */
class CodingOrchestrator(
    private val store: WorkflowStore,
    private val bridge: MockCodingBridge = FakeCodingBridge(),
    private val planner: MockPlannerBridge = FakePlannerBridge(),
    private val reviewer: MockReviewerBridge = FakeReviewerBridge(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    fun snapshot() = store.load()
    fun history() = store.history()
    @Synchronized fun start(scope: ProjectScope) = store.create(scope, UUID.randomUUID().toString(), now())

    @Synchronized fun stepExpected(runId: String, version: Long): WorkflowSnapshot {
        return stepBound(runId, version)
    }

    @Synchronized fun step(): WorkflowSnapshot = stepBound(null, null)

    private fun stepBound(runId: String?, version: Long?): WorkflowSnapshot {
        val s = checkNotNull(store.load())
        if (runId != null) {
            check(s.runId == runId) { "Stale automatic step" }
            if (s.phase == WorkflowPhase.STOPPED) return s
            check(s.version == version) { "Stale automatic step" }
        }
        if (s.terminal || s.phase == WorkflowPhase.PAUSED) return s
        if (s.phase == WorkflowPhase.AWAITING_APPROVAL) {
            if (expired(s) || !checkNotNull(s.approval).matches(s, now())) return fail(s, "Approval expired")
            return s
        }
        if (s.phase == WorkflowPhase.SUBMITTING) return ambiguous(s)
        if (expired(s)) return fail(s, "Run deadline reached or clock changed")
        val charge = when (s.phase) {
            WorkflowPhase.READY -> if (s.proposal == null) 2 else 1
            WorkflowPhase.RUNNING, WorkflowPhase.REVIEWING -> 1
            else -> 0
        }
        if (s.operations + charge > s.scope.maxOperations) return fail(s, "Mock operation budget exhausted")
        // Charge before calling any bridge, including errors. No paid/provider usage is inferred.
        val charged = move(s, "Mock operation budget reserved", s.copy(operations = s.operations + charge))
        if (charged.terminal) return charged
        return when (charged.phase) {
            WorkflowPhase.READY -> {
                val p = try { charged.proposal ?: planner.plan(charged) }
                catch (_: Exception) { return fail(charged, "Mock plan unavailable") }
                if (!MockApprovalPolicy.permits(charged, p)) return fail(charged, "Mock plan rejected by scope or native risk policy")
                if (expired(charged)) return fail(charged, "Run deadline reached")
                val planned = charged.copy(proposal = p)
                if (charged.scope.requireMockApproval) {
                    val ticket = MockApprovalPolicy.issue(planned, now())
                    move(charged, "Waiting for one-time mock approval", planned.copy(
                        phase = WorkflowPhase.AWAITING_APPROVAL, approval = ticket))
                } else submit(charged, p)
            }
            WorkflowPhase.RUNNING -> {
                val receipt = checkNotNull(charged.receipt)
                val evidence = try { bridge.collect(receipt) }
                catch (_: Exception) { return pauseWith(charged, "Collection failed; explicit resume required") }
                if (expired(charged)) return fail(charged, "Run deadline reached during collection")
                if (!EvidenceValidator.matches(charged, evidence)) return pauseWith(charged, "Mock evidence did not match receipt")
                move(charged, "Mock evidence collected", charged.copy(phase = WorkflowPhase.REVIEWING, evidence = evidence))
            }
            WorkflowPhase.REVIEWING -> {
                val evidence = checkNotNull(charged.evidence)
                val decision = try { reviewer.review(charged, evidence) }
                catch (_: Exception) { return fail(charged, "Mock review unavailable") }
                if (decision.runId != charged.runId || decision.task != charged.task || decision.attempt != charged.attempt)
                    return fail(charged, "Mock review identity mismatch")
                if (expired(charged)) return fail(charged, "Run deadline reached")
                when (decision.verdict) {
                    ReviewVerdict.BLOCKED -> fail(charged, "Mock reviewer blocked task")
                    ReviewVerdict.ACCEPT_TASK -> {
                        if (!EvidenceValidator.accepted(charged, evidence)) return fail(charged, "Mock acceptance missing passing test evidence")
                        val count = charged.accepted + 1
                        val next = charged.copy(accepted = count, checkpoints = charged.checkpoints + evidence)
                        if (count == charged.scope.maxTasks) move(charged, "Mock run completed", next.copy(phase = WorkflowPhase.COMPLETED))
                        else move(charged, "Mock task accepted", next.copy(phase = WorkflowPhase.READY, task = charged.task + 1,
                            attempt = 1, receipt = null, evidence = null, proposal = null))
                    }
                    ReviewVerdict.REQUEST_CHANGES -> {
                        if (charged.attempt >= charged.scope.maxAttempts) fail(charged, "Attempt limit reached")
                        else move(charged, "Mock correction requested", charged.copy(phase = WorkflowPhase.READY,
                            attempt = charged.attempt + 1, receipt = null, evidence = null))
                    }
                }
            }
            else -> charged
        }
    }

    private fun submit(s: WorkflowSnapshot, p: TaskProposal): WorkflowSnapshot {
        val intent = move(s, "Mock submit intent recorded", s.copy(
            phase = WorkflowPhase.SUBMITTING, proposal = p, approval = null))
        if (intent.terminal) return intent
        // Stop may be requested while a mock bridge is already in flight. Its result cannot overwrite STOP.
        val current = checkNotNull(store.load())
        if (current.runId != intent.runId || current.terminal) return current
        check(current.version == intent.version)
        val receipt = try { bridge.submit(intent.runId, intent.task, intent.attempt) }
        catch (_: Exception) { return ambiguous(intent) }
        if (receipt.task != intent.task || receipt.attempt != intent.attempt ||
            receipt.id != "${intent.runId}:${intent.task}:${intent.attempt}") return ambiguous(intent)
        if (expired(intent)) return fail(intent, "Run deadline reached during submit")
        return move(intent, "Mock receipt stored", intent.copy(phase = WorkflowPhase.RUNNING, receipt = receipt))
    }

    @Synchronized fun approve(runId: String, version: Long, ticketId: String): WorkflowSnapshot {
        val s = checkNotNull(store.load())
        check(s.runId == runId && s.version == version && s.phase == WorkflowPhase.AWAITING_APPROVAL) { "Stale approval" }
        val ticket = checkNotNull(s.approval)
        check(ticket.id == ticketId) { "Wrong approval ticket" }
        if (expired(s) || !ticket.matches(s, now())) return fail(s, "Approval expired")
        val p = checkNotNull(s.proposal)
        if (!MockApprovalPolicy.permits(s, p)) return fail(s, "Approval scope changed")
        // The durable intent clears the ticket before the one permitted mock submission.
        return submit(s, p)
    }

    @Synchronized fun deny(runId: String, version: Long, ticketId: String): WorkflowSnapshot {
        val s = checkNotNull(store.load())
        check(s.runId == runId && s.version == version && s.phase == WorkflowPhase.AWAITING_APPROVAL &&
            s.approval?.id == ticketId) { "Stale approval" }
        return fail(s, "Mock approval denied")
    }

    @Synchronized fun pause(): WorkflowSnapshot {
        val s = checkNotNull(store.load())
        if (s.terminal || s.phase == WorkflowPhase.PAUSED) return s
        return if (s.phase == WorkflowPhase.SUBMITTING) ambiguous(s) else pauseWith(s, "Paused by user")
    }

    @Synchronized fun resume(): WorkflowSnapshot {
        val s = checkNotNull(store.load())
        check(s.phase == WorkflowPhase.PAUSED && s.resumePhase != null) { "Unknown submission requires reconciliation; cannot auto-resume" }
        if (expired(s)) return fail(s, "Run deadline reached or clock changed")
        return move(s, "Resumed by user", s.copy(phase = s.resumePhase, resumePhase = null, reason = ""))
    }

    fun stop(runId: String = checkNotNull(store.load()).runId): WorkflowSnapshot = store.stopCurrent(runId)

    @Synchronized fun recover(): WorkflowSnapshot? {
        val s = store.load() ?: return null
        return when (s.phase) {
            WorkflowPhase.SUBMITTING -> ambiguous(s)
            WorkflowPhase.READY, WorkflowPhase.AWAITING_APPROVAL, WorkflowPhase.RUNNING, WorkflowPhase.REVIEWING -> pauseWith(s, "Restored after restart; resume explicitly")
            else -> s
        }
    }

    private fun expired(s: WorkflowSnapshot): Boolean {
        val current = now()
        return current < s.startedAtMillis || current - s.startedAtMillis >= s.scope.maxMinutes * 60_000L
    }

    private fun fail(s: WorkflowSnapshot, reason: String) =
        move(s, reason, s.copy(phase = WorkflowPhase.FAILED, resumePhase = null, approval = null, reason = reason))

    private fun ambiguous(s: WorkflowSnapshot) =
        move(s, "Submission outcome unknown; blocked", s.copy(phase = WorkflowPhase.PAUSED, resumePhase = null, approval = null, reason = "Unknown submission; no automatic retry"))

    private fun pauseWith(s: WorkflowSnapshot, reason: String) =
        move(s, reason, s.copy(phase = WorkflowPhase.PAUSED, resumePhase = if (s.phase == WorkflowPhase.AWAITING_APPROVAL) WorkflowPhase.READY else s.phase, approval = null, reason = reason))

    private fun move(s: WorkflowSnapshot, event: String, next: WorkflowSnapshot): WorkflowSnapshot =
        try { store.transition(s, event, next) }
        catch (e: IllegalStateException) {
            val latest = store.load()
            if (latest?.runId == s.runId && latest.phase == WorkflowPhase.STOPPED) latest else throw e
        }
}
