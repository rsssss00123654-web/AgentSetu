package com.phoneuse.coding

import kotlinx.serialization.Serializable

@Serializable
enum class WorkflowPhase { READY, SUBMITTING, RUNNING, REVIEWING, PAUSED, COMPLETED, STOPPED, FAILED }

@Serializable
data class ProjectScope(
    val repository: String,
    val branch: String,
    val goal: String,
    val maxTasks: Int = 2,
    val maxAttempts: Int = 2,
) {
    fun validate() {
        require(repository.matches(Regex("[A-Za-z0-9_.-]{1,100}/[A-Za-z0-9_.-]{1,100}")))
        require(repository.split('/').none { it == "." || it == ".." })
        require(branch.matches(Regex("[A-Za-z0-9][A-Za-z0-9._/-]{0,99}")) && !branch.contains("..") &&
            !branch.contains("//") && !branch.endsWith("/") && !branch.endsWith(".lock"))
        require(goal.isNotBlank() && goal.length <= 4000)
        require(maxTasks in 1..20 && maxAttempts in 1..3)
    }
}

@Serializable
data class TaskReceipt(val id: String, val task: Int, val attempt: Int)

@Serializable
data class TaskEvidence(val task: Int, val attempt: Int, val receiptId: String, val passed: Boolean, val tests: Int)

@Serializable
data class WorkflowSnapshot(
    val schema: Int = 1,
    val runId: String,
    val version: Long,
    val scope: ProjectScope,
    val phase: WorkflowPhase = WorkflowPhase.READY,
    val task: Int = 1,
    val attempt: Int = 1,
    val accepted: Int = 0,
    val receipt: TaskReceipt? = null,
    val evidence: TaskEvidence? = null,
    val resumePhase: WorkflowPhase? = null,
    val reason: String = "",
    val events: List<String> = listOf("Created (mock only)"),
) {
    val terminal: Boolean get() = phase in setOf(WorkflowPhase.COMPLETED, WorkflowPhase.STOPPED, WorkflowPhase.FAILED)
    fun validate() {
        require(schema == 1 && runId.isNotBlank() && version >= 0)
        scope.validate()
        require(task in 1..scope.maxTasks && attempt in 1..scope.maxAttempts && accepted in 0..scope.maxTasks)
        require(events.size <= 500 && events.all { it.length <= 200 } && reason.length <= 200)
        if (receipt != null) require(receipt.task == task && receipt.attempt == attempt && receipt.id.isNotBlank())
        if (evidence != null) require(evidence.task == task && evidence.attempt == attempt && evidence.receiptId == receipt?.id && evidence.tests >= 0)
        if (phase == WorkflowPhase.RUNNING || phase == WorkflowPhase.REVIEWING) require(receipt != null)
        if (phase == WorkflowPhase.REVIEWING) require(evidence != null)
        if (phase == WorkflowPhase.COMPLETED) require(accepted == scope.maxTasks)
        if (phase != WorkflowPhase.PAUSED) require(resumePhase == null)
        if (resumePhase != null) require(resumePhase in setOf(WorkflowPhase.READY, WorkflowPhase.RUNNING, WorkflowPhase.REVIEWING))
    }
}
