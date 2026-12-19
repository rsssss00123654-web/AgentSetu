package com.phoneuse.coding

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Serializes foreground UI calls and keeps storage/bridge work off the main thread. */
class CoroutineWorkflowController(
    private val core: CodingOrchestrator,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()
    private suspend fun <T> call(action: () -> T): T = mutex.withLock { withContext(dispatcher) { action() } }
    suspend fun snapshot() = call { core.snapshot() }
    suspend fun recover() = call { core.recover() }
    suspend fun start(scope: ProjectScope) = call { core.start(scope) }
    suspend fun step() = call { core.step() }
    suspend fun stepExpected(runId: String, version: Long) = call { core.stepExpected(runId, version) }
    suspend fun history() = call { core.history() }
    suspend fun pause() = call { core.pause() }
    suspend fun resume() = call { core.resume() }
    suspend fun approve(runId: String, version: Long, ticketId: String) = call { core.approve(runId, version, ticketId) }
    suspend fun deny(runId: String, version: Long, ticketId: String) = call { core.deny(runId, version, ticketId) }
    // STOP does not wait for an ongoing step's mutex. It changes the durable state, not a remote process.
    suspend fun stop(runId: String) = withContext(dispatcher) { core.stop(runId) }
}
