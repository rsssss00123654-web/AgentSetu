package com.phoneuse.coding

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/** Read-only recovery evidence. No prompt, reply detail, patch, selector or credential is retained. */
@Serializable
internal data class RelayAttemptEvent(
    val run: String, val nonce: String, val role: RelayRole, val task: Int, val attempt: Int,
    val stage: String, val decision: String? = null, val tests: String? = null,
    val base: String? = null, val digest: String? = null, val testExit: Int? = null,
    val changedFiles: Int? = null, val reviewedDigest: String? = null,
) {
    fun validate() {
        fun uuid(s: String) = runCatching { UUID.fromString(s).toString() == s }.getOrDefault(false)
        require(uuid(run) && uuid(nonce) && task in 1..3 && attempt in 1..2)
        require(stage in setOf("ADVICE_INTENT", "ADVICE_RETURNED", "DISPATCH_INTENT", "REPLY_ACCEPTED"))
        if (stage in setOf("ADVICE_INTENT", "ADVICE_RETURNED")) require(role == RelayRole.DEVELOPER)
        require((stage == "REPLY_ACCEPTED") == (decision != null && tests != null))
        if (stage == "REPLY_ACCEPTED") {
            require(decision in when (role) {
                RelayRole.PLANNER -> setOf("TASK", "COMPLETE", "BLOCK")
                RelayRole.DEVELOPER -> setOf("RESULT", "BLOCK")
                RelayRole.REVIEWER -> setOf("ACCEPT", "CORRECT", "BLOCK")
            })
            require(tests in setOf("PASSED", "FAILED", "UNKNOWN") && (role == RelayRole.DEVELOPER || tests == "UNKNOWN"))
        }
        val proof = listOf(base, digest, testExit, changedFiles)
        require(proof.all { it == null } || (stage == "REPLY_ACCEPTED" && role == RelayRole.DEVELOPER &&
            decision == "RESULT" && base?.matches(Regex("[a-f0-9]{40}|[a-f0-9]{64}")) == true &&
            digest?.matches(Regex("[a-f0-9]{64}")) == true && testExit != null && testExit in -255..255 &&
            changedFiles != null && changedFiles in 1..100 && tests == if (testExit == 0) "PASSED" else "FAILED"))
        require(reviewedDigest == null || (role == RelayRole.REVIEWER && reviewedDigest.matches(Regex("[a-f0-9]{64}"))))
    }

    fun summary(): String = "$role · $task/$attempt · $stage · nonce $nonce" +
        (decision?.let { " · $it / $tests" } ?: "") +
        (digest?.let { " · ${changedFiles} files · exit $testExit · base $base · digest $it" } ?: "")
}

internal object RelayAttemptHistory {
    const val MAX_BYTES = 512 * 1024
    private const val MAX_PER_RUN = AutomaticUiRelay.MAX_MESSAGES * 4
    private val json = Json { ignoreUnknownKeys = false }

    fun event(req: RelayRequest, stage: String, response: RelayResponse? = null): RelayAttemptEvent {
        val proof = response?.termuxEvidence
        return RelayAttemptEvent(req.run, req.nonce, req.role, req.task, req.attempt, stage,
            response?.decision, response?.tests, proof?.base, proof?.digest, proof?.testExit, proof?.changedFiles,
            req.expectedReviewDigest).also { it.validate() }
    }

    fun decode(raw: String): List<RelayAttemptEvent> {
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_BYTES)
        val rows = json.decodeFromString<List<RelayAttemptEvent>>(raw)
        validate(rows)
        return rows
    }

    fun encode(rows: List<RelayAttemptEvent>): String {
        validate(rows)
        return json.encodeToString(rows).also { require(it.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) }
    }

    private fun validate(rows: List<RelayAttemptEvent>) {
        require(rows.size <= MAX_RELAY_HISTORY * MAX_PER_RUN)
        fun contiguous(keys: List<String>): Boolean =
            keys.filterIndexed { index, key -> index == 0 || keys[index - 1] != key }.let { it.size == it.distinct().size }
        require(contiguous(rows.map { it.run }) && contiguous(rows.map { it.nonce }))
        require(rows.groupBy { it.nonce }.values.all { group -> group.map { it.run }.distinct().size == 1 })
        val runs = rows.groupBy { it.run }
        require(runs.size <= MAX_RELAY_HISTORY && runs.values.all { it.size <= MAX_PER_RUN })
        rows.forEach { it.validate() }
        for (run in runs.values) {
            require(run.map { it.nonce }.distinct().size <= AutomaticUiRelay.MAX_MESSAGES)
            val groups = run.groupBy { it.nonce }
            require(groups.values.all { group ->
                val first = group.first()
                group.all { it.role == first.role && it.task == first.task && it.attempt == first.attempt &&
                    it.reviewedDigest == first.reviewedDigest } &&
                    group.map { it.stage } in listOf(
                    listOf("ADVICE_INTENT"), listOf("ADVICE_INTENT", "ADVICE_RETURNED"),
                    listOf("ADVICE_INTENT", "ADVICE_RETURNED", "DISPATCH_INTENT"),
                    listOf("ADVICE_INTENT", "ADVICE_RETURNED", "DISPATCH_INTENT", "REPLY_ACCEPTED"),
                    listOf("DISPATCH_INTENT"), listOf("DISPATCH_INTENT", "REPLY_ACCEPTED"))
            })
            // An unfinished request must be the last one in its run.
            require(groups.values.toList().dropLast(1).all { it.last().stage == "REPLY_ACCEPTED" })
        }
    }

    fun append(rows: List<RelayAttemptEvent>, event: RelayAttemptEvent): List<RelayAttemptEvent> {
        validate(rows)
        require(rows.none { it.run == event.run && rows.lastOrNull()?.run != event.run })
        val retainedRuns = (rows.map { it.run }.distinct() + event.run).distinct().takeLast(MAX_RELAY_HISTORY).toSet()
        return (rows.filter { it.run in retainedRuns } + event).also(::validate)
    }
}
