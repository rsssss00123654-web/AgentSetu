package com.phoneuse.coding

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

@Serializable
internal data class FinalCandidateReceipt(
    val schema: Int, val source_commit: String, val request_id: String, val run_id: Long, val run_attempt: Int,
    val candidate_attempt: Int, val candidate_artifact_id: Long, val patch_sha256: String,
    val review_decision: String, val test_exit: Int,
) {
    fun validate(request: ActionsReceipt, status: ActionsStatus) {
        require(schema == 1 && request.runId == run_id && status.id == run_id && status.runAttempt == run_attempt &&
            request.expectedSha == source_commit && status.sha == source_commit && request.requestId == request_id)
        require(candidate_attempt in 1..2 && candidate_artifact_id > 0 && patch_sha256.matches(Regex("[0-9a-f]{64}")))
        require(review_decision == "ACCEPT" && test_exit == 0)
    }
}

@Serializable
private data class CandidateTestEvidence(val base: String, val digest: String, val test_exit: Int)

internal fun readCandidateArchive(data: ByteArray, expected: Map<String, Int>): Map<String, ByteArray> {
    val entries = mutableMapOf<String, ByteArray>()
    ZipInputStream(ByteArrayInputStream(data)).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            val limit = requireNotNull(expected[entry.name]) { "Unexpected artifact entry" }
            require(!entry.isDirectory && entry.name !in entries)
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = zip.read(buffer)
                if (count < 0) break
                require(count <= limit - output.size()) { "Artifact entry exceeds its limit" }
                output.write(buffer, 0, count)
            }
            entries[entry.name] = output.toByteArray()
        }
    }
    require(entries.keys == expected.keys)
    return entries
}

internal fun verifyCandidatePatch(receipt: FinalCandidateReceipt, data: ByteArray) {
    val archive = readCandidateArchive(data, mapOf("candidate.patch" to 200_000, "evidence.json" to 4096))
    val patch = archive.getValue("candidate.patch")
    val evidence = Json.decodeFromString<CandidateTestEvidence>(archive.getValue("evidence.json").decodeToString())
    require(patch.isNotEmpty() && HostProofProtocol.sha256(patch) == receipt.patch_sha256 &&
        evidence == CandidateTestEvidence(receipt.source_commit, receipt.patch_sha256, receipt.test_exit))
}
