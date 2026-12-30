package com.phoneuse.coding

import com.phoneuse.model.Usage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A sanitized definite HTTP rejection, never a raw credential, provider body or unknown-delivery result. */
internal class ProviderRejected(val retryDelayMs: Long? = null, val diagnostic: ProviderHealthStatus = ProviderHealthStatus.UNKNOWN) : IllegalStateException("Provider rejected the request")

internal class AdapterLease(val adapter: Phase2ModelAdapter, private val meter: () -> ProviderWireUsage? = { null }, private val release: () -> Unit = {}) {
    fun transportUsage(): ProviderWireUsage? = meter()
    fun close() = release()
}

internal fun interface ProviderResolver {
    /** null means no request was sent (missing credential or unavailable route). */
    fun resolve(profile: ProviderProfile): AdapterLease?
}

/** Owner must approve each selected destination, not merely enable a provider kind or paid fallback. */
internal data class ProviderPermit(val runId: String, val allowedProfileIds: Set<String>, val allowSingleRateRetry: Boolean = false)

enum class ProviderAttemptState { SUCCESS, UNAVAILABLE, REJECTED, UNKNOWN, LIMIT_REACHED, BUDGET_BLOCKED }

data class ProviderAttempt<T>(
    val profileId: String,
    val state: ProviderAttemptState,
    val value: T? = null,
    val usage: Usage? = null,
    val retryDelayMs: Long? = null,
    val timedOut: Boolean = false,
    val diagnosticLabel: String? = null,
    val wireUsage: ProviderWireUsage? = null,
)

data class ProviderUsageSummary(val attempts: Int, val observedTokens: Long, val unknownUsage: Boolean, val limitReached: Boolean = false,
                                val ownerEnteredTokens: Long = 0, val legacyUnattributedTokens: Long = 0,
                                val ownerEnteredAttempts: Int = 0, val cachedInputTokens: Long = 0,
                                val httpGenerationAttempts: Int = 0, val httpAncillaryAttempts: Int = 0,
                                val httpUnclassifiedAttempts: Int = 0, val transportUnknownAttempts: Int = 0)
data class ProviderResult<T>(
    val selected: T?,
    val attempts: List<ProviderAttempt<T>>,
    val usage: Map<String, ProviderUsageSummary>,
    val budgetBlocked: Boolean,
)

/**
 * One explicitly approved, in-memory advisory planning/review session. No execution,
 * tools, checkpoint acceptance or silent model changes. Not a provider-side spend cap.
 */
internal class MultiProviderEngine(
    settings: ProviderSettings,
    permit: ProviderPermit,
    private val resolver: ProviderResolver,
    private val journal: ProviderUsageJournal? = null,
    private val waitForRetry: suspend (Long) -> Unit = { delay(it) },
) {
    private val settings = settings.copy(
        profiles = settings.profiles.toList(), planner = settings.planner.copy(profileIds = settings.planner.profileIds.toList()),
        reviewer = settings.reviewer.copy(profileIds = settings.reviewer.profileIds.toList()),
        developer = settings.developer.copy(profileIds = settings.developer.profileIds.toList()), keys = emptyMap(), credentialBindings = emptyMap())
    private val permit = permit.copy(allowedProfileIds = permit.allowedProfileIds.toSet())
    private val profiles = this.settings.profiles.associateBy { it.id }
    private val usageScopes = if (resolver is ProviderAdapterFactory) this.settings.usageScopes() else emptyMap()
    private val lock = Mutex()
    private val ledger = linkedMapOf<String, ProviderUsageSummary>()
    private var reservations = 0
    private var uncertain = false
    private var providerLimitReached = false
    private var pending: UsageBatch? = null

    init {
        settings.validate()
        require(resolver !is ProviderAdapterFactory || journal != null) { "Live provider routing requires durable usage journal" }
        require(permit.runId.isNotBlank() && permit.allowedProfileIds.all { it in profiles })
    }

    /** Text-only role advice. No code execution, tools or cross-provider history. */
    suspend fun advise(role: ProviderRole, prompt: String, consensusKey: (String) -> Any? = { it }): ProviderResult<String> {
        require(prompt.isNotBlank() && prompt.length <= 3800)
        val route = settings.route(role)
        val raw = run(route, consensusKey) { it.chat("Role: ${role.name}. Advisory only.\n$prompt", emptyList()) }
        val attempts = raw.attempts.map { attempt ->
            if (attempt.value != null && consensusKey(attempt.value) == null)
                attempt.copy(diagnosticLabel = "Response failed the relay contract")
            else attempt
        }
        val selected = raw.selected?.takeIf { consensusKey(it) != null }
        val result = raw.copy(selected = selected, attempts = attempts)
        // Do not automatically consume a reply when delivery/usage is uncertain.
        return if (result.usage.values.any { it.unknownUsage || it.limitReached }) result.copy(selected = null) else result
    }

    suspend fun plan(s: WorkflowSnapshot): ProviderResult<TaskProposal> {
        s.validate()
        require(s.phase == WorkflowPhase.READY && s.runId == permit.runId)
        return run(settings.planner) { it.plan(s) }
    }

    suspend fun review(s: WorkflowSnapshot, evidence: TaskEvidence): ProviderResult<ReviewDecision> {
        s.validate()
        require(s.phase == WorkflowPhase.REVIEWING && s.runId == permit.runId && EvidenceValidator.matches(s, evidence))
        val result = run(settings.reviewer) { it.reviewReported(s, evidence) }
        // Never turn model-reported evidence into checkpoint acceptance, even in a consensus.
        val selected = result.selected?.let { if (it.verdict == ReviewVerdict.ACCEPT_TASK)
            it.copy(verdict = ReviewVerdict.BLOCKED) else it }
        return result.copy(selected = selected)
    }

    private fun blocked(): Boolean = uncertain || providerLimitReached || reservations >= settings.maxCalls ||
        ledger.values.sumOf { it.observedTokens } >= settings.maxObservedTokens

    private fun reserve(ids: List<String>): Boolean {
        if (blocked() || reservations + ids.size > settings.maxCalls) return false
        if (journal != null) {
            check(pending == null)
            pending = journal.reserve(permit.runId, ids, settings.maxCalls, settings.maxObservedTokens, usageScopes) ?: return false
        }
        reservations += ids.size
        for (id in ids) {
            val old = ledger[id] ?: ProviderUsageSummary(0, 0, false)
            ledger[id] = old.copy(attempts = old.attempts + 1)
        }
        return true
    }

    private fun persistAttempts(attempts: List<ProviderAttempt<*>>) {
        if (journal != null) {
            journal.finish(checkNotNull(pending), attempts)
            pending = null
        }
    }

    private fun retainInterruptedReservation() {
        val batch = pending ?: return
        // If the durable transition fails, leave PENDING intact; never permit a retry.
        runCatching { checkNotNull(journal).markUnknown(batch) }.onSuccess { pending = null }
    }

    private fun <T : Any> observe(a: ProviderAttempt<T>) {
        val old = checkNotNull(ledger[a.profileId])
        val unknown = a.state == ProviderAttemptState.UNKNOWN ||
            (a.state == ProviderAttemptState.SUCCESS && a.usage == null)
        val tokens = a.usage?.let { it.inputTokens.toLong() + it.outputTokens.toLong() } ?: 0
        ledger[a.profileId] = old.copy(observedTokens = old.observedTokens + tokens,
            unknownUsage = old.unknownUsage || unknown,
            limitReached = old.limitReached || a.state == ProviderAttemptState.LIMIT_REACHED,
            cachedInputTokens = old.cachedInputTokens + (a.usage?.cachedTokens ?: 0),
            httpGenerationAttempts = old.httpGenerationAttempts + (a.wireUsage?.generation ?: 0),
            httpAncillaryAttempts = old.httpAncillaryAttempts + (a.wireUsage?.ancillary ?: 0),
            httpUnclassifiedAttempts = old.httpUnclassifiedAttempts + (a.wireUsage?.unclassified ?: 0),
            transportUnknownAttempts = old.transportUnknownAttempts + if (a.wireUsage == null) 1 else 0)
        if (a.state == ProviderAttemptState.LIMIT_REACHED) providerLimitReached = true
        if (unknown) uncertain = true
    }

    private suspend fun <T : Any> attempt(id: String, call: suspend (Phase2ModelAdapter) -> Phase2ModelAdapter.Result<T>): ProviderAttempt<T> {
        val lease = try { resolver.resolve(checkNotNull(profiles[id])) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { return ProviderAttempt(id, ProviderAttemptState.UNKNOWN) }
        if (lease == null) return ProviderAttempt(id, ProviderAttemptState.UNAVAILABLE)
        val result: ProviderAttempt<T> = try {
            val r = call(lease.adapter)
            ProviderAttempt(id, ProviderAttemptState.SUCCESS, r.value, r.usage)
        } catch (e: CancellationException) { throw e }
        catch (e: ProviderRejected) {
            if (e.diagnostic == ProviderHealthStatus.LIMIT_REACHED) ProviderAttempt(id, ProviderAttemptState.LIMIT_REACHED, diagnosticLabel = e.diagnostic.label)
            else ProviderAttempt(id, ProviderAttemptState.REJECTED, retryDelayMs = e.retryDelayMs, diagnosticLabel = e.diagnostic.label)
        }
        catch (_: ProviderRequestTimedOut) { ProviderAttempt(id, ProviderAttemptState.UNKNOWN, timedOut = true) }
        catch (e: ProviderResponseInvalid) { ProviderAttempt(id, ProviderAttemptState.UNKNOWN, diagnosticLabel = e.reason.label) }
        catch (e: ProviderProbeUnknown) { ProviderAttempt(id, ProviderAttemptState.UNKNOWN, diagnosticLabel = e.status.label) }
        catch (_: Exception) { ProviderAttempt(id, ProviderAttemptState.UNKNOWN) }
        finally { runCatching { lease.close() } }
        return result.copy(wireUsage = lease.transportUsage()?.also { it.validate() })
    }

    private suspend fun <T : Any> run(
        route: ProviderRoute,
        consensusKey: (T) -> Any? = { it },
        call: suspend (Phase2ModelAdapter) -> Phase2ModelAdapter.Result<T>,
    ): ProviderResult<T> = lock.withLock {
        require(route.profileIds.isNotEmpty()) { "No route configured" }
        require(route.profileIds.all { it in permit.allowedProfileIds }) { "Provider destination not approved" }
        val attempts = mutableListOf<ProviderAttempt<T>>()
        var budgetBlocked = false
        try {
            when (route.mode) {
                ProviderMode.SINGLE, ProviderMode.FALLBACK, ProviderMode.SMART_AUTO -> {
                    for (id in route.profileIds) {
                        if (!reserve(listOf(id))) {
                            budgetBlocked = true
                            attempts += ProviderAttempt<T>(id, ProviderAttemptState.BUDGET_BLOCKED)
                            break
                        }
                        val a = attempt(id, call)
                        attempts += a
                        persistAttempts(listOf(a))
                        observe(a)
                        if (route.mode == ProviderMode.SINGLE && permit.allowSingleRateRetry && a.retryDelayMs != null) {
                            waitForRetry(a.retryDelayMs)
                            if (!reserve(listOf(id))) {
                                budgetBlocked = true
                                attempts += ProviderAttempt<T>(id, ProviderAttemptState.BUDGET_BLOCKED)
                            } else {
                                val retry = attempt(id, call)
                                attempts += retry
                                persistAttempts(listOf(retry))
                                observe(retry)
                            }
                            break // at most one retry, even after a second rate limit
                        }
                        // Fallback only after preflight unavailability or explicit rejection, never unknown delivery.
                        if (a.state !in setOf(ProviderAttemptState.UNAVAILABLE, ProviderAttemptState.REJECTED)) break
                    }
                }
                ProviderMode.PARALLEL, ProviderMode.COMBINED -> {
                    // Reserve the entire fan-out atomically; do not launch a partial batch if the budget is insufficient.
                    if (!reserve(route.profileIds)) {
                        budgetBlocked = true
                        attempts += route.profileIds.map { ProviderAttempt<T>(it, ProviderAttemptState.BUDGET_BLOCKED) }
                    } else {
                        val all = coroutineScope { route.profileIds.map { id -> async { attempt(id, call) } }.awaitAll() }
                        attempts += all
                        persistAttempts(all)
                        all.forEach { observe(it) }
                    }
                }
            }
        } catch (e: CancellationException) {
            // Reservations cannot be refunded after cancellation: delivery may be unknown.
            uncertain = true
            retainInterruptedReservation()
            throw e
        } catch (e: Exception) {
            uncertain = true
            retainInterruptedReservation()
            throw e
        }
        val successes = attempts.filter { it.state == ProviderAttemptState.SUCCESS }.mapNotNull { it.value }
        val selected = when (route.mode) {
            // Parallel returns all candidates in configured order and chooses the first valid result.
            // If another branch is ambiguous, keep candidates but withhold automatic selection.
            ProviderMode.PARALLEL -> if (attempts.any { it.state == ProviderAttemptState.UNKNOWN }) null
                else successes.firstOrNull { consensusKey(it) != null }
            // Combined is deliberately strict: all configured providers must agree on the entire
            // typed output; no additional paid synthesizer and no unsafe majority override.
            ProviderMode.COMBINED -> successes.firstOrNull()?.takeIf {
                val key = consensusKey(it)
                key != null && successes.size == route.profileIds.size &&
                    successes.drop(1).all { other -> consensusKey(other) == key }
            }
            else -> successes.firstOrNull()
        }
        ProviderResult(if (providerLimitReached) null else selected, attempts.toList(),
            journal?.summary(permit.runId) ?: ledger.toMap(), budgetBlocked || providerLimitReached)
    }
}
