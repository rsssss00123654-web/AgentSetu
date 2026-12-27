package com.phoneuse.coding

import com.phoneuse.agent.ModelRetry
import com.phoneuse.model.ModelException

/** Narrower than upstream phone-agent retry: only a definite rate-limit rejection, never uncertain delivery. */
internal object CodingRetryPolicy {
    fun delayFor(e: ModelException): Long? {
        if (e.status != 429 || e.afterOutput || e.failure != null || !e.retryable ||
            ProviderLimitPolicy.matches(e.status, e.code, e.message) || ModelRetry.usageLimit(e) || ModelRetry.contextOverflow(e) ||
            (e.retryAfterMs ?: 0L) > ModelRetry.MAX_WAIT_MS) return null
        return ModelRetry.delayMs(e, 0)
    }
}
