package com.phoneuse.coding

import com.phoneuse.model.*
import com.phoneuse.security.SecretBox
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class MultiProviderEngineTest {
    private val project = ProjectScope("owner/repo", "feature/test", "Synthetic goal")
    private val snapshot = WorkflowSnapshot(runId = "run", version = 0, scope = project)
    private val a = ProviderProfile("a", ProviderKind.GEMINI, "fixture-a")
    private val b = ProviderProfile("b", ProviderKind.GROQ, "fixture-b")
    private val c = ProviderProfile("c", ProviderKind.CLAUDE, "fixture-c")
    private val ids = listOf("a", "b", "c")
    private val expected = TaskProposal("run", 1, "owner/repo", "feature/test", "Edit fixture", "Test passes", "Fixture test")
    private val planText = """{"runId":"run","task":1,"repository":"owner/repo","branch":"feature/test","objective":"Edit fixture","acceptance":"Test passes","testPlan":"Fixture test"}"""
    private fun settings(mode: ProviderMode, selected: List<String> = if (mode == ProviderMode.SINGLE) listOf("a") else ids,
                         maxCalls: Int = 8, maxTokens: Long = 8192) =
        ProviderSettings(profiles = listOf(a, b, c), planner = ProviderRoute(mode, selected),
            reviewer = ProviderRoute(mode, selected), maxCalls = maxCalls, maxObservedTokens = maxTokens)

    private fun lease(response: suspend () -> ModelTurn) = AdapterLease(Phase2ModelAdapter(object : ModelClient {
        override suspend fun next(instructions: String, input: List<InputItem>, tools: List<ToolSpec>,
                                  onTextDelta: (String) -> Unit): ModelTurn {
            assertTrue(tools.isEmpty())
            assertEquals(1, input.size)
            return response()
        }
    }))
    private fun turn(text: String = planText, usage: Usage? = Usage(10, 5)) = ModelTurn(text, emptyList(), usage)
    private fun engine(cfg: ProviderSettings, allowed: Set<String> = ids.toSet(), resolve: (ProviderProfile) -> AdapterLease?) =
        MultiProviderEngine(cfg, ProviderPermit("run", allowed), ProviderResolver { resolve(it) })

    @Test fun catalogSupportsAllRequestedFamilies() {
        assertEquals(18, ProviderKind.entries.size)
        assertEquals("https://freemodel.in/v1/", ProviderProfile("fm", ProviderKind.FREEMODEL, "grok-4.7").endpoint())
        for (kind in ProviderKind.entries) {
            val url = when (kind) {
                ProviderKind.CLOUDFLARE -> "https://api.cloudflare.com/client/v4/accounts/" + "a".repeat(32) + "/ai/v1/"
                else -> if (kind.needsBase) "https://fixture.example/v1/" else ""
            }
            val p = ProviderProfile("fixture", kind, "fixture/model", url)
            p.validate()
            if (!kind.native) assertTrue(p.endpoint().startsWith("https://"))
        }
        ProviderProfile("cf", ProviderKind.CLOUDFLARE, "@cf/meta/llama", "https://api.cloudflare.com/client/v4/accounts/" +
            "b".repeat(32) + "/ai/v1/").validate()
    }

    @Test fun mistralUsesDocumentedModelsAndChatEndpoints() {
        val base = ProviderProfile("mistral", ProviderKind.MISTRAL, "mistral-small").endpoint()
        assertEquals("https://api.mistral.ai/v1/models", base + "models")
        assertEquals("https://api.mistral.ai/v1/chat/completions", base + "chat/completions")
    }

    @Test fun insecureOrCredentialBearingEndpointsRefused() {
        for (url in listOf("http://fixture.example/v1", "https://user:pass@fixture.example/v1",
            "https://fixture.example/v1?key=secret", "https://fixture.example/v1#secret",
            "https://fixture.example/a/../v1")) {
            assertThrows(IllegalArgumentException::class.java) { ProviderProfile("p", ProviderKind.CUSTOM, "m", url).validate() }
        }
        assertThrows(IllegalArgumentException::class.java) {
            ProviderProfile("p", ProviderKind.GROQ, "m", "https://other.example/").validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            ProviderProfile("p", ProviderKind.CLOUDFLARE, "m", "https://other.example/v1").validate()
        }
    }

    @Test fun routeDuplicatesAndAutoSelectionDenied() {
        assertThrows(IllegalArgumentException::class.java) { settings(ProviderMode.PARALLEL, listOf("a","a")).validate() }
        assertThrows(IllegalArgumentException::class.java) { settings(ProviderMode.COMBINED, listOf("a")).validate() }
        assertThrows(IllegalArgumentException::class.java) { ProviderProfile("p", ProviderKind.OPENROUTER, "openrouter/auto").validate() }
    }

    @Test fun disabledProfileCannotBeSelectedByAnyRole() {
        val cfg = settings(ProviderMode.SINGLE).copy(profiles = listOf(a.copy(enabled = false), b, c),
            planner = ProviderRoute(), reviewer = ProviderRoute(), developer = ProviderRoute(profileIds = listOf("a")))
        assertThrows(IllegalArgumentException::class.java) { cfg.validate() }
    }

    @Test fun developerSmartAutoRoutesApprovedTextOnly() = runBlocking {
        val cfg = settings(ProviderMode.SINGLE).copy(developer = ProviderRoute(ProviderMode.SMART_AUTO, listOf("b", "c")))
        val result = engine(cfg) { p -> if (p.id == "b") null else lease { turn("Fixture advice") } }
            .advise(ProviderRole.DEVELOPER, "Fixture task")
        assertEquals("Fixture advice", result.selected)
        assertEquals(listOf("b", "c"), result.attempts.map { it.profileId })
    }

    @Test fun everyRoleUsesItsSavedProfileAndSameBoundedPrompt() = runBlocking {
        val cfg = settings(ProviderMode.SINGLE).copy(
            developer = ProviderRoute(ProviderMode.SINGLE, listOf("b")),
            reviewer = ProviderRoute(ProviderMode.SINGLE, listOf("c")))
        val expectedIds = mapOf(ProviderRole.PLANNER to "a", ProviderRole.DEVELOPER to "b", ProviderRole.REVIEWER to "c")
        for (role in ProviderRole.entries) {
            val expectedId = checkNotNull(expectedIds[role])
            var calls = 0
            val resolver = ProviderResolver { profile ->
                assertEquals(expectedId, profile.id)
                calls++
                AdapterLease(Phase2ModelAdapter(object : ModelClient {
                    override suspend fun next(instructions: String, input: List<InputItem>, tools: List<ToolSpec>,
                                              onTextDelta: (String) -> Unit): ModelTurn {
                        assertEquals(listOf(InputItem.UserText("Role: ${role.name}. Advisory only.\nReply only OK.")), input)
                        assertTrue(tools.isEmpty())
                        return turn("OK")
                    }
                }))
            }
            val result = MultiProviderEngine(cfg, ProviderPermit("run", setOf(expectedId)), resolver)
                .advise(role, "Reply only OK.")
            assertEquals("OK", result.selected)
            assertEquals(expectedId, result.attempts.single().profileId)
            assertEquals(15L, result.usage.getValue(expectedId).observedTokens)
            assertEquals(1, calls)
        }
    }

    @Test fun roleDiagnosticsAreSanitizedAndUnknownDoesNotFallback() = runBlocking {
        val cfg = settings(ProviderMode.FALLBACK)
        var calls = 0
        val e = engine(cfg) { calls++; lease { turn("x".repeat(8001)) } }
        val result = e.advise(ProviderRole.PLANNER, "Fixture task")
        assertNull(result.selected)
        assertEquals(ProviderAttemptState.UNKNOWN, result.attempts.single().state)
        assertEquals(InvalidProviderResponse.TEXT_TOO_LONG.label, result.attempts.single().diagnosticLabel)
        assertTrue(result.usage.getValue("a").unknownUsage)
        assertEquals(1, calls)
        val rejected = engine(settings(ProviderMode.SINGLE)) { lease { throw ModelException(429, "private fixture body") } }
            .advise(ProviderRole.REVIEWER, "Fixture task")
        assertEquals(ProviderHealthStatus.RATE_LIMITED.label, rejected.attempts.single().diagnosticLabel)
        assertFalse(rejected.toString().contains("private fixture body"))
    }

    @Test fun roleAdviceUnknownUsageWithholdsSelection() = runBlocking {
        val result = engine(settings(ProviderMode.SINGLE)) { lease { turn("Fixture advice", null) } }
            .advise(ProviderRole.PLANNER, "Fixture task")
        assertNull(result.selected)
        assertTrue(result.usage.getValue("a").unknownUsage)
    }

    @Test fun singleProviderAndObservedUsage() = runBlocking {
        val r = engine(settings(ProviderMode.SINGLE)) { lease { turn() } }.plan(snapshot)
        assertEquals(expected, r.selected)
        assertEquals(15L, r.usage.getValue("a").observedTokens)
        assertEquals(listOf("a"), r.attempts.map { it.profileId })
    }

    @Test fun fallbackUnavailableThenRateLimitThenSuccess() = runBlocking {
        val e = engine(settings(ProviderMode.FALLBACK)) {
            when (it.id) {
                "a" -> null
                "b" -> lease { throw ModelException(429, "sensitive raw error") }
                else -> lease { turn() }
            }
        }
        val r = e.plan(snapshot)
        assertEquals(expected, r.selected)
        assertEquals(listOf(ProviderAttemptState.UNAVAILABLE, ProviderAttemptState.REJECTED, ProviderAttemptState.SUCCESS),
            r.attempts.map { it.state })
        assertFalse(r.toString().contains("sensitive raw error"))
    }

    @Test fun hardLimitIsTerminalAndSurvivesRestart() = runBlocking {
        val directory = java.nio.file.Files.createTempDirectory("provider-limit").toFile()
        try {
            val cfg = settings(ProviderMode.FALLBACK)
            var calls = 0
            val resolver = ProviderResolver {
                calls++
                lease { throw ModelException(429, "fixture private error", code = "api_key_spend_limit_exceeded") }
            }
            val first = MultiProviderEngine(cfg, ProviderPermit("run", ids.toSet(), true), resolver,
                ProviderUsageJournal(directory)).plan(snapshot)
            assertNull(first.selected)
            assertTrue(first.budgetBlocked)
            assertEquals(ProviderAttemptState.LIMIT_REACHED, first.attempts.single().state)
            assertTrue(first.usage.getValue("a").limitReached)
            assertFalse(first.usage.getValue("a").unknownUsage)
            assertFalse(first.toString().contains("fixture private error"))
            val restarted = MultiProviderEngine(cfg, ProviderPermit("run", ids.toSet(), true), resolver,
                ProviderUsageJournal(directory)).plan(snapshot)
            assertTrue(restarted.budgetBlocked)
            assertEquals(1, calls)
        } finally { directory.deleteRecursively() }
    }

    @Test fun monthlyLimitInParallelWithholdsOtherResult() = runBlocking {
        val r = engine(settings(ProviderMode.PARALLEL, listOf("a", "b"))) { p ->
            lease {
                if (p.id == "a") throw ModelException(400, "You have reached your specified workspace API usage limits")
                turn()
            }
        }.plan(snapshot)
        assertNull(r.selected)
        assertTrue(r.budgetBlocked)
        assertEquals(listOf(ProviderAttemptState.LIMIT_REACHED, ProviderAttemptState.SUCCESS), r.attempts.map { it.state })
    }

    @Test fun providerLimitCodesNeverRateRetry() {
        for (code in listOf("api_key_spend_limit_exceeded", "project_spend_limit_exceeded",
            "organization_spend_limit_exceeded", "enforced_spend_limit_reached", ModelException.PLAN_USAGE_LIMIT)) {
            assertEquals(ProviderHealthStatus.LIMIT_REACHED, providerHealthStatus(429, null, false, code))
            assertNull(CodingRetryPolicy.delayFor(ModelException(429, "fixture", 1000, code)))
        }
        assertEquals(ProviderHealthStatus.UNKNOWN, providerHealthStatus(429, null, true, "project_spend_limit_exceeded"))
        assertEquals(ProviderHealthStatus.RATE_LIMITED, providerHealthStatus(429, null, false, "rate_limit_exceeded"))
    }

    @Test fun ambiguousFailureDoesNotFallbackOrRetry() = runBlocking {
        var count = 0
        val e = engine(settings(ProviderMode.FALLBACK)) { count++; lease { throw ModelException(null, "network") } }
        val first = e.plan(snapshot)
        assertNull(first.selected)
        assertEquals(ProviderAttemptState.UNKNOWN, first.attempts.single().state)
        assertTrue(first.usage.getValue("a").unknownUsage)
        assertTrue(e.plan(snapshot).budgetBlocked)
        assertEquals(1, count)
    }

    @Test fun roleTimeoutIsExplicitUnknownAndNeverFallsBack() = runBlocking {
        val directory = java.nio.file.Files.createTempDirectory("provider-timeout").toFile()
        try {
            var calls = 0
            val cfg = settings(ProviderMode.FALLBACK)
            val journal = ProviderUsageJournal(directory)
            val resolver = ProviderResolver {
                calls++
                lease { throw ProviderRequestTimedOut() }
            }
            val result = MultiProviderEngine(cfg, ProviderPermit("run", ids.toSet()), resolver, journal)
                .advise(ProviderRole.PLANNER, "Fixture task")
            assertNull(result.selected)
            assertEquals(ProviderAttemptState.UNKNOWN, result.attempts.single().state)
            assertTrue(result.attempts.single().timedOut)
            assertTrue(journal.summary("run").getValue("a").unknownUsage)
            val restarted = MultiProviderEngine(cfg, ProviderPermit("run", ids.toSet()), resolver, ProviderUsageJournal(directory))
                .advise(ProviderRole.PLANNER, "Fixture task")
            assertTrue(restarted.budgetBlocked)
            assertEquals(1, calls)
        } finally { directory.deleteRecursively() }
    }

    @Test fun partialOutputWithHttpStatusDoesNotFallback() = runBlocking {
        var count = 0
        val e = engine(settings(ProviderMode.FALLBACK)) { count++; lease { throw ModelException(429, "partial", afterOutput = true) } }
        assertNull(e.plan(snapshot).selected)
        assertEquals(1, count)
    }

    @Test fun missingUsageStopsNextCall() = runBlocking {
        val e = engine(settings(ProviderMode.SINGLE)) { lease { turn(usage = null) } }
        val first = e.plan(snapshot)
        assertEquals(expected, first.selected)
        assertTrue(first.usage.getValue("a").unknownUsage)
        assertTrue(e.plan(snapshot).budgetBlocked)
    }

    @Test fun observedTokenThresholdStopsFurtherCalls() = runBlocking {
        val e = engine(settings(ProviderMode.SINGLE, maxTokens = 15)) { lease { turn() } }
        assertEquals(expected, e.plan(snapshot).selected)
        assertTrue(e.plan(snapshot).budgetBlocked)
    }

    @Test fun parallelActuallyStartsBothAndKeepsOrder() = runBlocking {
        val first = CompletableDeferred<Unit>()
        val second = CompletableDeferred<Unit>()
        val e = engine(settings(ProviderMode.PARALLEL, listOf("a", "b"))) { p ->
            lease {
                if (p.id == "a") { first.complete(Unit); second.await() }
                else { second.complete(Unit); first.await() }
                turn(if (p.id == "a") planText else planText.replace("Edit fixture", "Another task"))
            }
        }
        val r = withTimeout(2_000L) { e.plan(snapshot) }
        assertEquals(expected, r.selected)
        assertEquals(listOf("a", "b"), r.attempts.map { it.profileId })
        assertEquals(2, r.usage.values.sumOf { it.attempts })
    }

    @Test fun parallelBudgetReservedBeforeAnyCall() = runBlocking {
        var count = 0
        val e = engine(settings(ProviderMode.PARALLEL, maxCalls = 2)) { count++; lease { turn() } }
        val r = e.plan(snapshot)
        assertTrue(r.budgetBlocked)
        assertEquals(0, count)
        assertNull(r.selected)
    }

    @Test fun combinedRequiresExactAgreement() = runBlocking {
        val cfg = settings(ProviderMode.COMBINED)
        assertEquals(expected, engine(cfg) { lease { turn() } }.plan(snapshot).selected)
        val disagree = engine(cfg) { p -> lease { turn(if (p.id == "c") planText.replace("Edit fixture", "Other task") else planText) } }
        val r = disagree.plan(snapshot)
        assertNull(r.selected)
        assertEquals(3, r.attempts.size)
    }

    @Test fun combinedRefusesMissingOrMalformedResponse() = runBlocking {
        val e = engine(settings(ProviderMode.COMBINED)) { p ->
            if (p.id == "a") null else lease { turn(if (p.id == "c") "not JSON" else planText) }
        }
        assertNull(e.plan(snapshot).selected)
    }

    @Test fun parallelInvalidScopeNeverSelected() = runBlocking {
        val e = engine(settings(ProviderMode.PARALLEL)) { p ->
            lease { turn(if (p.id == "a") planText.replace("feature/test", "main") else planText) }
        }
        val r = e.plan(snapshot)
        assertNull(r.selected)
        assertEquals(ProviderAttemptState.UNKNOWN, r.attempts.first().state)
    }

    @Test fun permitRequiredForEveryDestinationAndRun() {
        var count = 0
        val e = engine(settings(ProviderMode.PARALLEL), setOf("a")) { count++; lease { turn() } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { e.plan(snapshot) } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { e.plan(snapshot.copy(runId = "other")) } }
        assertEquals(0, count)
    }

    @Test fun cancellationIsNotFallback() = runBlocking {
        var count = 0
        val e = engine(settings(ProviderMode.FALLBACK)) { count++; lease { throw CancellationException("fixture") } }
        try { e.plan(snapshot); fail("expected cancellation") } catch (_: CancellationException) {}
        assertTrue(e.plan(snapshot).budgetBlocked)
        assertEquals(1, count)
    }

    @Test fun reviewerConsensusCannotApproveLiveCheckpoint() = runBlocking {
        val receipt = TaskReceipt("run:1:1", 1, 1)
        val evidence = TaskEvidence(1, 1, receipt.id, true, 1)
        val s = snapshot.copy(phase = WorkflowPhase.REVIEWING, proposal = expected, receipt = receipt, evidence = evidence)
        val e = engine(settings(ProviderMode.COMBINED)) { lease { turn("""{"runId":"run","task":1,"attempt":1,"verdict":"ACCEPT_TASK"}""") } }
        assertEquals(ReviewVerdict.BLOCKED, e.review(s, evidence).selected?.verdict)
    }

    @Test fun factoryCannotInstantiateLiveByDefault() {
        assertThrows(IllegalStateException::class.java) { ProviderAdapterFactory(settings(ProviderMode.SINGLE)) }
        val factory = ProviderAdapterFactory(settings(ProviderMode.SINGLE), liveVerificationApproved = true)
        assertNull(factory.resolve(a)) // missing key; no live request
    }

    @Test fun manualRoleDeadlineIsBoundedAndRequiresApproval() {
        val cfg = settings(ProviderMode.SINGLE)
        assertEquals(30_000L, ProviderAdapterFactory(cfg, liveVerificationApproved = true).requestTimeoutMs)
        assertThrows(IllegalStateException::class.java) { ProviderAdapterFactory.manualRoleTest(cfg, null, false) }
        val roleFactory = ProviderAdapterFactory.manualRoleTest(cfg, null, true)
        assertEquals(90_000L, roleFactory.requestTimeoutMs)
        assertNull(roleFactory.resolve(a))
    }

    @Test fun encryptedStoreRoundTripAndNoPlaintextFallback() {
        var persisted: String? = null
        var plain: String? = null
        val fake = object : SecretBox {
            override fun seal(value: String): String { plain = value; return "opaque-fixture" }
            override fun open(sealed: String): String? = if (sealed == "opaque-fixture") plain else null
        }
        val store = ProviderSettingsStore(fake, { persisted }, { persisted = it; true })
        assertEquals(ProviderSettings(), store.load())
        val cfg = settings(ProviderMode.SINGLE).copy(keys = mapOf("a" to "fixture-secret"))
        store.save(cfg)
        assertEquals("opaque-fixture", persisted)
        assertEquals(cfg, store.load())
        assertFalse(cfg.toString().contains("fixture-secret"))
        persisted = "corrupted"
        assertThrows(IllegalStateException::class.java) { store.load() }
        assertEquals("corrupted", persisted)
    }

    @Test fun offlineSimulationUsesNoRealCredential() = runBlocking {
        val result = ProviderRouteSimulation.run(settings(ProviderMode.FALLBACK).copy(keys = mapOf("a" to "fixture-secret")))
        assertTrue(result.contains("Planner: routed"))
        assertTrue(result.contains("Reviewer: routed"))
        assertTrue(result.contains("REJECTED, SUCCESS"))
        assertFalse(result.contains("fixture-secret"))
    }

    @Test fun credentialWriteFailureDoesNotReportSuccess() {
        val fake = object : SecretBox {
            override fun seal(plain: String) = "opaque"
            override fun open(sealed: String): String? = null
        }
        val store = ProviderSettingsStore(fake, { null }, { false })
        assertThrows(IllegalStateException::class.java) { store.save(ProviderSettings()) }
    }
}
