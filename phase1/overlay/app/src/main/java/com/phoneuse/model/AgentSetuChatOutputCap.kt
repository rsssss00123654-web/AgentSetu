package com.phoneuse.model

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** Output-only allocation for fixed official Chat Completions endpoints.
 * No inferred input count or monetary guarantee. Other routes remain observed-usage only.
 */
data class AgentSetuChatOutputCap(val baseUrl: String, val tokens: Int, val requireSpendCap: Boolean = false) {
    val parameter: String = when (baseUrl) {
        "https://api.groq.com/openai/v1/", "https://api.cerebras.ai/v1/" -> "max_completion_tokens"
        "https://api.deepseek.com/", "https://openrouter.ai/api/v1/" -> "max_tokens"
        else -> throw IllegalArgumentException("Unsupported capped endpoint")
    }

    init { require(tokens in 16..4096); require(!requireSpendCap || baseUrl == "https://openrouter.ai/api/v1/") }

    companion object {
        internal fun reportedUsage(u: JsonObject): Usage? {
            fun number(key: String): Int? = (u[key] as? JsonPrimitive)?.intOrNull?.takeIf { it >= 0 }
            val input = number("prompt_tokens") ?: return null
            val completion = number("completion_tokens") ?: return null
            val sum = input.toLong() + completion
            if (sum > Int.MAX_VALUE) return null
            val total = if ("total_tokens" in u) number("total_tokens") ?: return null else sum.toInt()
            if (total.toLong() < sum) return null
            val details = u["prompt_tokens_details"] as? JsonObject
            val cached = if (details != null && "cached_tokens" in details) {
                (details["cached_tokens"] as? JsonPrimitive)?.intOrNull ?: return null
            } else 0
            if (cached !in 0..input) return null
            // Count additional reported tokens conservatively, without inventing
            // a provider billing breakdown or treating missing totals as exact.
            return Usage(input, total - input, cached)
        }
    }
}
