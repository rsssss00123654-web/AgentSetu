package com.phoneuse.coding

import com.phoneuse.model.AgentSetuChatOutputCap
import com.phoneuse.model.AgentSetuOpenRouterSpend
import com.phoneuse.model.ChatCompletionsClient
import com.phoneuse.model.InputItem
import com.phoneuse.model.ModelException
import com.phoneuse.model.ModelOptions
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class ChatProviderCapTest {
    private val base = "https://openrouter.ai/api/v1/"
    private val cappedKey = """{"data":{"limit":10,"limit_remaining":1.25,"include_byok_in_limit":true,"is_management_key":false,"is_provisioning_key":false}}"""
    private fun json(raw: String) = Json.parseToJsonElement(raw).jsonObject

    @Test fun supportedCapsHaveExactWireFieldsAndNoOtherEndpoints() {
        val endpoints = mapOf(
            "https://api.groq.com/openai/v1/" to "max_completion_tokens",
            "https://api.cerebras.ai/v1/" to "max_completion_tokens",
            "https://api.deepseek.com/" to "max_tokens",
            base to "max_tokens"
        )
        endpoints.forEach { (url, field) ->
            val client = ChatCompletionsClient(ChatCompletionsClient.Endpoint(url, "fixture"), "fixture",
                ModelOptions("fixture", false, "low", chatOutputCap = AgentSetuChatOutputCap(url, 100)), OkHttpClient())
            val body = json(client.body("system", listOf(InputItem.UserText("hello")), emptyList(), null))
            assertEquals("100", body[field]!!.jsonPrimitive.content)
            assertFalse((if (field == "max_tokens") "max_completion_tokens" else "max_tokens") in body)
            if (url == base) {
                assertEquals("true", body["provider"]!!.jsonObject["require_parameters"]!!.jsonPrimitive.content)
                assertEquals("false", body["provider"]!!.jsonObject["allow_fallbacks"]!!.jsonPrimitive.content)
            } else assertFalse("provider" in body)
        }
        assertTrue(runCatching { AgentSetuChatOutputCap("https://example.invalid/", 100) }.isFailure)
        assertTrue(runCatching { AgentSetuChatOutputCap(base, 15) }.isFailure)
    }

    @Test fun keyGateRejectsUncappedExhaustedOrUnverifiableMetadata() {
        assertTrue(AgentSetuOpenRouterSpend.available(cappedKey))
        listOf("{}", cappedKey.replace("1.25", "0"), cappedKey.replace("1.25", "11"),
            cappedKey.replace("1.25", "null"), cappedKey.replace(":10,", ":null,"),
            cappedKey.replace("true", "false"), cappedKey.replace("1.25", "\"1.25\""),
            cappedKey.replace("false", "true")).forEach {
            assertFalse(AgentSetuOpenRouterSpend.available(it))
        }
    }

    @Test fun preflightFailureStopsGenerationAnd400CannotRetryWithoutCap() = runBlocking {
        for (keyBody in listOf(cappedKey, "{}")) {
            val paths = mutableListOf<String>()
            val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
                .retryOnConnectionFailure(false).addInterceptor { chain ->
                    val request = chain.request()
                    paths += request.url.encodedPath
                    assertEquals("openrouter.ai", request.url.host)
                    assertEquals("Bearer fixture", request.header("Authorization"))
                    val preflight = request.method == "GET"
                    Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                        .code(if (preflight) 200 else 400).message("fixture")
                        .body((if (preflight) keyBody else """{"error":{"message":"stream_options unsupported"}}""").toResponseBody())
                        .build()
                }.build()
            val client = ChatCompletionsClient(ChatCompletionsClient.Endpoint(base, "fixture"), "fixture",
                ModelOptions("fixture", false, "low", chatOutputCap = AgentSetuChatOutputCap(base, 100, true)), http)
            val outcome = runCatching { client.next("system", listOf(InputItem.UserText("hello")), emptyList()) }
            assertTrue(outcome.isFailure)
            if (keyBody == cappedKey) {
                assertTrue(outcome.exceptionOrNull() is ModelException)
                assertEquals(listOf("/api/v1/key", "/api/v1/chat/completions"), paths)
            } else assertEquals(listOf("/api/v1/key"), paths)
        }
    }

    @Test fun reportedTotalCannotUnderCountOrOverflow() {
        assertEquals(25, AgentSetuChatOutputCap.reportedUsage(json("""{"prompt_tokens":10,"completion_tokens":5,"total_tokens":35}"""))!!.outputTokens)
        assertEquals(5, AgentSetuChatOutputCap.reportedUsage(json("""{"prompt_tokens":10,"completion_tokens":5}"""))!!.outputTokens)
        assertNull(AgentSetuChatOutputCap.reportedUsage(json("""{"prompt_tokens":10,"completion_tokens":5,"total_tokens":14}""")))
        assertNull(AgentSetuChatOutputCap.reportedUsage(json("""{"prompt_tokens":2147483647,"completion_tokens":1}""")))
    }
}
