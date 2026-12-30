package com.phoneuse.coding

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.phoneuse.R

/** Render only typed, sanitized local readiness data; never exception or model text. */
@Composable
internal fun RouteReadiness.localizedMessage(): String {
    val labels = details.map { detail ->
        val reason = stringResource(when (detail.reason) {
            ReadinessReason.DISABLED -> R.string.agentsetu_routing_reason_disabled
            ReadinessReason.MISSING_KEY -> R.string.agentsetu_routing_reason_missing_key
            ReadinessReason.DESTINATION -> R.string.agentsetu_routing_reason_destination
            ReadinessReason.PLAN -> R.string.agentsetu_routing_reason_plan
            ReadinessReason.ACCOUNT -> R.string.agentsetu_routing_reason_account
            ReadinessReason.TOKENS -> R.string.agentsetu_routing_reason_tokens
            ReadinessReason.MISSING_PROFILE -> R.string.agentsetu_routing_reason_missing_profile
            ReadinessReason.ADVICE_SKIPPED -> R.string.agentsetu_routing_reason_advice_skipped
            ReadinessReason.NO_PROVIDER -> R.string.agentsetu_routing_reason_no_provider
            ReadinessReason.READY -> R.string.agentsetu_routing_reason_ready
        })
        detail.provider?.let { "$it · $reason" } ?: reason
    }
    val callLabel = requiredCalls?.let { stringResource(R.string.agentsetu_routing_calls, it) }
    return (labels + listOfNotNull(callLabel)).joinToString("; ")
}

@Composable
internal fun ProviderMode.localizedLabel(): String = stringResource(when (this) {
    ProviderMode.SINGLE -> R.string.agentsetu_routing_mode_single
    ProviderMode.FALLBACK -> R.string.agentsetu_routing_mode_fallback
    ProviderMode.SMART_AUTO -> R.string.agentsetu_routing_mode_smart_auto
    ProviderMode.PARALLEL -> R.string.agentsetu_routing_mode_parallel
    ProviderMode.COMBINED -> R.string.agentsetu_routing_mode_combined
})
