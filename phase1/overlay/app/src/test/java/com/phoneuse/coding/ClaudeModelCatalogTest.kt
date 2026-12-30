package com.phoneuse.coding

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test

class ClaudeModelCatalogTest {
    @Test fun consumesBoundedPagesAtTheSameEndpoint() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""{"data":[{"id":"claude-a"}],"has_more":true,"last_id":"claude-a"}"""))
            server.enqueue(MockResponse().setBody("""{"data":[{"id":"claude-b"}],"has_more":false,"last_id":"claude-b"}"""))
            val catalog = claudeModelCatalog(secureProviderHttp(), "fixture", server.url("/v1/models"))
            assertEquals(listOf("claude-a", "claude-b"), catalog.models)
            assertEquals(CatalogCoverage.COMPLETE_PROVIDER_PAGES, catalog.coverage)
            val first = server.takeRequest()
            assertEquals("/v1/models?limit=100", first.path)
            assertEquals("fixture", first.getHeader("x-api-key"))
            assertEquals("/v1/models?limit=100&after_id=claude-a", server.takeRequest().path)
        }
    }

    @Test fun fifthPageWithMoreResultsReportsPartial() = runBlocking {
        MockWebServer().use { server ->
            repeat(5) { page ->
                val id = "claude-$page"
                server.enqueue(MockResponse().setBody("""{"data":[{"id":"$id"}],"has_more":true,"last_id":"$id"}"""))
            }
            val result = claudeModelCatalog(secureProviderHttp(), "fixture", server.url("/v1/models"))
            assertEquals(5, result.models.size)
            assertEquals(CatalogCoverage.PARTIAL_LIMIT, result.coverage)
            assertEquals(5, server.requestCount)
        }
    }

    @Test fun rejectsRepeatedCursorAndOversizedPayload() = runBlocking {
        MockWebServer().use { server ->
            repeat(2) {
                server.enqueue(MockResponse().setBody("""{"data":[{"id":"claude-a"}],"has_more":true,"last_id":"claude-a"}"""))
            }
            val http = secureProviderHttp()
            val url = server.url("/v1/models")
            assertTrue(runCatching { claudeModelCatalog(http, "fixture", url) }.isFailure)
            assertEquals(2, server.requestCount)
            server.enqueue(MockResponse().setBody(" ".repeat(256 * 1024 + 1)))
            assertTrue(runCatching { claudeModelCatalog(http, "fixture", url) }.isFailure)
            assertEquals(3, server.requestCount)
        }
    }
}
