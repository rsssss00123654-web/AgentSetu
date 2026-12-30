package com.phoneuse.coding

import com.phoneuse.auth.PlanTokens
import com.phoneuse.auth.PlanRegistration
import com.phoneuse.auth.PlanConfig
import com.phoneuse.model.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AdvancedReuseTest {
    @Test fun replacingOrClearingOneProfileKeyPreservesRoutingAndOtherKeys() {
        val a = ProviderProfile("a", ProviderKind.OPENAI, "fixture")
        val b = a.copy(id = "b")
        val original = ProviderSettings(profiles = listOf(a, b), keys = mapOf("a" to "first", "b" to "second"),
            planner = ProviderRoute(ProviderMode.FALLBACK, listOf("a", "b")))
        val edited = original.withProfileKey(a, "replacement")
        assertEquals(mapOf("a" to "replacement", "b" to "second"), edited.keys)
        assertEquals(original.planner, edited.planner)
        assertEquals(mapOf("b" to "second"), edited.withProfileKey(a, "").keys)
        assertThrows(IllegalArgumentException::class.java) { edited.withProfileKey(a.copy(model = "other"), "fixture") }
        assertThrows(IllegalArgumentException::class.java) { edited.withProfileKey(a, "invalid key") }
    }
    @Test fun credentialsRemainBoundToExactDestinationAndKeyAcrossCopies() {
        val a = ProviderProfile("a", ProviderKind.CUSTOM, "fixture", "https://example.org/tenant1/v1/")
        val legacy = ProviderSettings(profiles = listOf(a), keys = mapOf("a" to "fixture-key"))
        legacy.validate()
        assertFalse(legacy.credentialApproved(a))
        assertThrows(IllegalStateException::class.java) { legacy.keyFor(a) }
        val bound = legacy.withProfileKey(a, "fixture-key")
        assertEquals("fixture-key", bound.keyFor(a))
        val other = a.copy(baseUrl = "https://example.org/tenant2/v1/")
        assertThrows(IllegalArgumentException::class.java) { bound.copy(profiles = listOf(other)).validate() }
        assertThrows(IllegalArgumentException::class.java) { bound.copy(keys = mapOf("a" to "swapped")).validate() }
        val changedModel = a.copy(model = "second")
        assertEquals("fixture-key", bound.copy(profiles = listOf(changedModel)).keyFor(changedModel))
        assertTrue(bound.withoutKeys().credentialBindings.isEmpty())
    }
    @get:Rule val tmp = TemporaryFolder()
    private val scope = ProjectScope("fixture/repo", "fixture", "Synthetic project")
    private val profile = ProviderProfile("profile", ProviderKind.GROQ, "fixture-model")
    private fun journal(dir: File = tmp.newFolder()) = ProviderUsageJournal(dir)

    @Test fun planAccountStatusUsesScopeAndExpiry() {
        val token = PlanTokens("fixture", "fixture", "fixture", "fixture", 1500, listOf(PlanConfig.PLAN_SCOPE))
        assertEquals(PlanStatus.SIGNED_OUT, planStatus(null, 1000))
        assertEquals(PlanStatus.NO_PLAN_SCOPE, planStatus(token.copy(scopes = emptyList()), 1000))
        assertEquals(PlanStatus.READY, planStatus(token, 1000))
        assertEquals(PlanStatus.REFRESH_REQUIRED, planStatus(token, 1400))
    }

    @Test fun accountSelectionIsStableAndDoesNotExposeRegistrationIdentity() {
        val a = PlanRegistration("oaiapp_fixture_one", "subject_one", "private@example.invalid")
        val b = PlanRegistration("oaiapp_fixture_two", "subject_two", "other@example.invalid")
        val choices = planAccountChoices(listOf(a, b))
        assertEquals(2, choices.map { it.key }.distinct().size)
        assertEquals(choices.first().key, planAccountChoices(listOf(b, a)).last().key)
        assertFalse(choices.toString().contains("oaiapp_"))
        assertFalse(choices.toString().contains("@"))
        assertEquals("Registered account 1", choices.first().label)
    }

    @Test fun catalogIsValidatedAndNotAutomaticallySelected() = runBlocking {
        val loader = ModelDiscovery(ModelCatalogLoader { ModelCatalog(listOf("valid/model", "valid/model", "openrouter/auto",
            "bad model", "embed-embedding", "@cf/meta/model", "x".repeat(161)), CatalogCoverage.PROVIDER_PAGINATION_UNKNOWN) })
        val result = loader.discover(profile)
        assertEquals(listOf("valid/model", "@cf/meta/model"), result.models)
        assertEquals(CatalogCoverage.PROVIDER_PAGINATION_UNKNOWN, result.coverage)
        assertEquals("fixture-model", profile.model)
    }

    @Test fun optionalCompatibilityParametersCannotWeakenCappedRoutes() {
        val custom = ProviderProfile("a", ProviderKind.CUSTOM, "chat-model", "https://example.org/v1/",
            chatRequestReasoningEffort = true, chatRequestStreamUsage = false)
        custom.validate()
        assertTrue(custom.configurableChatParameters)
        for (kind in listOf(ProviderKind.OPENAI, ProviderKind.CLAUDE, ProviderKind.GROQ, ProviderKind.OPENROUTER)) {
            assertThrows(IllegalArgumentException::class.java) {
                ProviderProfile("a", kind, "chat-model", chatRequestStreamUsage = false).validate()
            }
        }
    }

    @Test fun catalogReportsPartialRatherThanSilentlyDroppingModels() = runBlocking {
        val discovery = ModelDiscovery(ModelCatalogLoader {
            ModelCatalog((1..501).map { "chat-model-$it" }, CatalogCoverage.COMPLETE_PROVIDER_PAGES)
        })
        val result = discovery.discover(profile)
        assertEquals(500, result.models.size)
        assertEquals(CatalogCoverage.PARTIAL_LIMIT, result.coverage)
    }

    @Test fun modelDiscoveryLiveGateDefaultsClosed() {
        assertThrows(IllegalStateException::class.java) { ModelDiscovery.prepare(ProviderSettings()) }
    }

    @Test fun journalPersistsReservationsAcrossInstances() {
        val dir = tmp.newFolder()
        val first = journal(dir)
        val batch = checkNotNull(first.reserve("run", listOf("a","b"), 4, 100))
        assertNull(journal(dir).reserve("run", listOf("c"), 4, 100))
        assertTrue(journal(dir).summary("run").getValue("a").unknownUsage)
        first.finish(batch, listOf(
            ProviderAttempt("a", ProviderAttemptState.SUCCESS, "fixture", Usage(10,5)),
            ProviderAttempt<String>("b", ProviderAttemptState.REJECTED)))
        val saved = journal(dir).summary("run")
        assertEquals(15L, saved.getValue("a").observedTokens)
        assertFalse(saved.getValue("a").unknownUsage)
        assertNotNull(journal(dir).reserve("run", listOf("c"), 4, 100))
    }

    @Test fun unresolvedProfileUsageBlocksFreshRunsInTheSameJournal() {
        val directory = tmp.newFolder()
        val journal = journal(directory)
        val pending = checkNotNull(journal.reserve("first", listOf("a"), 4, 100))
        assertNull(journal(directory).reserve("second", listOf("a"), 4, 100))
        journal.finish(pending, listOf(ProviderAttempt<String>("a", ProviderAttemptState.UNKNOWN)))
        assertNull(journal(directory).reserve("third", listOf("a"), 4, 100))
        assertNotNull(journal(directory).reserve("third", listOf("b"), 4, 100))
    }

    @Test fun sharedJournalMigratesOnceAndReconcilesOnlyCompletedUnknownUsage() {
        val root = tmp.newFolder()
        val old = journal(File(root, "agentsetu-real-chat-usage"))
        val unknown = checkNotNull(old.reserve("old", listOf("a"), 4, 100))
        old.finish(unknown, listOf(ProviderAttempt<String>("a", ProviderAttemptState.UNKNOWN)))
        val shared = ProviderUsageJournal.live(root)
        assertNull(shared.reserve("next", listOf("a"), 4, 100))
        val pending = checkNotNull(shared.reserve("pending", listOf("b"), 4, 100))
        assertThrows(IllegalStateException::class.java) { shared.reconcile(pending.tickets.single(), 1) }
        val entry = shared.unresolvedUsage().single()
        shared.reconcile(entry.ticket, 37, "a".repeat(64))
        val reopened = ProviderUsageJournal.live(root)
        assertEquals(37L, reopened.summary().getValue("a").observedTokens)
        assertEquals(37L, reopened.summary().getValue("a").ownerEnteredTokens)
        assertTrue(reopened.unresolvedUsage().isEmpty())
        assertNotNull(reopened.reserve("next", listOf("a"), 4, 100))
    }


    @Test fun crashStaleStagingSlotIsNotReplayedAndProviderUsageKeepsProvenance() {
        val dir = tmp.newFolder()
        val j = journal(dir)
        val first = checkNotNull(j.reserve("first", listOf("a"), 4, 1000))
        j.finish(first, listOf(ProviderAttempt("a", ProviderAttemptState.SUCCESS, "fixture", Usage(12, 3))))
        val stale = File(dir, "usage.pending")
        stale.writeText("incomplete crash data")
        val next = checkNotNull(j.reserve("next", listOf("b"), 4, 1000))
        assertFalse(stale.exists())
        j.finish(next, listOf(ProviderAttempt<String>("b", ProviderAttemptState.UNKNOWN)))
        j.reconcile(next.tickets.single(), 7)
        assertEquals(15L, j.summary().getValue("a").observedTokens)
        assertEquals(0L, j.summary().getValue("a").ownerEnteredTokens)
        assertEquals(7L, j.summary().getValue("b").ownerEnteredTokens)
        assertEquals(1, j.summary().getValue("b").ownerEnteredAttempts)
        assertTrue(j.unresolvedUsage().isEmpty())
    }

    @Test fun liveLedgerRecoversOrphanedReservationsButPreservesActiveOnes() {
        val root = tmp.newFolder()
        val old = journal(File(root, "agentsetu-live-usage"))
        val orphan = checkNotNull(old.reserve("orphan", listOf("a"), 4, 100))
        val live = ProviderUsageJournal.live(root)
        assertEquals(orphan.tickets.single(), live.unresolvedUsage().single().ticket)
        val active = checkNotNull(live.reserve("active", listOf("b"), 4, 100))
        val reopened = ProviderUsageJournal.live(root)
        assertEquals(1, reopened.unresolvedUsage().size)
        assertThrows(IllegalStateException::class.java) { reopened.reconcile(active.tickets.single(), 0) }
        reopened.reconcile(orphan.tickets.single(), 37, "b".repeat(64))
        assertThrows(IllegalStateException::class.java) { live.reconcile(orphan.tickets.single(), 50) }
        assertEquals(37L, live.summary().getValue("a").observedTokens)
    }

    @Test fun dailyBudgetAndRetentionSurviveFreshRuns() {
        val root = tmp.newFolder()
        val day = 86_400_000L
        var now = 50 * day
        val live = ProviderUsageJournal.live(root) { now }
        val first = checkNotNull(live.reserve("first", listOf("a"), 4, 100))
        live.finish(first, listOf(ProviderAttempt("a", ProviderAttemptState.SUCCESS,
            "fixture", Usage(1_000_000, 0))))
        assertNull(live.reserve("second", listOf("a"), 4, 100))
        assertNull(live.reserve("second", listOf("new-profile"), 4, 100))
        now += day
        val orphan = checkNotNull(live.reserve("old", listOf("b"), 4, 100))
        live.finish(orphan, listOf(ProviderAttempt<String>("b", ProviderAttemptState.UNKNOWN)))
        now += day
        val tomorrow = checkNotNull(live.reserve("second", listOf("a"), 4, 100))
        live.finish(tomorrow, listOf(ProviderAttempt<String>("a", ProviderAttemptState.REJECTED)))
        now += 31 * day
        assertNotNull(live.reserve("recent", listOf("a"), 4, 100))
        assertEquals(1, live.summary().getValue("a").attempts)
        assertEquals(orphan.tickets.single(), live.unresolvedUsage().single().ticket)
    }

    @Test fun clockRollbackAfterRetentionCannotResetLiveAdmission() {
        val root = tmp.newFolder()
        val day = 86_400_000L
        var now = 100 * day
        val live = ProviderUsageJournal.live(root) { now }
        val first = checkNotNull(live.reserve("first", listOf("a"), 4, 100))
        live.finish(first, listOf(ProviderAttempt("a", ProviderAttemptState.SUCCESS, "fixture", Usage(7, 3))))
        val original = now
        now += 31 * day
        val later = checkNotNull(live.reserve("later", listOf("b"), 4, 100))
        live.finish(later, listOf(ProviderAttempt<String>("b", ProviderAttemptState.REJECTED)))
        assertFalse(live.summary().containsKey("a"))
        now = original
        assertNull(live.reserve("rollback", listOf("c"), 4, 100))
        assertNotNull(live.summary()["b"])
        now += 31 * day
        assertNotNull(live.reserve("recovered", listOf("c"), 4, 100))
    }

    @Test fun dailyAttemptLimitCountsAcrossProfilesAndReservesBatchesAtomically() {
        val live = ProviderUsageJournal.live(tmp.newFolder()) { 86_400_000L }
        repeat(ProviderUsageJournal.DAILY_ATTEMPTS - 1) { index ->
            val profile = "profile-$index"
            val batch = checkNotNull(live.reserve("run-$index", listOf(profile), 4, 100))
            live.finish(batch, listOf(ProviderAttempt<String>(profile, ProviderAttemptState.REJECTED)))
        }
        assertNull(live.reserve("oversized-batch", listOf("new-a", "new-b"), 4, 100))
        assertNotNull(live.reserve("last", listOf("new-a"), 4, 100))
        assertNull(live.reserve("exhausted", listOf("new-b"), 4, 100))
    }

    @Test fun unresolvedUsageFollowsTheDestinationAcrossProfileReplacement() {
        val live = ProviderUsageJournal.live(tmp.newFolder()) { 86_400_000L }
        val original = ProviderProfile("original", ProviderKind.CUSTOM, "model-a", "https://api.example/v1/")
        val replacement = original.copy(id = "replacement", model = "model-b", baseUrl = "https://api.example/other/")
        val separate = original.copy(id = "separate", baseUrl = "https://other.example/v1/")
        val first = checkNotNull(live.reserve("first", listOf(original.id), 4, 100,
            ProviderSettings(profiles = listOf(original)).usageScopes()))
        val now = ProviderSettings(profiles = listOf(replacement, separate)).usageScopes()
        assertNull(live.reserve("second", listOf(replacement.id), 4, 100, now))
        assertNotNull(live.reserve("separate", listOf(separate.id), 4, 100, now))
        live.finish(first, listOf(ProviderAttempt<String>(original.id, ProviderAttemptState.UNKNOWN)))
        assertNull(live.reserve("second", listOf(replacement.id), 4, 100, now))
        live.reconcile(first.tickets.single(), 13, "c".repeat(64))
        assertNotNull(live.reserve("second", listOf(replacement.id), 4, 100, now))
    }

    @Test fun unmatchedLegacyUnknownBlocksNewDestinationsUntilReconciled() {
        val live = ProviderUsageJournal.live(tmp.newFolder()) { 86_400_000L }
        val pending = checkNotNull(live.reserve("legacy", listOf("deleted"), 4, 100))
        live.finish(pending, listOf(ProviderAttempt<String>("deleted", ProviderAttemptState.UNKNOWN)))
        val scope = mapOf("new" to "a".repeat(64))
        assertNull(live.reserve("next", listOf("new"), 4, 100, scope))
        live.reconcile(pending.tickets.single(), 1, "d".repeat(64))
        assertNotNull(live.reserve("next", listOf("new"), 4, 100, scope))
    }

    @Test fun liveBillingRequiresAnExactDistinctEvidenceDigest() {
        val j = ProviderUsageJournal.live(tmp.newFolder()) { 86_400_000L }
        val a = checkNotNull(j.reserve("first", listOf("a"), 4, 100))
        val b = checkNotNull(j.reserve("second", listOf("b"), 4, 100))
        j.markUnknown(a); j.markUnknown(b)
        assertThrows(IllegalArgumentException::class.java) { j.reconcile(a.tickets.single(), 0) }
        j.reconcile(a.tickets.single(), 0, "a".repeat(64))
        assertThrows(IllegalArgumentException::class.java) { j.reconcile(b.tickets.single(), 0, "a".repeat(64)) }
        assertEquals(b.tickets.single(), j.unresolvedUsage().single().ticket)
        j.reconcile(b.tickets.single(), 2, "b".repeat(64))
        assertTrue(j.unresolvedUsage().isEmpty())
    }

    @Test fun providerLimitSurvivesNewRunAndProfileForCurrentUtcDay() {
        val day = 86_400_000L
        var now = day
        val j = ProviderUsageJournal.live(tmp.newFolder()) { now }
        val scope = mapOf("a" to "a".repeat(64), "b" to "a".repeat(64), "c" to "c".repeat(64))
        val a = checkNotNull(j.reserve("first", listOf("a"), 4, 100, scope))
        j.finish(a, listOf(ProviderAttempt<String>("a", ProviderAttemptState.LIMIT_REACHED)))
        assertNull(j.reserve("new-run", listOf("b"), 4, 100, scope))
        assertNotNull(j.reserve("other", listOf("c"), 4, 100, scope))
        now += day
        assertNotNull(j.reserve("next-day", listOf("b"), 4, 100, scope))
    }

    @Test fun journalRejectsDuplicateFinishAndWrongIdentity() {
        val j = journal()
        val b = checkNotNull(j.reserve("run", listOf("a"), 2, 10))
        assertThrows(IllegalStateException::class.java) {
            j.finish(b, listOf(ProviderAttempt<String>("wrong", ProviderAttemptState.UNKNOWN))) }
        j.finish(b, listOf(ProviderAttempt("a", ProviderAttemptState.SUCCESS, "fixture", Usage(10,1))))
        assertThrows(IllegalStateException::class.java) {
            j.finish(b, listOf(ProviderAttempt("a", ProviderAttemptState.SUCCESS, "fixture", Usage(10,1)))) }
        assertNull(j.reserve("run", listOf("a"), 2, 10))
    }

    @Test fun journalFreezesLimitsAndBlocksUnknownUsage() {
        val j = journal()
        val b = checkNotNull(j.reserve("run", listOf("a"), 4, 100))
        j.finish(b, listOf(ProviderAttempt("a", ProviderAttemptState.SUCCESS, "fixture", Usage(1,1))))
        assertNull(j.reserve("run", listOf("b"), 5, 100))
        val next = checkNotNull(j.reserve("run", listOf("b"), 4, 100))
        j.finish(next, listOf(ProviderAttempt("b", ProviderAttemptState.SUCCESS, "fixture", null)))
        assertNull(j.reserve("run", listOf("c"), 4, 100))
    }

    @Test fun journalCorruptionFailsClosed() {
        val dir = tmp.newFolder()
        val j = journal(dir)
        File(dir, "usage.json").writeText("corrupt")
        assertThrows(IllegalArgumentException::class.java) { j.reserve("run", listOf("a"), 4, 100) }
        assertEquals("corrupt", File(dir, "usage.json").readText())
    }

    @Test fun safeToolRegistryBlocksPhoneAndWrongScope() {
        val s = WorkflowStore(tmp.newFolder()).create(scope, "run")
        val valid = InputItem.FunctionCall("fixture", "coding_status", "{}")
        assertEquals(setOf("coding_status", "coding_checkpoint_count"), CodingReadTools.specs.map { it.name }.toSet())
        assertTrue(CodingReadTools.execute(s, s.runId, s.version, valid).containsKey("phase"))
        for (call in listOf(valid.copy(name = "shell"), valid.copy(name = "send_sms"), valid.copy(argumentsJson = """{"path":"other"}"""))) {
            assertThrows(IllegalArgumentException::class.java) { CodingReadTools.execute(s, s.runId, s.version, call) }
        }
        assertThrows(IllegalArgumentException::class.java) { CodingReadTools.execute(s, "other", s.version, valid) }
        assertThrows(IllegalArgumentException::class.java) { CodingReadTools.execute(s, s.runId, s.version + 1, valid) }
    }

    @Test fun boundedRunnerStopsAtApprovalAndRequiresManualAction() = runBlocking {
        val core = CodingOrchestrator(WorkflowStore(tmp.newFolder()))
        val controller = CoroutineWorkflowController(core)
        val start = controller.start(scope.copy(maxTasks = 1, requireMockApproval = true))
        val runner = AutoMockRunner(controller)
        val waiting = runner.run(start)
        assertEquals(WorkflowPhase.AWAITING_APPROVAL, waiting.phase)
        assertNull(waiting.receipt)
        val approved = controller.approve(waiting.runId, waiting.version, checkNotNull(waiting.approval).id)
        assertEquals(WorkflowPhase.COMPLETED, runner.run(approved).phase)
    }

    @Test fun automaticRunnerStopsAfterEmergencyStopAndNeverTargetsNewRun() = runBlocking {
        val core = CodingOrchestrator(WorkflowStore(tmp.newFolder()))
        val controller = CoroutineWorkflowController(core)
        val start = controller.start(scope)
        controller.stop(start.runId)
        assertEquals(WorkflowPhase.STOPPED, AutoMockRunner(controller).run(start).phase)
        val next = controller.start(scope)
        assertThrows(IllegalStateException::class.java) { core.stepExpected(start.runId, start.version) }
        assertEquals(next, core.snapshot())
    }

    @Test fun previousProjectHistoryIsArchivedWithoutUntrustedEvents() {
        val dir = tmp.newFolder()
        val store = WorkflowStore(dir)
        val old = store.create(scope, "old")
        val changed = store.transition(old, "unexpected private message", old.copy(phase = WorkflowPhase.FAILED))
        assertEquals(WorkflowPhase.FAILED, changed.phase)
        store.create(scope.copy(goal = "New goal"), "new")
        val history = WorkflowStore(dir).history()
        assertEquals(listOf("new", "old"), history.map { it.runId })
        assertEquals("Synthetic project", history.last().goal)
        assertTrue("[redacted]" in history.last().events)
        assertFalse(history.last().events.any { it.contains("private message") })
    }

    @Test fun corruptArchiveCannotReplaceTerminalRun() {
        val dir = tmp.newFolder()
        val store = WorkflowStore(dir)
        val old = store.create(scope, "old")
        store.stopCurrent(old.runId)
        File(dir, "project-history.json").writeText("corrupt")
        assertThrows(IllegalArgumentException::class.java) { store.create(scope, "new") }
        assertEquals("old", store.load()?.runId)
    }

    @Test fun streamBoundedSanitizedAndIgnoresLateChunks() {
        val counts = mutableListOf<Int>()
        val text = mutableListOf<String>()
        val preview = ModelStreamPreview({ counts.add(it) }, { text.add(it) })
        preview.delta("abc\u0000")
        preview.delta("x".repeat(10_000))
        preview.close()
        preview.delta("late")
        assertEquals(listOf(4, 8000), counts)
        assertFalse(text.first().contains('\u0000'))
        assertTrue(text.last().length <= 8000)
    }

    @Test fun retryClassifiesOnlyDefinite429() {
        assertNotNull(CodingRetryPolicy.delayFor(ModelException(429, "fixture", retryAfterMs = 1000)))
        assertNull(CodingRetryPolicy.delayFor(ModelException(429, "fixture", afterOutput = true)))
        assertNull(CodingRetryPolicy.delayFor(ModelException(null, "fixture")))
        assertNull(CodingRetryPolicy.delayFor(ModelException(429, "fixture", code = "insufficient_quota")))
        assertNull(CodingRetryPolicy.delayFor(ModelException(429, "fixture", retryAfterMs = 60_000)))
        assertNull(CodingRetryPolicy.delayFor(ModelException(503, "fixture")))
    }

    @Test fun singleRetryRequiresExplicitPermitAndChargesBothAttempts() = runBlocking {
        val cfg = ProviderSettings(profiles = listOf(profile), planner = ProviderRoute(ProviderMode.SINGLE, listOf(profile.id)))
        var invoked = 0
        var waited = 0
        val resolver = ProviderResolver {
            AdapterLease(Phase2ModelAdapter(object : ModelClient {
                override suspend fun next(instructions: String, input: List<InputItem>, tools: List<ToolSpec>,
                                          onTextDelta: (String) -> Unit): ModelTurn {
                    invoked++
                    throw ModelException(429, "fixture")
                }
            }))
        }
        val snapshot = WorkflowSnapshot(runId = "run", version = 0, scope = scope)
        val store = journal()
        val engine = MultiProviderEngine(cfg, ProviderPermit("run", setOf(profile.id), allowSingleRateRetry = true),
            resolver, store, waitForRetry = { waited++ })
        val result = engine.plan(snapshot)
        assertEquals(2, invoked)
        assertEquals(1, waited)
        assertEquals(2, result.usage.getValue(profile.id).attempts)
        assertNull(result.selected)
    }

    @Test fun offlineSimulationUsageRemainsSeparateAndPersists() = runBlocking {
        val cfg = ProviderSettings(profiles = listOf(profile), planner = ProviderRoute(ProviderMode.SINGLE, listOf(profile.id)),
            reviewer = ProviderRoute(ProviderMode.SINGLE, listOf(profile.id)))
        val dir = tmp.newFolder()
        ProviderRouteSimulation.run(cfg, journal(dir))
        ProviderRouteSimulation.run(cfg, journal(dir))
        assertEquals(4, journal(dir).summary().getValue(profile.id).attempts)
    }
}
