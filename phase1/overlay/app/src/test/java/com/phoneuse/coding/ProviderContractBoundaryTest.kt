package com.phoneuse.coding

import com.phoneuse.model.Usage
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProviderContractBoundaryTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun catalogContinuationIsExplicitAndUntrustedLinksAreNotFollowed() {
        val raw = """{"data":[{"id":"models/fixture"},{"id":3}],"pagination":{"next":"https://other.invalid/secret"}}"""
        val result = parseProviderCatalog(ProviderKind.CUSTOM, raw)
        assertEquals(listOf("models/fixture"), result.models)
        assertEquals(CatalogCoverage.PARTIAL_UNSUPPORTED_CURSOR, result.coverage)
        assertEquals(CatalogCoverage.PROVIDER_PAGINATION_UNKNOWN,
            parseProviderCatalog(ProviderKind.GROQ, """{"data":[{"id":"fixture"}],"has_more":false}""").coverage)
        assertThrows(Exception::class.java) { parseProviderCatalog(ProviderKind.GROQ, """{"data":{}}""") }
        val account = parseProviderCatalog(ProviderKind.CHATGPT,
            """{"models":[{"slug":"visible","visibility":"list"},{"slug":"hidden","visibility":"hidden"}],"next_cursor":"opaque"}""")
        assertEquals(listOf("visible"), account.models)
        assertEquals(CatalogCoverage.PARTIAL_UNSUPPORTED_CURSOR, account.coverage)
    }

    @Test fun preservesExactCompatibleIdsAndMarksHeaderContinuationPartial() {
        val raw = """{"data":[{"id":"models/fixture"},{"id":"models/fixture"},{"id":"fixture"}]}"""
        assertEquals(listOf("models/fixture", "fixture"), parseProviderCatalog(ProviderKind.CUSTOM, raw).models)
        assertEquals(listOf("fixture"), parseProviderCatalog(ProviderKind.GEMINI, raw).models)
        assertEquals(CatalogCoverage.PARTIAL_UNSUPPORTED_CURSOR,
            parseProviderCatalog(ProviderKind.GROQ, raw, continuationHeader = true).coverage)
        assertEquals(CatalogCoverage.PARTIAL_UNSUPPORTED_CURSOR,
            parseProviderCatalog(ProviderKind.CUSTOM, """{"data":[],"meta":{"continuation_token":"opaque"}}""").coverage)
    }

    @Test fun exactOriginAndTenantPathCheckedBeforeCountingDispatch() {
        val profile = ProviderProfile("p", ProviderKind.CUSTOM, "fixture", "https://example.org/tenant/v1/")
        val meter = ProviderWireMeter(profile)
        meter.record("https://example.org/tenant/v1/chat/completions".toHttpUrl())
        meter.record("https://example.org/tenant/v1/models".toHttpUrl())
        meter.record()
        for (raw in listOf("https://other.invalid/tenant/v1/models", "https://example.org:8443/tenant/v1/models",
            "https://example.org/other/v1/models", "http://example.org/tenant/v1/models")) {
            assertThrows(java.io.IOException::class.java) { meter.record(raw.toHttpUrl()) }
        }
        assertEquals(ProviderWireUsage(1, 1, 1), meter.snapshot())
        repeat(5) { meter.record() }
        assertThrows(java.io.IOException::class.java) { meter.record() }
        assertEquals(8, meter.snapshot().total)
    }

    @Test fun durableJournalSeparatesCachedAncillaryAndUnclassifiedFromBilling() {
        val root = tmp.newFolder()
        val journal = ProviderUsageJournal(root)
        val batch = checkNotNull(journal.reserve("run", listOf("p"), 3, 100))
        journal.finish(batch, listOf(ProviderAttempt("p", ProviderAttemptState.SUCCESS, "fixture",
            Usage(10, 4, 3), wireUsage = ProviderWireUsage(1, 1, 0))))
        val unknown = checkNotNull(journal.reserve("run", listOf("p"), 3, 100))
        journal.finish(unknown, listOf(ProviderAttempt<String>("p", ProviderAttemptState.UNKNOWN,
            wireUsage = ProviderWireUsage(unclassified = 2))))
        val reopened = ProviderUsageJournal(root)
        val before = reopened.summary().getValue("p")
        assertEquals(14L, before.observedTokens)
        assertEquals(3L, before.cachedInputTokens)
        assertEquals(1, before.httpGenerationAttempts)
        assertEquals(1, before.httpAncillaryAttempts)
        assertEquals(2, before.httpUnclassifiedAttempts)
        assertTrue(before.unknownUsage)
        assertThrows(IllegalArgumentException::class.java) { reopened.reconcile(unknown.tickets.single(), 5, "secret") }
        reopened.reconcile(unknown.tickets.single(), 5, "a".repeat(64))
        assertTrue(root.resolve("usage.json").readText().contains("\"ownerEvidenceSha256\":\"" + "a".repeat(64) + "\""))
        assertEquals(5L, reopened.summary().getValue("p").ownerEnteredTokens)
        assertEquals(2, reopened.summary().getValue("p").httpUnclassifiedAttempts)
    }
}
