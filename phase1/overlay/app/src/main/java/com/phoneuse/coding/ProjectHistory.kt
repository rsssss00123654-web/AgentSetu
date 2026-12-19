package com.phoneuse.coding

import kotlinx.serialization.Serializable

/** Local user-supplied project goal and redacted synthetic event history, not a real chat transcript. */
@Serializable
data class ProjectHistoryEntry(
    val runId: String, val repository: String, val branch: String, val goal: String,
    val phase: WorkflowPhase, val accepted: Int, val totalTasks: Int, val startedAtMillis: Long,
    val events: List<String>,
) {
    fun validate() {
        require(runId.length in 1..100 && startedAtMillis >= 0)
        ProjectScope(repository, branch, goal, maxTasks = totalTasks).validate()
        require(accepted in 0..totalTasks && events.size <= 40 && events.all { it == SafeHistory.event(it) || it == "[redacted]" })
    }
    companion object {
        fun from(s: WorkflowSnapshot) = ProjectHistoryEntry(s.runId, s.scope.repository, s.scope.branch,
            s.scope.goal, s.phase, s.accepted, s.scope.maxTasks, s.startedAtMillis, SafeHistory.events(s).takeLast(40))
    }
}
