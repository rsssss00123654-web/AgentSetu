package com.phoneuse.coding

import com.phoneuse.model.InputItem
import com.phoneuse.model.ModelAuth
import com.phoneuse.model.ModelOptions
import com.phoneuse.model.OpenAiResponsesClient
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.TimeUnit

class ProviderTokenCapTest {
    @Test fun tokenCoverageMatchesTheRequestCaps() {
        assertEquals(ProviderTokenCoverage.INPUT_COUNT_AND_OUTPUT_CAP, ProviderKind.OPENAI.tokenCoverage)
        assertEquals(ProviderTokenCoverage.ESTIMATED_INPUT_AND_OUTPUT_CAP, ProviderKind.CLAUDE.tokenCoverage)
        assertEquals(ProviderTokenCoverage.OUTPUT_CAP_ONLY, ProviderKind.OPENROUTER.tokenCoverage)
        assertEquals(ProviderTokenCoverage.OBSERVED_ONLY, ProviderKind.CHATGPT.tokenCoverage)
        assertEquals(ProviderTokenCoverage.OBSERVED_ONLY, ProviderKind.CUSTOM.tokenCoverage)
    }
    private fun auth(server: MockWebServer, plan: Boolean = false) = object : ModelAuth {
        override val baseUrl = server.url("/v1/").toString()
        override val unauthorizedMessage = "fixture"
        override val planUsage = plan
        override suspend fun headers() = mapOf("Authorization" to "Bearer fixture")
        override suspend fun onUnauthorized() = false
    }

    @Test fun apiKeyCountsInputAndSendsProviderOutputCap() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(MockResponse().setBody("""{"object":"response.input_tokens","input_tokens":40}"""))
            server.enqueue(MockResponse().setHeader("Content-Type", "text/event-stream")
                .setBody("event: response.completed\ndata: {\"type\":\"response.completed\",\"response\":{\"output\":[]}}\n\n"))
            val client = OpenAiResponsesClient(auth(server), ModelOptions("fixture", false, "low", strictTurnTokens = 100), OkHttpClient())
            client.next("instructions", listOf(InputItem.UserText("hello")), emptyList())
            val count = server.takeRequest(2, TimeUnit.SECONDS)!!
            val generate = server.takeRequest(2, TimeUnit.SECONDS)!!
            assertEquals("/v1/responses/input_tokens", count.path)
            assertEquals("/v1/responses", generate.path)
            val c = Json.parseToJsonElement(count.body.readUtf8()).jsonObject
            val g = Json.parseToJsonElement(generate.body.readUtf8()).jsonObject
            assertEquals(c["model"], g["model"])
            assertEquals(c["instructions"], g["instructions"])
            assertEquals(c["input"], g["input"])
            assertEquals(c["tools"], g["tools"])
            assertEquals("60", g["max_output_tokens"]!!.jsonPrimitive.content)
            assertFalse("max_output_tokens" in c)
        }
    }

    @Test fun exhaustedCountAndPlanRouteNeverSendCappedGeneration() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(MockResponse().setBody("""{"object":"response.input_tokens","input_tokens":90}"""))
            val options = ModelOptions("fixture", false, "low", strictTurnTokens = 100)
            val client = OpenAiResponsesClient(auth(server), options, OkHttpClient())
            try { client.next("instructions", listOf(InputItem.UserText("hello")), emptyList()); fail("expected refusal") }
            catch (_: IllegalStateException) { }
            assertEquals(1, server.requestCount)
            val plan = OpenAiResponsesClient(auth(server, true), options, OkHttpClient())
            try { plan.next("instructions", listOf(InputItem.UserText("hello")), emptyList()); fail("expected refusal") }
            catch (_: IllegalArgumentException) { }
            assertEquals(1, server.requestCount)
        }
    }
}
