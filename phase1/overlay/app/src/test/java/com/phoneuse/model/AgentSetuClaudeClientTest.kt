package com.phoneuse.model

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.TimeUnit

class AgentSetuClaudeClientTest {
    @Test fun refusesRedirectsOnBothSdkTransports() {
        MockWebServer().use { destination ->
            MockWebServer().use { configured ->
                val client = agentSetuClaudeClient("fixture", configured.url("/").toString())
                try {
                    repeat(2) { destination.enqueue(MockResponse().setResponseCode(404)) }
                    repeat(2) { configured.enqueue(MockResponse().setResponseCode(302).addHeader("Location", destination.url("/other"))) }
                    assertThrows(Exception::class.java) { client.models().list() }
                    assertThrows(java.util.concurrent.ExecutionException::class.java) {
                        client.async().models().list().get(10, TimeUnit.SECONDS)
                    }
                    assertEquals(2, configured.requestCount)
                    assertEquals(0, destination.requestCount)
                } finally {
                    client.close()
                }
            }
        }
    }
    @Test fun boundsSdkSyncAndAsyncResponseDecoding() {
        MockWebServer().use { server ->
            val client = agentSetuClaudeClient("fixture", server.url("/").toString())
            try {
                val valid = """{"data":[],"has_more":false,"first_id":null,"last_id":null}"""
                server.enqueue(MockResponse().setBody(valid))
                assertTrue(client.models().list().data().isEmpty())
                val oversized = " ".repeat(2 * 1024 * 1024 + 1) + valid
                server.enqueue(MockResponse().setBody(oversized))
                assertLimit(assertThrows(Exception::class.java) { client.models().list() })
                server.enqueue(MockResponse().setBody(oversized))
                assertLimit(assertThrows(java.util.concurrent.ExecutionException::class.java) {
                    client.async().models().list().get(10, TimeUnit.SECONDS)
                })
                assertEquals(3, server.requestCount)
            } finally {
                client.close()
            }
        }
    }

    private fun assertLimit(error: Throwable) {
        assertTrue(error.toString(), generateSequence(error) { it.cause }
            .any { it.message?.contains("decoded stream limit") == true })
    }
}
