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
    suspend fun recover() = call { core.recover() }
    suspend fun start(scope: ProjectScope) = call { core.start(scope) }
    suspend fun step() = call { core.step() }
    suspend fun pause() = call { core.pause() }
    suspend fun resume() = call { core.resume() }
    suspend fun stop() = call { core.stop() }
}
