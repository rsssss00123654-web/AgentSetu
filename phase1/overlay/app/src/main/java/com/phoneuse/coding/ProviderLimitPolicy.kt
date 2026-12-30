package com.phoneuse.coding

import com.phoneuse.model.ModelException

internal enum class ProviderTokenCoverage(val label: String) {
    INPUT_COUNT_AND_OUTPUT_CAP("Input counted before generation; output capped"),
    ESTIMATED_INPUT_AND_OUTPUT_CAP("Input estimated with headroom; output capped"),
    OUTPUT_CAP_ONLY("Output capped; input usage observed after generation"),
    OBSERVED_ONLY("Usage observed when the provider reports it");

    val capsOutput get() = this != OBSERVED_ONLY
    val usesInputPreflight get() = this == INPUT_COUNT_AND_OUTPUT_CAP || this == ESTIMATED_INPUT_AND_OUTPUT_CAP
}

internal val ProviderKind.tokenCoverage: ProviderTokenCoverage
    get() = when (this) {
        ProviderKind.OPENAI -> ProviderTokenCoverage.INPUT_COUNT_AND_OUTPUT_CAP
        ProviderKind.CLAUDE -> ProviderTokenCoverage.ESTIMATED_INPUT_AND_OUTPUT_CAP
        ProviderKind.GROQ, ProviderKind.CEREBRAS, ProviderKind.DEEPSEEK, ProviderKind.OPENROUTER ->
            ProviderTokenCoverage.OUTPUT_CAP_ONLY
        else -> ProviderTokenCoverage.OBSERVED_ONLY
    }

/** Known provider billing/plan limits are terminal, not a transient rate limit. */
internal object ProviderLimitPolicy {
    private val codes = setOf(
        "organization_spend_limit_exceeded", "project_spend_limit_exceeded",
        "api_key_spend_limit_exceeded", "organization_usage_limit_exceeded",
        "credit_balance_exhausted", "billing_not_active", "insufficient_quota",
        "enforced_spend_limit_reached", ModelException.PLAN_USAGE_LIMIT,
        "usage_limit_reached", "usage_not_included",
    )

    fun matches(status: Int?, code: String?, message: String?): Boolean {
        if (status !in setOf(400, 402, 403, 429)) return false
        val reason = message.orEmpty().lowercase()
        return code in codes || codes.any { "\"$it\"" in reason } ||
            reason.startsWith("you have reached your specified api usage limits") ||
            reason.startsWith("you have reached your specified workspace api usage limits")
    }
}
