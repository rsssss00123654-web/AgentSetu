package com.phoneuse.coding

import com.phoneuse.agent.ConfirmPolicy
import com.phoneuse.risk.RiskCategory
import com.phoneuse.risk.RiskGuard
import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.util.UUID

/** A one-use approval for a simulated submission, not provider or native permission. */
@Serializable
data class MockApprovalTicket(
    val id: String,
    val fingerprint: String,
    val createdAtMillis: Long,
    val expiresAtMillis: Long,
) {
    fun matches(s: WorkflowSnapshot, now: Long): Boolean =
        now >= createdAtMillis && now < expiresAtMillis && validBinding(s)

    fun validBinding(s: WorkflowSnapshot): Boolean =
        id.matches(Regex("[a-f0-9-]{36}")) &&
            createdAtMillis >= 0 && expiresAtMillis > createdAtMillis &&
            expiresAtMillis - createdAtMillis == TTL_MS &&
            s.proposal != null && fingerprint == MockApprovalPolicy.fingerprint(s, s.proposal)

    companion object { const val TTL_MS = 120_000L }
}

/** Conservative composition: an upstream risk signal can block, never widen the coding allowlist. */
object MockApprovalPolicy {
    fun permits(s: WorkflowSnapshot, proposal: TaskProposal): Boolean {
        if (!CodingApprovalPolicy.validProposal(s, proposal) ||
            !CodingApprovalPolicy.allows(s.scope, proposal.repository, proposal.branch, CodingAction.SIMULATE_SUBMIT)) return false
        // Do not let a model's judgment clear a native risk match. No screen, live action or UserGate is invoked here.
        val texts = listOf(proposal.objective, proposal.acceptance, proposal.testPlan)
        return texts.none { RiskGuard.match(it, null, allowFieldClear = false) != null }
    }

    fun fingerprint(s: WorkflowSnapshot, proposal: TaskProposal): String {
        val fields = listOf(s.runId, s.task.toString(), s.attempt.toString(), proposal.repository, proposal.branch,
            CodingAction.SIMULATE_SUBMIT.name, proposal.objective, proposal.acceptance, proposal.testPlan)
        val canonical = fields.joinToString("") { "${it.toByteArray(Charsets.UTF_8).size}:$it" }
        return MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun issue(s: WorkflowSnapshot, now: Long): MockApprovalTicket {
        val p = checkNotNull(s.proposal)
        require(now in 0..Long.MAX_VALUE - MockApprovalTicket.TTL_MS)
        require(permits(s, p))
        check(ConfirmPolicy.asks(RiskCategory.CHANGE, confirmSend = true))
        return MockApprovalTicket(UUID.randomUUID().toString(), fingerprint(s, p), now, now + MockApprovalTicket.TTL_MS)
    }
}
