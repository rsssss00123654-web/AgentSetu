package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.json.*

class AutomaticUiRelayTest {
    @Test fun termuxNonceBindsTimeInVersionSevenIdentity() {
        val timestamp = 1_700_000_000_123L
        val nonce = java.util.UUID.fromString(termuxRequestNonce(timestamp))
        assertEquals(7, nonce.version())
        assertEquals(2, nonce.variant())
        assertEquals(timestamp, nonce.mostSignificantBits ushr 16)
        assertNotEquals(nonce.toString(), termuxRequestNonce(timestamp))
    }

    @Test fun emptyPollsBackOffButCandidateConfirmationStaysPrompt() {
        assertEquals(listOf(1600L, 2400L, 3200L, 4000L, 4800L, 4800L),
            (0..5).map { relayReplyPollMs(it, false) })
        assertEquals(1600L, relayReplyPollMs(4, true))
    }
    private val planner = RelayEndpoint("com.example.chat","https://chatgpt.com/c/one","Project A","Message","Send","Stop")
    private val developer = planner.copy(link="https://chatgpt.com/c/two",anchor="Codex A")
    private fun loop() = AutomaticUiRelay(RelayConfig(planner,developer,"demo/repo","feat/test","Add tests"))
    private fun termuxLoop() = AutomaticUiRelay(
        RelayConfig(planner, null, "demo/repo", "feat/test", "Add tests", shareTermuxPatch = true))
    private fun proof(req: RelayRequest, exit: Int = 0, repository: String = "demo/repo",
                      base: String = "a".repeat(40), digest: String = "b".repeat(64),
                      patch: String = "diff --git a/fixture.txt b/fixture.txt\n--- a/fixture.txt\n+++ b/fixture.txt\n@@ -1 +1 @@\n-old\n+fixture\n") = buildJsonObject {
        put("run", req.run); put("nonce", req.nonce); put("role", req.role.name); put("task", req.task)
        put("attempt", req.attempt); put("decision", "RESULT"); put("detail", "Fixture report")
        put("tests", if (exit == 0) "PASSED" else "FAILED")
        putJsonObject("evidence") {
            put("repository", repository); put("branch", "feat/test"); put("base", base)
            put("digest", digest); put("changedFiles", 1); put("testExit", exit); put("patch", patch)
        }
    }.toString()
    private fun reply(req: RelayRequest, decision: String, tests: String = "UNKNOWN") = buildJsonObject {
        put("run",req.run); put("nonce",req.nonce); put("role",req.role.name); put("task",req.task)
        put("attempt",req.attempt); put("decision",decision); put("detail","Fixture report"); put("tests",tests)
        req.expectedReviewDigest?.let { put("reviewedDigest", it) }
    }.toString()
    @Test fun interruptedOrUnknownMarkersRequireExplicitRecovery() {
        for (state in listOf("STARTED", "DISPATCH_INTENT", "REPLY_ACCEPTED",
            "STOPPED_OUTCOME_UNCONFIRMED", "SESSION_TIMEOUT_OUTCOME_UNCONFIRMED", "")) {
            assertTrue(state, relayRequiresRecovery("$state run nonce PLANNER 1 1"))
        }
        assertFalse(relayRequiresRecovery("OWNER_RECONCILED    0 0"))
        assertFalse(relayRequiresRecovery("AI_REPORTED_TERMINAL 12345678-1234-1234-1234-123456789012 12345678-1234-1234-1234-123456789013 REVIEWER 1 1"))
        assertTrue(relayRequiresRecovery("AI_REPORTED_TERMINAL truncated"))
    }

    @Test fun reconciliationPreservesRunAndTermuxNonceWithoutPersistingArbitraryText() {
        val run = "12345678-1234-1234-1234-123456789012"
        val nonce = "12345678-1234-1234-1234-123456789013"
        val interrupted = "STOPPED_OUTCOME_UNCONFIRMED $run $nonce DEVELOPER 1 1"
        assertTrue(relayRequiresRecovery(interrupted))
        assertEquals(listOf(run, nonce), relayRecoveryIds(interrupted))
        val acknowledged = reconciledRelayMarker(interrupted)
        assertEquals("OWNER_RECONCILED $run $nonce", acknowledged)
        assertFalse(relayRequiresRecovery(acknowledged))
        assertTrue(relayRequiresRecovery("$acknowledged extra fields"))
        assertEquals(listOf(run), relayRecoveryIds("STARTED $run   0 0"))
        assertTrue(relayRecoveryIds("DISPATCH_INTENT invalid $nonce DEVELOPER 1 1").isEmpty())
    }

    @Test fun archiveRetainsBoundedTerminalOrReconciledRunsWithoutReplay() {
        var history = emptyList<String>()
        for (index in 0..MAX_RELAY_HISTORY) {
            val run = "12345678-1234-1234-1234-" + index.toString().padStart(12, '0')
            val marker = "OWNER_RECONCILED $run"
            history = appendRelayHistory(history, marker)
            assertEquals(history, appendRelayHistory(history, marker))
        }
        assertEquals(MAX_RELAY_HISTORY, history.size)
        assertTrue(history.first().endsWith("000000000001"))
        assertTrue(runCatching { appendRelayHistory(history, "STARTED invalid   0 0") }.isFailure)
        assertTrue(runCatching { appendRelayHistory(listOf("corrupt"), history.first()) }.isFailure)
    }
    @Test fun planDevelopReviewAndComplete() {
        val l=termuxLoop()
        var r=l.next(); assertEquals(RelayRole.PLANNER,r.role); l.accept(r,reply(r,"TASK"))
        r=l.next(); assertEquals(RelayRole.DEVELOPER,r.role); l.accept(r,proof(r))
        r=l.next(); assertEquals(RelayRole.REVIEWER,r.role)
        assertEquals("b".repeat(64), r.expectedReviewDigest)
        assertTrue(r.prompt.contains("+fixture"))
        assertTrue(runCatching { l.accept(r, reply(r, "ACCEPT").replace("b".repeat(64), "c".repeat(64))) }.isFailure)
        l.accept(r,reply(r,"ACCEPT"))
        r=l.next(); assertEquals(2,r.task); l.accept(r,reply(r,"COMPLETE")); assertNotNull(l.terminal)
        assertTrue(runCatching { l.next() }.isFailure)
    }
    @Test fun failedTestsNeverAccepted() {
        val l=termuxLoop(); var r=l.next(); l.accept(r,reply(r,"TASK"))
        r=l.next(); l.accept(r,proof(r, exit = 1)); r=l.next()
        assertTrue(runCatching { l.accept(r,reply(r,"ACCEPT")) }.isFailure)
    }
    @Test fun termuxRequiresEvidenceFromTheWrapperAndChecksExitConsistency() {
        val l = AutomaticUiRelay(RelayConfig(planner, null, "demo/repo", "feat/test", "Add tests"))
        val plan = l.next()
        l.accept(plan, reply(plan, "TASK"))
        val work = l.next()
        val claimed = reply(work, "RESULT", "PASSED")
        assertTrue(runCatching { l.accept(work, claimed) }.isFailure)
        val fields = Json.parseToJsonElement(proof(work, exit = 0)).jsonObject
        val inconsistent = JsonObject(fields + ("tests" to JsonPrimitive("FAILED"))).toString()
        assertTrue(runCatching { l.accept(work, inconsistent) }.isFailure)
        assertTrue(runCatching { l.accept(work, proof(work, repository = "wrong/repo")) }.isFailure)
        assertTrue(runCatching { AutomaticUiRelay.parse(work, proof(work)) }.isFailure)
        assertEquals(0, l.accept(work, proof(work)).termuxEvidence?.testExit)
        val review = l.next()
        assertTrue(review.prompt.contains("source: owner-installed Termux wrapper"))
        assertNull(review.expectedReviewDigest)
        l.accept(review, reply(review, "ACCEPT"))
        assertTrue(l.ownerReviewRequired)
    }
    @Test fun conversationTestStatusRemainsAnAdvisoryClaim() {
        val l = loop()
        val plan = l.next()
        l.accept(plan, reply(plan, "TASK"))
        val work = l.next()
        assertNull(l.accept(work, reply(work, "RESULT", "PASSED")).termuxEvidence)
        val review = l.next()
        assertTrue(review.prompt.contains("source: unverified conversation claim"))
        l.accept(review, reply(review, "ACCEPT"))
        assertTrue(l.ownerReviewRequired)
        assertTrue(runCatching { l.next() }.isFailure)
    }
    @Test fun consentWithoutCompletePatchCannotAdvanceAndAdvisoryCorrectionStops() {
        val termux = termuxLoop()
        val plan = termux.next()
        termux.accept(plan, reply(plan, "TASK"))
        val work = termux.next()
        termux.accept(work, proof(work, patch = ""))
        val review = termux.next()
        assertNull(review.expectedReviewDigest)
        termux.accept(review, reply(review, "CORRECT"))
        assertTrue(termux.ownerReviewRequired)
        assertTrue(runCatching { termux.next() }.isFailure)
    }
    @Test fun termuxReceiptCannotChangeBaseOrRepeatDigestOnCorrection() {
        val l=termuxLoop(); var r=l.next(); l.accept(r,reply(r,"TASK"))
        r=l.next(); l.accept(r,proof(r, exit=1)); r=l.next(); l.accept(r,reply(r,"CORRECT"))
        val correction=l.next()
        assertTrue(runCatching { l.accept(correction,proof(correction, digest="c".repeat(64), base="d".repeat(40))) }.isFailure)
        assertTrue(runCatching { l.accept(correction,proof(correction)) }.isFailure)
        assertNotNull(l.accept(correction,proof(correction, digest="c".repeat(64))).termuxEvidence)
    }
    @Test fun onlyOneWholeFencedResultIsAccepted() {
        val l=loop(); val r=l.next(); val raw=reply(r,"TASK")
        val fenced=PhoneNode(emptyList(),"```json\n$raw\n```",false,false,false,"")
        assertEquals(raw, AutomaticUiRelay.resultCandidate(r,listOf(fenced)))
        assertNull(AutomaticUiRelay.resultCandidate(r,listOf(fenced, fenced.copy(path=listOf(1)))))
    }
    @Test fun staleRepliesAndEditableEchoRejected() {
        val l=loop(); val r=l.next(); val raw=reply(r,"TASK")
        assertNull(AutomaticUiRelay.resultCandidate(r,listOf(PhoneNode(emptyList(),raw,false,true,false,""))))
        l.accept(r,raw); val next=l.next()
        assertTrue(runCatching { l.accept(next,raw) }.isFailure)
        assertTrue(runCatching { l.next() }.isFailure)
    }
    @Test fun correctionIsBounded() {
        val l=termuxLoop(); var r=l.next(); l.accept(r,reply(r,"TASK"))
        repeat(2) {
            r=l.next(); assertEquals(it+1,r.attempt); l.accept(r,proof(r, exit=1, digest=if (it == 0) "b".repeat(64) else "c".repeat(64)))
            r=l.next(); l.accept(r,reply(r,"CORRECT"))
        }
        assertNotNull(l.terminal)
    }
    @Test fun ambiguousSameAppAndExternalLinksRejected() {
        assertTrue(runCatching { RelayConfig(planner,planner,"demo/repo","feat/test","Goal").validate() }.isFailure)
        assertTrue(runCatching { planner.copy(link="https://evil.example/c/one").validate() }.isFailure)
        assertTrue(runCatching { RelayConfig(planner,developer,"demo/repo","main","Goal").validate() }.isFailure)
    }
}
