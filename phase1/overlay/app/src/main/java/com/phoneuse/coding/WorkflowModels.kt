package com.phoneuse.coding

import kotlinx.serialization.Serializable

@Serializable
enum class WorkflowPhase { READY, AWAITING_APPROVAL, SUBMITTING, RUNNING, REVIEWING, PAUSED, COMPLETED, STOPPED, FAILED }

@Serializable
data class ProjectScope(
    val repository: String,
    val branch: String,
    val goal: String,
    val maxTasks: Int = 2,
    val maxAttempts: Int = 3,
    val maxMinutes: Int = 30,
    val maxOperations: Int = 120,
    val requireMockApproval: Boolean = false,
) {
    fun validate() {
        require(repository.matches(Regex("[A-Za-z0-9_.-]{1,100}/[A-Za-z0-9_.-]{1,100}")))
        require(repository.split('/').none { it == "." || it == ".." })
        require(branch.matches(Regex("[A-Za-z0-9][A-Za-z0-9._/-]{0,99}")) && !branch.contains("..") &&
            !branch.contains("//") && !branch.endsWith("/") && !branch.endsWith(".lock"))
        require(goal.isNotBlank() && goal.length <= 4000)
        require(maxTasks in 1..20 && maxAttempts in 1..3)
        require(maxMinutes in 1..120 && maxOperations in 1..360)
    }
}

@Serializable
data class TaskReceipt(val id: String, val task: Int, val attempt: Int)

@Serializable
data class TaskEvidence(val task: Int, val attempt: Int, val receiptId: String, val passed: Boolean, val tests: Int)

@Serializable
data class WorkflowSnapshot(
    val schema: Int = 2,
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
    val startedAtMillis: Long = 0,
    val operations: Int = 0,
    val proposal: TaskProposal? = null,
    val checkpoints: List<TaskEvidence> = emptyList(),
    val approval: MockApprovalTicket? = null,
) {
    val terminal: Boolean get() = phase in setOf(WorkflowPhase.COMPLETED, WorkflowPhase.STOPPED, WorkflowPhase.FAILED)
    fun validate() {
        require(schema == 2 && runId.isNotBlank() && version >= 0)
        scope.validate()
        require(task in 1..scope.maxTasks && attempt in 1..scope.maxAttempts && accepted in 0..scope.maxTasks)
        require(startedAtMillis >= 0 && operations in 0..scope.maxOperations)
        require(checkpoints.size == accepted && checkpoints.map { it.task } == (1..accepted).toList())
        require(checkpoints.all { it.passed && it.tests in 1..10_000 && it.attempt in 1..scope.maxAttempts &&
            it.receiptId == "$runId:${it.task}:${it.attempt}" })
        if (proposal != null) require(proposal.runId == runId && proposal.task == task &&
            proposal.repository == scope.repository && proposal.branch == scope.branch)
        require(events.size <= 500 && events.all { it.length <= 200 } && reason.length <= 200)
        if (receipt != null) require(receipt.task == task && receipt.attempt == attempt && receipt.id == "$runId:$task:$attempt")
        if (evidence != null) require(evidence.task == task && evidence.attempt == attempt && evidence.receiptId == receipt?.id && evidence.tests in 0..10_000)
        if (phase in setOf(WorkflowPhase.RUNNING, WorkflowPhase.REVIEWING) ||
            resumePhase in setOf(WorkflowPhase.RUNNING, WorkflowPhase.REVIEWING)) require(receipt != null)
        if (phase !in setOf(WorkflowPhase.COMPLETED, WorkflowPhase.FAILED, WorkflowPhase.STOPPED))
            require(task == accepted + 1)
        if (phase == WorkflowPhase.REVIEWING || resumePhase == WorkflowPhase.REVIEWING) require(evidence != null)
        if (phase == WorkflowPhase.AWAITING_APPROVAL) {
            require(scope.requireMockApproval && approval != null && approval.validBinding(this))
        } else require(approval == null)
        if (phase == WorkflowPhase.COMPLETED) require(accepted == scope.maxTasks)
        if (phase != WorkflowPhase.PAUSED) require(resumePhase == null)
        if (resumePhase != null) require(resumePhase in setOf(WorkflowPhase.READY, WorkflowPhase.RUNNING, WorkflowPhase.REVIEWING))
    }
}
