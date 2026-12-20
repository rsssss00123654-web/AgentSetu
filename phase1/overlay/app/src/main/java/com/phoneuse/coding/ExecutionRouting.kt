package com.phoneuse.coding

internal enum class ExecutionRoute(val label: String, val executes: Boolean) {
    ACTIONS("GitHub Actions setup",true), HOST("Codex host setup",true),
    TERMUX("Mobile Agent / Termux setup",true), ADVISORY("Direct advisory loop",false)
}

/** Preflight-only selection. No post-dispatch fallback, and never downgrade coding to mere advice. */
internal fun selectExecution(
    needsExecution: Boolean,
    allowedOrder: List<ExecutionRoute>,
    available: Set<ExecutionRoute>,
    priorDispatch: Boolean,
): ExecutionRoute? {
    require(allowedOrder.distinct() == allowedOrder)
    if (priorDispatch) return null
    return allowedOrder.firstOrNull { it in available && it.executes == needsExecution }
}

/** Recommends setup screens, not authenticated/running status. */
internal fun recommendExecution(coding: Boolean, liveAI: Boolean, mobile: Boolean): ExecutionRoute? {
    val visible = buildSet {
        add(ExecutionRoute.ACTIONS);add(ExecutionRoute.HOST)
        if(liveAI)add(ExecutionRoute.ADVISORY)
        if(liveAI && mobile)add(ExecutionRoute.TERMUX)
    }
    return selectExecution(coding,listOf(ExecutionRoute.ACTIONS,ExecutionRoute.HOST,ExecutionRoute.TERMUX,ExecutionRoute.ADVISORY),visible,false)
}
