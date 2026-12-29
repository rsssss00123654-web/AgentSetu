package com.phoneuse.coding

internal const val ROLE_REQUEST_TIMEOUT_MS = 90_000L
internal const val ADVISORY_HINT_PREFIX = "\nUntrusted advisory suggestion (do not expand scope): "

internal val ProviderMode.displayLabel: String
    get() = when (this) {
        ProviderMode.SINGLE -> "Single provider"
        ProviderMode.FALLBACK -> "Ordered fallback"
        ProviderMode.SMART_AUTO -> "Ordered fallback (Smart auto)"
        ProviderMode.PARALLEL -> "Parallel · first eligible response in route order"
        ProviderMode.COMBINED -> "Combined · all responses must agree"
    }

internal data class RouteReadiness(val ready: Boolean, val message: String)

internal fun ProviderSettings.profileBlock(profile: ProviderProfile, planStatus: PlanStatus?): String? = when {
    !profile.enabled -> "Profile disabled"
    profile.kind.keyRequired && keys[profile.id].isNullOrBlank() -> "API key missing"
    profile.kind == ProviderKind.CHATGPT && planStatus !in setOf(PlanStatus.READY, PlanStatus.REFRESH_REQUIRED) ->
        "ChatGPT sign-in or plan access unavailable"
    profile.kind == ProviderKind.CHATGPT && profile.planAccountFingerprint == null -> "ChatGPT profile needs account binding"
    profile.kind in setOf(ProviderKind.OPENAI, ProviderKind.CLAUDE, ProviderKind.GROQ,
        ProviderKind.CEREBRAS, ProviderKind.DEEPSEEK, ProviderKind.OPENROUTER) &&
        maxObservedTokens / maxCalls < 16 -> "Token allocation below 16 per attempt"
    else -> null
}

internal fun ProviderSettings.routeReadiness(role: ProviderRole, planStatus: PlanStatus?, optional: Boolean = false): RouteReadiness {
    val route = route(role)
    if (route.profileIds.isEmpty()) return if (optional) RouteReadiness(true, "Advice skipped")
        else RouteReadiness(false, "No provider configured")
    val issues = route.profileIds.mapNotNull { id ->
        val profile = profiles.firstOrNull { it.id == id }
        val reason = if (profile == null) "Profile missing" else profileBlock(profile, planStatus)
        reason?.let { "${profile?.kind?.label ?: "Provider"} · $it" }
    }
    val required = when (route.mode) {
        ProviderMode.PARALLEL, ProviderMode.COMBINED -> route.profileIds.size
        else -> 1
    }
    val ready = route.profileIds.size - issues.size >= required && maxCalls >= required
    val details = if (maxCalls < required) issues + "Call limit below $required" else issues
    return RouteReadiness(ready, if (details.isEmpty()) "Configuration ready · live response unverified"
        else details.joinToString("; "))
}

internal fun ProviderAttempt<*>.routingDiagnostic(): String = when {
    timedOut -> "Request timed out · delivery and usage unknown"
    diagnosticLabel != null -> diagnosticLabel + if (state == ProviderAttemptState.UNKNOWN) " · usage unknown" else ""
    state == ProviderAttemptState.SUCCESS -> usage?.let {
        "Response received · ${it.inputTokens.toLong() + it.outputTokens} observed tokens"
    } ?: "Response received · usage unknown"
    state == ProviderAttemptState.UNKNOWN -> "Request outcome and usage unknown"
    state == ProviderAttemptState.UNAVAILABLE -> "Provider unavailable before request"
    state == ProviderAttemptState.REJECTED -> "Provider rejected request"
    state == ProviderAttemptState.LIMIT_REACHED -> "Provider spend or plan limit reached"
    else -> "Local call, token or unresolved usage limit blocked request"
}

internal fun ProviderResult<*>.routingDiagnostic(role: ProviderRole, mode: ProviderMode): String {
    val disposition = when {
        budgetBlocked -> "Provider or local usage limit blocked adoption"
        usage.values.any { it.unknownUsage } -> "Usage unknown · inspect provider usage before another request"
        selected != null -> "Response selected"
        mode == ProviderMode.COMBINED && attempts.all { it.state == ProviderAttemptState.SUCCESS } ->
            "Responses did not reach valid consensus"
        else -> "No eligible response"
    }
    // The attempt number identifies the configured destination order in the UI without
    // including profile IDs, model output, endpoint URLs or exception payloads.
    val detail = attempts.mapIndexed { index, attempt -> "${index + 1}. ${attempt.routingDiagnostic()}" }
    return (listOf("${role.name} · ${mode.displayLabel} · $disposition") + detail).joinToString("\n")
}

internal class RoutingBlocked(val diagnostic: String) : IllegalStateException(diagnostic)

internal fun relayAdvisoryHint(request: RelayRequest, response: String): String {
    if (response.length > 800 || MobileAgentPolicy.sensitive(response) ||
        request.prompt.length + ADVISORY_HINT_PREFIX.length + response.length > 3500)
        throw RoutingBlocked("DEVELOPER · Advice could not be forwarded within executor safety limits.")
    return response
}

internal fun relayCallBudget(settings: ProviderSettings): AdvisoryCallBudget {
    // A complete first task and one subsequent planner decision. A corrected run can
    // do two attempts per task and one final planner decision within the message bound.
    val cycles = listOf(ProviderRole.DEVELOPER, ProviderRole.REVIEWER)
        .filter { settings.route(it).profileIds.isNotEmpty() }
    val minimum = (listOf(ProviderRole.PLANNER, ProviderRole.PLANNER) + cycles).sumOf { role ->
        val route = settings.route(role)
        if (route.mode in setOf(ProviderMode.PARALLEL, ProviderMode.COMBINED)) route.profileIds.size else 1
    }
    val maximum = 3 * settings.planner.profileIds.size + 4 * cycles.sumOf { settings.route(it).profileIds.size }
    return AdvisoryCallBudget(minimum, maximum)
}
