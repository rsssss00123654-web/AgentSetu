package com.phoneuse.model

import com.anthropic.models.messages.MessageParam
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.int
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test

class AgentSetuClaudeCapTest {
    private val messages = listOf(MessageParam.ofUser("hi"))

    @Test fun estimateAndOutputCeilingUseSameText() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"input_tokens":100}"""))
            val sdk = ClaudeClient.build("fixture", server.url("/").toString())
            try {
                val params = AgentSetuClaudeCap.params(sdk, "claude-opus-5-5", "system", messages, 512)
                assertEquals(348L, params.maxTokens())
                val req = server.takeRequest()
                assertTrue(req.path!!.endsWith("/messages/count_tokens"))
                val count = Json.parseToJsonElement(req.body.readUtf8()).jsonObject
                val create = Json.parseToJsonElement(com.anthropic.core.jsonMapper().writeValueAsString(params._body())).jsonObject
                for (key in listOf("system", "messages", "model")) assertEquals(count[key], create[key])
                assertEquals(348, create.getValue("max_tokens").jsonPrimitive.int)
                assertFalse(create.containsKey("tools"))
                assertFalse(create.containsKey("cache_control"))
                assertEquals(1, server.requestCount)
            } finally { sdk.close() }
        }
    }

    @Test fun generationSendsOneCappedRequest() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"input_tokens":100}"""))
            val events = listOf(
                """{"type":"message_start","message":{"id":"msg_test","type":"message","role":"assistant","model":"claude-opus-5-5","content":[],"stop_reason":null,"stop_sequence":null,"usage":{"input_tokens":100,"output_tokens":1}}}""",
                """{"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}""",
                """{"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"OK"}}""",
                """{"type":"content_block_stop","index":0}""",
                """{"type":"message_delta","delta":{"stop_reason":"end_turn","stop_sequence":null},"usage":{"output_tokens":8}}""",
                """{"type":"message_stop"}"""
            ).joinToString("") {
                val type = Json.parseToJsonElement(it).jsonObject.getValue("type").jsonPrimitive.content
                "event: $type\ndata: $it\n\n"
            }
            server.enqueue(MockResponse().setHeader("Content-Type", "text/event-stream").setBody(events))
            val sdk = ClaudeClient.build("fixture", server.url("/").toString())
            try {
                val client = ClaudeClient(sdk, ModelOptions("claude-opus-5-5", false, "low", strictTurnTokens = 512))
                val turn = client.next("system", listOf(InputItem.UserText("hi")), emptyList(), {})
                assertEquals("OK", turn.text)
                assertEquals(108, turn.usage!!.inputTokens + turn.usage!!.outputTokens)
                assertTrue(server.takeRequest().path!!.endsWith("/messages/count_tokens"))
                val request = server.takeRequest()
                assertTrue(request.path!!.endsWith("/messages"))
                val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
                assertEquals(348, body.getValue("max_tokens").jsonPrimitive.int)
                assertFalse(body.containsKey("tools"))
                assertEquals(2, server.requestCount)
            } finally { sdk.close() }
        }
    }

    @Test fun insufficientAllocationNeverCreatesMessage() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"input_tokens":500}"""))
            val sdk = ClaudeClient.build("fixture", server.url("/").toString())
            try {
                val client = ClaudeClient(sdk, ModelOptions("claude-opus-5-5", false, "low", strictTurnTokens = 512))
                val result = runCatching { client.next("system", listOf(InputItem.UserText("hi")), emptyList(), {}) }
                assertTrue(result.isFailure)
                assertEquals(1, server.requestCount)
                assertTrue(server.takeRequest().path!!.endsWith("/messages/count_tokens"))
            } finally { sdk.close() }
        }
    }
}
