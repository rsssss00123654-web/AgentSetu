package com.phoneuse.coding

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield

/** Bounded automatic simulation. No approval bypass; never send against a different run/version. */
internal class AutoMockRunner(private val controller: CoroutineWorkflowController) {
    suspend fun run(initial: WorkflowSnapshot, onUpdate: (WorkflowSnapshot) -> Unit = {}): WorkflowSnapshot {
        var state = initial
        repeat(361) {
            currentCoroutineContext().ensureActive()
            if (state.terminal || state.phase in setOf(WorkflowPhase.AWAITING_APPROVAL, WorkflowPhase.PAUSED, WorkflowPhase.SUBMITTING))
                return state
            val next = controller.stepExpected(state.runId, state.version)
            if (next.runId != state.runId || next.version <= state.version) return next
            state = next
            onUpdate(state)
            yield()
        }
        // No silent continuation or auto-retry if the bounded loop is exhausted.
        return controller.stop(state.runId).also(onUpdate)
    }
}
