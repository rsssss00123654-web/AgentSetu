package com.phoneuse.coding

import com.phoneuse.model.InputItem
import com.phoneuse.model.ModelClient
import com.phoneuse.model.ModelTurn
import com.phoneuse.model.ToolSpec
import com.phoneuse.model.Usage

/** Exercise the same routing engine without using any credential, provider endpoint or project data. */
internal object ProviderRouteSimulation {
    suspend fun run(settings: ProviderSettings, journal: ProviderUsageJournal? = null): String {
        settings.validate()
        val runId = "fixture-" + java.util.UUID.randomUUID().toString()
        val routes = listOf(settings.planner, settings.reviewer) + listOf(settings.developer).filter { it.profileIds.isNotEmpty() }
        require(routes.all { it.profileIds.isNotEmpty() }) { "Configure both routes" }
        val allowed = routes.flatMap { it.profileIds }.toSet()
        val safe = settings.copy(keys = emptyMap())
        val plannerFirst = safe.planner.profileIds.first()
        val reviewerFirst = safe.reviewer.profileIds.first()
        val scope = ProjectScope("fixture/repository", "fixture", "Synthetic route test")
        val ready = WorkflowSnapshot(runId = runId, version = 0, scope = scope)
        val proposal = TaskProposal(runId, 1, scope.repository, scope.branch, "Fixture task", "Fixture check", "Fixture test")
        val receipt = TaskReceipt("$runId:1:1", 1, 1)
        val evidence = TaskEvidence(1, 1, receipt.id, true, 1)
        val review = ready.copy(phase = WorkflowPhase.REVIEWING, proposal = proposal, receipt = receipt, evidence = evidence)
        val resolver = ProviderResolver { profile ->
            AdapterLease(Phase2ModelAdapter(object : ModelClient {
                override suspend fun next(instructions: String, input: List<InputItem>, tools: List<ToolSpec>,
                                          onTextDelta: (String) -> Unit): ModelTurn {
                    // The instruction shape is our own fixed Phase2 adapter input, never user/provider content.
                    if (instructions.startsWith("Respond to the user")) {
                        if (safe.developer.mode in setOf(ProviderMode.FALLBACK, ProviderMode.SMART_AUTO) && profile.id == safe.developer.profileIds.firstOrNull())
                            throw com.phoneuse.model.ModelException(429, "Synthetic rejection")
                        return ModelTurn("Fixture developer advice", emptyList(), Usage(10, 5))
                    }
                    val planning = instructions.startsWith("Return one JSON object with runId, task, repository")
                    if ((planning && safe.planner.mode in setOf(ProviderMode.FALLBACK, ProviderMode.SMART_AUTO) && profile.id == plannerFirst) ||
                        (!planning && safe.reviewer.mode in setOf(ProviderMode.FALLBACK, ProviderMode.SMART_AUTO) && profile.id == reviewerFirst))
                        throw com.phoneuse.model.ModelException(429, "Synthetic rejection")
                    val text = if (planning)
                        """{"runId":"$runId","task":1,"repository":"fixture/repository","branch":"fixture","objective":"Fixture task","acceptance":"Fixture check","testPlan":"Fixture test"}"""
                    else """{"runId":"$runId","task":1,"attempt":1,"verdict":"BLOCKED"}"""
                    return ModelTurn(text, emptyList(), Usage(10, 5))
                }
            }))
        }
        val engine = MultiProviderEngine(safe, ProviderPermit(runId, allowed), resolver, journal)
        val plan = engine.plan(ready)
        val developer = if (safe.developer.profileIds.isNotEmpty()) engine.advise(ProviderRole.DEVELOPER, "Fixture only") else null
        val result = engine.review(review, evidence)
        return "Synthetic only — Planner: ${if (plan.selected == proposal) "routed" else "blocked"} " +
            "(${plan.attempts.joinToString { it.state.name }}); Reviewer: " +
            "${if (result.selected != null) "routed, advisory only" else "blocked"} " +
            "(${result.attempts.joinToString { it.state.name }}); Developer: " +
            (developer?.let { if (it.selected != null) "routed, advisory only" else "blocked" } ?: "not configured") + ". No API calls."
    }
}
