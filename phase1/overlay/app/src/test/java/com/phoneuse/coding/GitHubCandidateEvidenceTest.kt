package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class GitHubCandidateEvidenceTest {
    private val patch = "fixture patch".encodeToByteArray()
    private val digest = HostProofProtocol.sha256(patch)
    private val source = "a".repeat(40)
    private val request = ActionsReceipt("owner/repo", 7, "feat/test", runId = 42, expectedSha = source)
    private val status = ActionsStatus(42, "completed", "success", source, 3)
    private val proof = FinalCandidateReceipt(1, source, request.requestId, 42, 3, 2, 123, digest, "ACCEPT", 0)

    @Test fun bindsArtifactToExactReviewedRequestRunAttemptAndPatch() {
        proof.validate(request, status)
        assertThrows(IllegalArgumentException::class.java) { proof.validate(request, status.copy(runAttempt = 4)) }
        assertThrows(IllegalArgumentException::class.java) { proof.copy(test_exit = 1).validate(request, status) }
        val details = """{"base":"$source","digest":"$digest","test_exit":0}""".encodeToByteArray()
        verifyCandidatePatch(proof, archive("candidate.patch" to patch, "evidence.json" to details))
        assertThrows(IllegalArgumentException::class.java) {
            verifyCandidatePatch(proof, archive("candidate.patch" to "changed patch".encodeToByteArray(), "evidence.json" to details))
        }
    }

    @Test fun rejectsUnexpectedAndOversizedZipEntries() {
        assertThrows(IllegalArgumentException::class.java) {
            readCandidateArchive(archive("../file" to patch), mapOf("file" to 100))
        }
        assertThrows(IllegalArgumentException::class.java) {
            readCandidateArchive(archive("file" to ByteArray(8193)), mapOf("file" to 8192))
        }
    }

    private fun archive(vararg files: Pair<String, ByteArray>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            for ((name, bytes) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }
}
