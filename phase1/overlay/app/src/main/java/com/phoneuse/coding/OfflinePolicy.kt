package com.phoneuse.coding

import kotlinx.serialization.Serializable

@Serializable
data class TaskProposal(
    val runId: String, val task: Int, val repository: String, val branch: String,
    val objective: String, val acceptance: String, val testPlan: String,
)

@Serializable
enum class ReviewVerdict { ACCEPT_TASK, REQUEST_CHANGES, BLOCKED }

data class ReviewDecision(val runId: String, val task: Int, val attempt: Int, val verdict: ReviewVerdict)

enum class CodingAction { PLAN, SIMULATE_SUBMIT, SIMULATE_COLLECT, REVIEW, NETWORK, SHELL, PUSH, MERGE, UNKNOWN }

/** Preview policy deliberately denies every real external action, even if requested by a bridge. */
object CodingApprovalPolicy {
    fun allows(scope: ProjectScope, repository: String, branch: String, action: CodingAction): Boolean =
        repository == scope.repository && branch == scope.branch &&
            action in setOf(CodingAction.PLAN, CodingAction.SIMULATE_SUBMIT, CodingAction.SIMULATE_COLLECT, CodingAction.REVIEW)

    fun validProposal(s: WorkflowSnapshot, p: TaskProposal): Boolean =
        p.runId == s.runId && p.task == s.task && s.task == s.accepted + 1 &&
            allows(s.scope, p.repository, p.branch, CodingAction.PLAN) &&
            listOf(p.objective, p.acceptance, p.testPlan).all { it.isNotBlank() && it.length <= 500 }
}

interface MockPlannerBridge { fun plan(s: WorkflowSnapshot): TaskProposal }
interface MockReviewerBridge { fun review(s: WorkflowSnapshot, evidence: TaskEvidence): ReviewDecision }

class FakePlannerBridge : MockPlannerBridge {
    override fun plan(s: WorkflowSnapshot) = TaskProposal(
        s.runId, s.task, s.scope.repository, s.scope.branch,
        "Simulated task ${s.task}", "Synthetic test passes", "Run synthetic test",
    )
}

object EvidenceValidator {
    fun matches(s: WorkflowSnapshot, evidence: TaskEvidence): Boolean =
        evidence.task == s.task && evidence.attempt == s.attempt &&
            evidence.receiptId == s.receipt?.id && evidence.tests in 0..10_000

    fun accepted(s: WorkflowSnapshot, evidence: TaskEvidence): Boolean =
        matches(s, evidence) && evidence.passed && evidence.tests > 0
}

class FakeReviewerBridge : MockReviewerBridge {
    override fun review(s: WorkflowSnapshot, evidence: TaskEvidence) = ReviewDecision(
        s.runId, s.task, s.attempt,
        if (EvidenceValidator.accepted(s, evidence)) ReviewVerdict.ACCEPT_TASK else ReviewVerdict.REQUEST_CHANGES,
    )
}
