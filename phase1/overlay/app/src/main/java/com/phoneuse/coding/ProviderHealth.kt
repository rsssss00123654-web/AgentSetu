package com.phoneuse.coding

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

internal enum class ProviderHealthStatus(val label: String) {
    WORKING("Text response received"),
    WORKING_USAGE_UNKNOWN("Text response received; usage unknown"),
    INVALID_KEY("Authentication rejected (check key)"),
    PERMISSION_DENIED("Permission denied"),
    PAID_ONLY("Provider reports payment required"),
    RATE_LIMITED("Rate limited"),
    LIMIT_REACHED("Provider spend/plan limit reached"),
    MAINTENANCE("Provider reports maintenance"),
    MODEL_UNAVAILABLE("Model or endpoint unavailable"),
    UNAVAILABLE("Not configured / unavailable before request"),
    UNKNOWN("Request outcome unknown"),
    TIMED_OUT("Request timed out"),
    INCOMPLETE_STREAM("Provider stream ended before completion"),
    INCOMPLETE_RESPONSE("Provider stopped before completing the response"),
    INVALID_RESPONSE("Provider response could not be decoded"),
    NETWORK_ERROR("Network request failed"),
    NOT_TESTED("Not tested (limit or uncertain previous request)")
}

/** Sanitized diagnostics; vendor text is not persisted or displayed. Known spend/plan limits are terminal; other classifications alone do not grant fallback authority. */
internal fun providerHealthStatus(status: Int?, message: String?, uncertain: Boolean, code: String? = null): ProviderHealthStatus {
    if (uncertain) return ProviderHealthStatus.UNKNOWN
    val reason = message.orEmpty().lowercase()
    return when {
        ProviderLimitPolicy.matches(status, code, message) -> ProviderHealthStatus.LIMIT_REACHED
        status == 401 -> ProviderHealthStatus.INVALID_KEY
        status == 402 || (status == 403 && ("upgrade_required" in reason || "paid model" in reason || "payment required" in reason)) -> ProviderHealthStatus.PAID_ONLY
        status == 403 -> ProviderHealthStatus.PERMISSION_DENIED
        status == 429 -> ProviderHealthStatus.RATE_LIMITED
        status == 503 && ("model_under_maintenance" in reason || "scheduled maintenance" in reason) -> ProviderHealthStatus.MAINTENANCE
        status == 404 -> ProviderHealthStatus.MODEL_UNAVAILABLE
        else -> ProviderHealthStatus.UNKNOWN
    }
}

internal class ProviderProbeUnknown(val status: ProviderHealthStatus) : IllegalStateException("Model request failed; outcome unknown")

internal data class ProviderHealthResult(val profileId: String, val status: ProviderHealthStatus, val tokens: Long? = null)

/** Sequential, user-selected text probes. No tools, history, project data, fallback or retries at this layer. */
internal object ProviderHealth {
    suspend fun compareRoles(settings: ProviderSettings, profileId: String, resolver: ProviderResolver,
        journal: ProviderUsageJournal): Map<ProviderRole, String> =
        compareRoleMatrix(settings, listOf(profileId), resolver, journal).getValue(profileId)

    /** One bounded, explicitly selected batch. No provider fallback or implicit capability inference. */
    suspend fun compareRoleMatrix(settings: ProviderSettings, profileIds: List<String>, resolver: ProviderResolver,
        journal: ProviderUsageJournal): Map<String, Map<ProviderRole, String>> {
        settings.validate()
        require(profileIds.isNotEmpty() && profileIds.distinct() == profileIds &&
            profileIds.size <= settings.maxCalls / ProviderRole.entries.size)
        require(profileIds.all { id -> settings.profiles.any { it.enabled && it.id == id } })
        val run = "role-probe-" + UUID.randomUUID()
        var blocked = false
        return profileIds.associateWith { profileId ->
            val route = ProviderRoute(ProviderMode.SINGLE, listOf(profileId))
            val routed = settings.copy(planner = route, developer = route, reviewer = route)
            // All engines use the same durable reservation run and share one call/token limit.
            val engine = MultiProviderEngine(routed, ProviderPermit(run, setOf(profileId)), resolver, journal)
            ProviderRole.entries.associateWith { role ->
                if (blocked) "No request dispatched · previous limit or uncertain usage"
                else {
                    val challenge = buildJsonObject {
                        put("ready", true)
                        put("role", role.name)
                        put("challenge", UUID.randomUUID().toString())
                    }
                    fun accepts(reply: String) = runCatching { Json.parseToJsonElement(reply) == challenge }.getOrDefault(false)
                    val result = engine.advise(role, "Return exactly this JSON object and no additional text:\n$challenge") { reply ->
                        true.takeIf { accepts(reply) }
                    }
                    val attempt = result.attempts.singleOrNull()
                    blocked = result.budgetBlocked || result.usage.values.any { it.unknownUsage || it.limitReached }
                    when {
                        result.selected != null -> "Valid structured reply and reported usage · ${attempt?.routingDiagnostic().orEmpty()}"
                        attempt?.value?.let(::accepts) == true -> "Valid structured reply · not eligible for adoption · ${checkNotNull(attempt).routingDiagnostic()}"
                        attempt != null -> attempt.routingDiagnostic()
                        else -> "No request dispatched · inspect call limit or unresolved usage"
                    }
                }
            }
        }
    }

    suspend fun run(settings: ProviderSettings, ids: List<String>, resolver: ProviderResolver,
                    journal: ProviderUsageJournal): List<ProviderHealthResult> {
        settings.validate()
        require(ids.isNotEmpty() && ids.distinct() == ids && ids.size <= 20)
        val profiles = ids.map { id -> settings.profiles.single { it.id == id && it.enabled } }
        val run = "probe-" + UUID.randomUUID().toString()
        val scopes = settings.usageScopes()
        var blocked = false
        return profiles.map { profile ->
            val batch = if (blocked) null else journal.reserve(run, listOf(profile.id), settings.maxCalls, settings.maxObservedTokens, scopes)
            if (batch == null) {
                blocked = true
                ProviderHealthResult(profile.id, ProviderHealthStatus.NOT_TESTED)
            } else {
                var attempt = ProviderAttempt<String>(profile.id, ProviderAttemptState.UNKNOWN)
                var status = ProviderHealthStatus.UNKNOWN
                var wire: ProviderWireUsage? = null
                try {
                    val lease = resolver.resolve(profile)
                    if (lease == null) {
                        attempt = ProviderAttempt(profile.id, ProviderAttemptState.UNAVAILABLE)
                        status = ProviderHealthStatus.UNAVAILABLE
                    } else try {
                        val reply = lease.adapter.chat("Reply with the single word OK.", emptyList())
                        // The text itself is discarded; a completed response proves text connectivity only.
                        attempt = ProviderAttempt(profile.id, ProviderAttemptState.SUCCESS, usage = reply.usage)
                        status = if (reply.usage == null) ProviderHealthStatus.WORKING_USAGE_UNKNOWN else ProviderHealthStatus.WORKING
                    } finally {
                        wire = lease.transportUsage()
                        runCatching { lease.close() }
                    }
                } catch (e: ProviderRejected) {
                    attempt = ProviderAttempt(profile.id, if (e.diagnostic == ProviderHealthStatus.LIMIT_REACHED) ProviderAttemptState.LIMIT_REACHED else ProviderAttemptState.REJECTED)
                    status = e.diagnostic
                } catch (e: ProviderProbeUnknown) {
                    status = e.status
                } catch (_: ProviderRequestTimedOut) {
                    status = ProviderHealthStatus.TIMED_OUT
                } catch (_: ProviderResponseInvalid) {
                    status = ProviderHealthStatus.INVALID_RESPONSE
                } catch (_: TimeoutCancellationException) {
                    // Unknown delivery: leave the batch blocked.
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { /* Unknown delivery; never try another destination in this batch. */ }
                finally { journal.finish(batch, listOf(attempt.copy(wireUsage = wire))) }
                val tokens = attempt.usage?.let { it.inputTokens.toLong() + it.outputTokens.toLong() }
                blocked = attempt.state in setOf(ProviderAttemptState.UNKNOWN, ProviderAttemptState.LIMIT_REACHED) ||
                    (attempt.state == ProviderAttemptState.SUCCESS && attempt.usage == null)
                ProviderHealthResult(profile.id, status, tokens)
            }
        }
    }
}
