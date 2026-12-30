package com.phoneuse.model

import com.phoneuse.auth.PlanModels
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class BoundedModelStreamTest {
    @Test fun limitsSingleLinesAndAccumulatedEventData() {
        val source = modelStreamSource(Buffer().writeUtf8("abcd\nxyz"))
        assertEquals("abcd", source.readBoundedModelLine(4))
        assertEquals("xyz", source.readBoundedModelLine(4))
        assertEquals(null, source.readBoundedModelLine(4))
        assertThrows(IOException::class.java) { Buffer().writeUtf8("abcde\n").readBoundedModelLine(4) }
        val parser = SseParser(maxEventChars = 7)
        parser.feed("data: abc")
        parser.feed("data: xyz")
        assertThrows(IOException::class.java) { parser.feed("data: q") }
    }
    @Test fun modelCatalogsRejectOversizedResponsesBeforeParsing() {
        MockWebServer().use { server ->
            val oversized = "{\"data\":[]}" + " ".repeat(2 * 1024 * 1024)
            val url = server.url("/v1/").toString()
            val client = OkHttpClient()
            server.enqueue(MockResponse().setBody(oversized))
            assertThrows(ModelException::class.java) {
                ChatCompletionsClient.listModels(ChatCompletionsClient.Endpoint(url, "Unauthorized"), "", client)
            }
            server.enqueue(MockResponse().setBody(oversized))
            assertThrows(IOException::class.java) {
                runBlocking { PlanModels.list(client, "fixture", url) }
            }
        }
    }

    @Test fun budgetedAdapterDoesNotRetryRejectedOptionalParameters() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(400)
                .setBody("""{"error":{"message":"stream_options unsupported"}}"""))
            server.enqueue(MockResponse().setResponseCode(500))
            val endpoint = ChatCompletionsClient.Endpoint(server.url("/v1/").toString(), "Unauthorized")
            val client = ChatCompletionsClient(endpoint, "", ModelOptions(
                "fixture", fast = false, effort = "low", allowCompatibilityRetry = false,
            ), OkHttpClient())
            val failure = assertThrows(ModelException::class.java) {
                runBlocking { client.next("Fixture", listOf(InputItem.UserText("Run")), emptyList()) {} }
            }
            assertEquals(400, failure.status)
            assertEquals(1, server.requestCount)
        }
    }

    @Test fun configuredOptionalParametersAreOmittedOnFirstAndOnlyRequest() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":{"message":"fixture"}}"""))
            val endpoint = ChatCompletionsClient.Endpoint(server.url("/v1/").toString(), "Unauthorized")
            val client = ChatCompletionsClient(endpoint, "", ModelOptions(
                "fixture", fast = false, effort = "low", allowCompatibilityRetry = false,
                chatRequestReasoningEffort = false, chatRequestStreamUsage = false,
            ), OkHttpClient())
            assertThrows(ModelException::class.java) {
                runBlocking { client.next("Fixture", listOf(InputItem.UserText("Run")), emptyList()) {} }
            }
            val body = checkNotNull(server.takeRequest(2, java.util.concurrent.TimeUnit.SECONDS)).body.readUtf8()
            assertFalse(body.contains("reasoning_effort"))
            assertFalse(body.contains("stream_options"))
            assertTrue(body.contains("\"stream\":true"))
            assertEquals(1, server.requestCount)
        }
    }

    @Test fun exactLimitCanEndNormally() {
        val source = modelStreamSource(Buffer().writeUtf8("a\nb\n"), limit = 4)
        assertEquals("a", source.readUtf8Line())
        assertEquals("b", source.readUtf8Line())
        assertEquals(null, source.readUtf8Line())
    }

    @Test fun totalBudgetAppliesAcrossLinesAndToUnterminatedInput() {
        val source = modelStreamSource(Buffer().writeUtf8("a\nb\nc"), limit = 4)
        assertEquals("a", source.readUtf8Line())
        assertEquals("b", source.readUtf8Line())
        assertThrows(IOException::class.java) { source.readUtf8Line() }
        val unterminated = modelStreamSource(Buffer().writeUtf8("abcde"), limit = 4)
        assertThrows(IOException::class.java) { unterminated.readUtf8Line() }
    }
}
