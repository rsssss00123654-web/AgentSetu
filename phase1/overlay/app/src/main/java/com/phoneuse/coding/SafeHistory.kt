package com.phoneuse.coding

/** A fixed-vocabulary diagnostic projection: never export goals, identifiers or raw model messages. */
object SafeHistory {
    private val allowed = setOf(
        "Created (mock only)", "Mock operation budget reserved", "Mock submit intent recorded",
        "Mock receipt stored", "Mock evidence collected", "Mock task accepted", "Mock run completed",
        "Mock correction requested", "Waiting for one-time mock approval", "Mock approval denied",
        "Approval expired", "Approval scope changed", "Mock plan rejected by scope or native risk policy",
        "Mock plan rejected by scope policy", "Run deadline reached", "Run deadline reached or clock changed",
        "Run deadline reached during submit", "Run deadline reached during collection",
        "Mock operation budget exhausted", "Mock plan unavailable", "Collection failed; explicit resume required",
        "Mock evidence did not match receipt", "Mock review unavailable", "Mock review identity mismatch",
        "Mock reviewer blocked task", "Mock acceptance missing passing test evidence", "Attempt limit reached",
        "Paused by user", "Resumed by user", "Stopped locally (mock only)", "Stopped",
        "Stopped locally; in-flight result discarded", "Emergency STOP (mock only)",
        "Restored after restart; resume explicitly", "Submission outcome unknown; blocked",
        "Unknown submission; no automatic retry",
    )
    fun event(value: String): String = if (value in allowed) value else "[redacted]"
    fun events(s: WorkflowSnapshot): List<String> = s.events.map(::event)
}
