package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.json.*

class AutomaticUiRelayTest {
    @Test fun emptyPollsBackOffButCandidateConfirmationStaysPrompt() {
        assertEquals(listOf(1600L, 2400L, 3200L, 4000L, 4800L, 4800L),
            (0..5).map { relayReplyPollMs(it, false) })
        assertEquals(1600L, relayReplyPollMs(4, true))
    }
    private val planner = RelayEndpoint("com.example.chat","https://chatgpt.com/c/one","Project A","Message","Send","Stop")
    private val developer = planner.copy(link="https://chatgpt.com/c/two",anchor="Codex A")
    private fun loop() = AutomaticUiRelay(RelayConfig(planner,developer,"demo/repo","feat/test","Add tests"))
    private fun reply(req: RelayRequest, decision: String, tests: String = "UNKNOWN") = buildJsonObject {
        put("run",req.run); put("nonce",req.nonce); put("role",req.role.name); put("task",req.task)
        put("attempt",req.attempt); put("decision",decision); put("detail","Fixture report"); put("tests",tests)
    }.toString()
    @Test fun interruptedOrUnknownMarkersRequireExplicitRecovery() {
        for (state in listOf("STARTED", "DISPATCH_INTENT", "REPLY_ACCEPTED",
            "STOPPED_OUTCOME_UNCONFIRMED", "SESSION_TIMEOUT_OUTCOME_UNCONFIRMED", "")) {
            assertTrue(state, relayRequiresRecovery("$state run nonce PLANNER 1 1"))
        }
        assertFalse(relayRequiresRecovery("OWNER_RECONCILED    0 0"))
        assertFalse(relayRequiresRecovery("AI_REPORTED_TERMINAL run nonce REVIEWER 1 1"))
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

    @Test fun planDevelopReviewAndComplete() {
        val l=loop()
        var r=l.next(); assertEquals(RelayRole.PLANNER,r.role); l.accept(r,reply(r,"TASK"))
        r=l.next(); assertEquals(RelayRole.DEVELOPER,r.role); l.accept(r,reply(r,"RESULT","PASSED"))
        r=l.next(); assertEquals(RelayRole.REVIEWER,r.role); l.accept(r,reply(r,"ACCEPT"))
        r=l.next(); assertEquals(2,r.task); l.accept(r,reply(r,"COMPLETE")); assertNotNull(l.terminal)
        assertTrue(runCatching { l.next() }.isFailure)
    }
    @Test fun failedTestsNeverAccepted() {
        val l=loop(); var r=l.next(); l.accept(r,reply(r,"TASK"))
        r=l.next(); l.accept(r,reply(r,"RESULT","FAILED")); r=l.next()
        assertTrue(runCatching { l.accept(r,reply(r,"ACCEPT")) }.isFailure)
    }
    @Test fun termuxRequiresEvidenceFromTheWrapperAndChecksExitConsistency() {
        val l = AutomaticUiRelay(RelayConfig(planner, null, "demo/repo", "feat/test", "Add tests"))
        val plan = l.next()
        l.accept(plan, reply(plan, "TASK"))
        val work = l.next()
        val claimed = reply(work, "RESULT", "PASSED")
        assertTrue(runCatching { l.accept(work, claimed) }.isFailure)
        val fields = Json.parseToJsonElement(claimed).jsonObject
        fun withEvidence(exit: Int) = JsonObject(fields + ("evidence" to buildJsonObject {
            put("base", "a".repeat(40))
            put("digest", "b".repeat(64))
            put("changedFiles", 1)
            put("testExit", exit)
        })).toString()
        assertTrue(runCatching { l.accept(work, withEvidence(1)) }.isFailure)
        assertTrue(runCatching { AutomaticUiRelay.parse(work, withEvidence(0)) }.isFailure)
        assertEquals(0, l.accept(work, withEvidence(0)).termuxEvidence?.testExit)
        assertTrue(l.next().prompt.contains("source: owner-installed Termux wrapper"))
    }
    @Test fun conversationTestStatusRemainsAnAdvisoryClaim() {
        val l = loop()
        val plan = l.next()
        l.accept(plan, reply(plan, "TASK"))
        val work = l.next()
        assertNull(l.accept(work, reply(work, "RESULT", "PASSED")).termuxEvidence)
        assertTrue(l.next().prompt.contains("source: unverified conversation claim"))
    }
    @Test fun staleRepliesAndEditableEchoRejected() {
        val l=loop(); val r=l.next(); val raw=reply(r,"TASK")
        assertNull(AutomaticUiRelay.resultCandidate(r,listOf(PhoneNode(emptyList(),raw,false,true,false,""))))
        l.accept(r,raw); val next=l.next()
        assertTrue(runCatching { l.accept(next,raw) }.isFailure)
        assertTrue(runCatching { l.next() }.isFailure)
    }
    @Test fun correctionIsBounded() {
        val l=loop(); var r=l.next(); l.accept(r,reply(r,"TASK"))
        repeat(2) {
            r=l.next(); assertEquals(it+1,r.attempt); l.accept(r,reply(r,"RESULT","FAILED"))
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
