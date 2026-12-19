package com.phoneuse.coding

import com.phoneuse.model.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SmartProviderSetupTest {
    @get:Rule val temp = TemporaryFolder()
    private val a = ProviderProfile("a", ProviderKind.FREEMODEL, "fixture-a")
    private val b = ProviderProfile("b", ProviderKind.GROQ, "fixture-b")
    private fun config(maxCalls: Int = 8) = ProviderSettings(profiles = listOf(a, b), maxCalls = maxCalls)
    private fun lease(reply: suspend () -> ModelTurn) = AdapterLease(Phase2ModelAdapter(object : ModelClient {
        override suspend fun next(instructions: String, input: List<InputItem>, tools: List<ToolSpec>,
                                  onTextDelta: (String) -> Unit): ModelTurn {
            assertTrue(tools.isEmpty())
            assertEquals(listOf(InputItem.UserText("Reply with the single word OK.")), input)
            return reply()
        }
    }))

    @Test fun prefixSuggestionIsLocalAndAmbiguousKeysAreNotGuessed() {
        assertEquals(ProviderKind.FREEMODEL, SmartProviderSetup.suggest("fm_" + "fixture".repeat(3)))
        assertEquals(ProviderKind.CLAUDE, SmartProviderSetup.suggest("sk-ant-" + "fixture".repeat(3)))
        assertEquals(ProviderKind.OPENROUTER, SmartProviderSetup.suggest("sk-or-v1-" + "fixture".repeat(3)))
        assertNull(SmartProviderSetup.suggest("sk-" + "fixture".repeat(3)))
        assertNull(SmartProviderSetup.suggest("fm_ whitespace fixture"))
    }

    @Test fun discoveryDoesNotNeedARealModelIdOrOtherProviderCredentials() {
        val (settings, profile) = SmartProviderSetup.catalogSettings(ProviderKind.FREEMODEL, "", "synthetic-fixture")
        assertEquals("https://freemodel.in/v1/", profile.endpoint())
        assertEquals(listOf(profile), settings.profiles)
        assertEquals(setOf(profile.id), settings.keys.keys)
        assertTrue(settings.planner.profileIds.isEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            SmartProviderSetup.catalogSettings(ProviderKind.CUSTOM, "http://fixture.example/v1", "fixture")
        }
    }

    @Test fun fallbackPreservesOrderAndDoesNotReplaceConsensus() {
        assertEquals(ProviderRoute(ProviderMode.FALLBACK, listOf("a", "b")),
            SmartProviderSetup.addFallback(ProviderRoute(profileIds = listOf("a")), "b"))
        assertThrows(IllegalArgumentException::class.java) {
            SmartProviderSetup.addFallback(ProviderRoute(ProviderMode.COMBINED, listOf("a", "b")), "c")
        }
    }

    @Test fun diagnosticsNeverTreatGeneric403AsProofOfPayment() {
        assertEquals(ProviderHealthStatus.PERMISSION_DENIED, providerHealthStatus(403, "denied", false))
        assertEquals(ProviderHealthStatus.PAID_ONLY, providerHealthStatus(403, "upgrade_required", false))
        assertEquals(ProviderHealthStatus.INVALID_KEY, providerHealthStatus(401, "bad key", false))
        assertEquals(ProviderHealthStatus.RATE_LIMITED, providerHealthStatus(429, null, false))
        assertEquals(ProviderHealthStatus.MAINTENANCE, providerHealthStatus(503, "scheduled maintenance", false))
        assertEquals(ProviderHealthStatus.UNKNOWN, providerHealthStatus(503, "unavailable", false))
        assertEquals(ProviderHealthStatus.UNKNOWN, providerHealthStatus(429, null, true))
    }

    @Test fun batchTestsOnlyExplicitSelectedProfileAndRecordsUsage() = runBlocking {
        val journal = ProviderUsageJournal(temp.newFolder())
        val result = ProviderHealthTest.run(config(), listOf("b"), ProviderResolver { profile ->
            assertEquals(b, profile)
            lease { ModelTurn("OK", emptyList(), Usage(4, 1)) }
        }, journal)
        assertEquals(listOf(ProviderHealthResult("b", ProviderHealthStatus.WORKING, 5L)), result)
        assertEquals(1, journal.summary().getValue("b").attempts)
        assertFalse(journal.summary().containsKey("a"))
    }

    @Test fun rejectionThenWorkingAndLimitStopsLaterProbes() = runBlocking {
        val journal = ProviderUsageJournal(temp.newFolder())
        val result = ProviderHealthTest.run(config(), listOf("a", "b"), ProviderResolver { profile ->
            if (profile == a) lease { throw ModelException(403, "paid model") }
            else lease { ModelTurn("OK", emptyList(), Usage(4, 1)) }
        }, journal)
        assertEquals(listOf(ProviderHealthStatus.PAID_ONLY, ProviderHealthStatus.WORKING), result.map { it.status })
        val limited = ProviderHealthTest.run(config(1), listOf("a", "b"), ProviderResolver {
            lease { ModelTurn("OK", emptyList(), Usage(1, 1)) }
        }, journal)
        assertEquals(listOf(ProviderHealthStatus.WORKING, ProviderHealthStatus.NOT_TESTED), limited.map { it.status })
    }

    @Test fun unknownUsageStopsRemainingBatch() = runBlocking {
        var resolved = 0
        val result = ProviderHealthTest.run(config(), listOf("a", "b"), ProviderResolver {
            resolved++
            lease { ModelTurn("OK", emptyList(), null) }
        }, ProviderUsageJournal(temp.newFolder()))
        assertEquals(1, resolved)
        assertEquals(listOf(ProviderHealthStatus.WORKING_USAGE_UNKNOWN, ProviderHealthStatus.NOT_TESTED), result.map { it.status })
    }

    @Test fun maintenanceIsDiagnosticButNotSafeToContinue() = runBlocking {
        var resolved = 0
        val result = ProviderHealthTest.run(config(), listOf("a", "b"), ProviderResolver {
            resolved++
            lease { throw ModelException(503, "scheduled maintenance") }
        }, ProviderUsageJournal(temp.newFolder()))
        assertEquals(1, resolved)
        assertEquals(listOf(ProviderHealthStatus.MAINTENANCE, ProviderHealthStatus.NOT_TESTED), result.map { it.status })
    }
}
