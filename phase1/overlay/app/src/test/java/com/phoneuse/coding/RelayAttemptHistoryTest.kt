package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class RelayAttemptHistoryTest {
    private fun request(run: String = UUID.randomUUID().toString(), role: RelayRole = RelayRole.DEVELOPER) =
        RelayRequest(run, UUID.randomUUID().toString(), role, 1, 1, "private fixture prompt")

    @Test fun replayAndAcceptWithoutDispatchAreRefusedAndProofSurvivesReadOnlyRecovery() {
        val req = request()
        val result = RelayResponse("RESULT", "private response", "PASSED",
            TermuxEvidence("a".repeat(40), "b".repeat(64), 2, 0, "fixture/repo", "feat/test", "private patch"))
        val intent = RelayAttemptHistory.event(req, "DISPATCH_INTENT")
        val accepted = RelayAttemptHistory.event(req, "REPLY_ACCEPTED", result)
        assertThrows(IllegalArgumentException::class.java) { RelayAttemptHistory.append(emptyList(), accepted) }
        val pending = RelayAttemptHistory.append(emptyList(), intent)
        assertThrows(IllegalArgumentException::class.java) { RelayAttemptHistory.append(pending, intent) }
        assertThrows(IllegalArgumentException::class.java) {
            RelayAttemptHistory.append(pending, RelayAttemptHistory.event(request(req.run), "DISPATCH_INTENT"))
        }
        val saved = RelayAttemptHistory.encode(RelayAttemptHistory.append(pending, accepted))
        assertFalse(saved.contains("private"))
        assertFalse(saved.contains("fixture/repo"))
        val reopened = RelayAttemptHistory.decode(saved)
        assertEquals(0, reopened.last().testExit)
        assertEquals("b".repeat(64), reopened.last().digest)
    }

    @Test fun interleavedRunsAndReusedNoncesAreRejected() {
        val first = request()
        val next = request()
        val result = RelayResponse("BLOCK", "fixture", "UNKNOWN")
        val a = RelayAttemptHistory.event(first, "DISPATCH_INTENT")
        val b = RelayAttemptHistory.event(next, "DISPATCH_INTENT")
        val done = RelayAttemptHistory.event(first, "REPLY_ACCEPTED", result)
        assertThrows(IllegalArgumentException::class.java) { RelayAttemptHistory.encode(listOf(a, b, done)) }
        assertThrows(IllegalArgumentException::class.java) {
            RelayAttemptHistory.encode(listOf(a, done, b.copy(nonce = first.nonce)))
        }
        assertTrue(done.summary().contains(first.nonce))
        assertFalse(done.summary().contains("fixture"))
    }

    @Test fun developerAdviceAndActualDispatchAreSeparateAndHistoryIsBounded() {
        val req = request()
        var rows = emptyList<RelayAttemptEvent>()
        for (stage in listOf("ADVICE_INTENT", "ADVICE_RETURNED", "DISPATCH_INTENT")) {
            rows = RelayAttemptHistory.append(rows, RelayAttemptHistory.event(req, stage))
        }
        assertEquals(listOf("ADVICE_INTENT", "ADVICE_RETURNED", "DISPATCH_INTENT"), rows.map { it.stage })
        for (i in 1..MAX_RELAY_HISTORY) {
            val next = request(role = RelayRole.PLANNER)
            rows = RelayAttemptHistory.append(rows, RelayAttemptHistory.event(next, "DISPATCH_INTENT"))
        }
        assertEquals(MAX_RELAY_HISTORY, rows.map { it.run }.distinct().size)
        assertTrue(rows.none { it.run == req.run })
        assertThrows(Exception::class.java) { RelayAttemptHistory.decode("not-json") }
    }
}
