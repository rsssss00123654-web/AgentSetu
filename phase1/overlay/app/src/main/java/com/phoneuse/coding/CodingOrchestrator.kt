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

/** One explicit step at a time; persistent submit intent precedes invocation. */
class CodingOrchestrator(private val store: WorkflowStore, private val bridge: MockCodingBridge = FakeCodingBridge()) {
    fun snapshot() = store.load()
    fun start(scope: ProjectScope) = store.create(scope, UUID.randomUUID().toString())

    fun step(): WorkflowSnapshot {
        val s = checkNotNull(store.load())
        return when (s.phase) {
            WorkflowPhase.READY -> {
                val intent = move(s, "Mock submit intent recorded", s.copy(phase = WorkflowPhase.SUBMITTING))
                val receipt = try { bridge.submit(s.runId, s.task, s.attempt) }
                catch (_: Exception) { return ambiguous(intent) }
                // Receipts must belong to this task and attempt. Never resend on uncertainty.
                if (receipt.task != s.task || receipt.attempt != s.attempt || receipt.id != "${s.runId}:${s.task}:${s.attempt}") return ambiguous(intent)
                move(intent, "Mock receipt stored", intent.copy(phase = WorkflowPhase.RUNNING, receipt = receipt))
            }
            WorkflowPhase.SUBMITTING -> ambiguous(s)
            WorkflowPhase.RUNNING -> {
                val receipt = checkNotNull(s.receipt)
                val evidence = try { bridge.collect(receipt) }
                catch (_: Exception) { return pauseWith(s, "Collection failed; explicit resume required") }
                if (evidence.task != s.task || evidence.attempt != s.attempt || evidence.receiptId != receipt.id || evidence.tests < 0)
                    return pauseWith(s, "Mock evidence did not match receipt")
                move(s, "Mock evidence collected", s.copy(phase = WorkflowPhase.REVIEWING, evidence = evidence))
            }
            WorkflowPhase.REVIEWING -> {
                val evidence = checkNotNull(s.evidence)
                if (evidence.passed && evidence.tests > 0) {
                    val count = s.accepted + 1
                    if (count == s.scope.maxTasks) move(s, "Mock run completed", s.copy(phase = WorkflowPhase.COMPLETED, accepted = count))
                    else move(s, "Mock task accepted", s.copy(phase = WorkflowPhase.READY, task = s.task+1,
                        attempt = 1, accepted = count, receipt = null, evidence = null))
                } else {
                    if (s.attempt >= s.scope.maxAttempts) move(s, "Attempt limit reached", s.copy(phase = WorkflowPhase.FAILED))
                    else move(s, "Mock correction requested", s.copy(phase = WorkflowPhase.READY, attempt = s.attempt+1,
                        receipt = null, evidence = null))
                }
            }
            else -> s
        }
    }

    fun pause(): WorkflowSnapshot {
        val s = checkNotNull(store.load())
        if (s.terminal || s.phase == WorkflowPhase.PAUSED) return s
        return if (s.phase == WorkflowPhase.SUBMITTING) ambiguous(s) else pauseWith(s, "Paused by user")
    }

    fun resume(): WorkflowSnapshot {
        val s = checkNotNull(store.load())
        check(s.phase == WorkflowPhase.PAUSED && s.resumePhase != null) { "Unknown submission requires reconciliation; cannot auto-resume" }
        return move(s, "Resumed by user", s.copy(phase = s.resumePhase, resumePhase = null, reason = ""))
    }

    fun stop(): WorkflowSnapshot {
        val s = checkNotNull(store.load())
        if (s.terminal) return s
        return move(s, "Stopped locally (mock only)", s.copy(phase = WorkflowPhase.STOPPED, resumePhase = null, reason = "Stopped"))
    }

    /** UI calls after restart, prior to user actions. */
    fun recover(): WorkflowSnapshot? {
        val s = store.load() ?: return null
        return when (s.phase) {
            WorkflowPhase.SUBMITTING -> ambiguous(s)
            WorkflowPhase.READY, WorkflowPhase.RUNNING, WorkflowPhase.REVIEWING -> pauseWith(s, "Restored after restart; resume explicitly")
            else -> s
        }
    }

    private fun ambiguous(s: WorkflowSnapshot) =
        move(s, "Submission outcome unknown; blocked", s.copy(phase = WorkflowPhase.PAUSED, resumePhase = null, reason = "Unknown submission; no automatic retry"))

    private fun pauseWith(s: WorkflowSnapshot, reason: String) =
        move(s, reason, s.copy(phase = WorkflowPhase.PAUSED, resumePhase = s.phase, reason = reason))

    private fun move(s: WorkflowSnapshot, event: String, next: WorkflowSnapshot) = store.transition(s, event, next)
}
