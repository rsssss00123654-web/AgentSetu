package com.phoneuse.model

import com.phoneuse.auth.PlanModels
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class BoundedModelStreamTest {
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
