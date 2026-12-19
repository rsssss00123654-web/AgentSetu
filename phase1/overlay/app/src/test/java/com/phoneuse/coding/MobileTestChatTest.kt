package com.phoneuse.coding

import com.phoneuse.model.*
import com.phoneuse.security.SecretBox
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MobileTestChatTest {
    @get:Rule val tmp = TemporaryFolder()
    private val profile = ProviderProfile("a", ProviderKind.GROQ, "fixture-model")
    private val settings = ProviderSettings(profiles = listOf(profile))
    @Test fun sendsOneRequestWithSameProfileContextAndNoTools() = runBlocking {
        val journal = ProviderUsageJournal(tmp.newFolder())
        var requests = 0
        var closed = false
        var streamed = ""
        val client = object : ModelClient {
            override suspend fun next(instructions: String, input: List<InputItem>, tools: List<ToolSpec>,
                onTextDelta: (String) -> Unit): ModelTurn {
                requests++
                assertTrue(tools.isEmpty())
                assertEquals(listOf(InputItem.UserText("old"), InputItem.AssistantText("response"),
                    InputItem.UserText("new")), input)
                onTextDelta("real")
                return ModelTurn("real answer", emptyList(), Usage(3, 4))
            }
        }
        val result = sendMobileChat(settings, profile, "new",
            listOf(MobileChatTurn("a","old","response"), MobileChatTurn("b","private","other")),
            ProviderResolver { AdapterLease(Phase2ModelAdapter(client, streamText = { streamed = it })) { closed = true } }, journal)
        assertEquals("real answer", result.answer)
        assertEquals("real", streamed)
        assertEquals(1, requests)
        assertTrue(closed)
        assertEquals(7L, journal.summary().getValue("a").observedTokens)
    }

    @Test fun historyBoundedAndEncryptedEnvelopeOnly() {
        var saved: String? = null
        val fake = object : SecretBox {
            override fun seal(plain: String) = java.util.Base64.getEncoder().encodeToString(plain.toByteArray())
            override fun open(sealed: String) = String(java.util.Base64.getDecoder().decode(sealed))
        }
        val history = MobileChatHistory(fake, { saved }, { saved = it; true })
        repeat(32) { history.append(MobileChatTurn("a", "message-$it", "answer-$it")) }
        assertFalse(saved.orEmpty().contains("message-31"))
        assertEquals(30, history.load().size)
        assertEquals("message-2", history.load().first().prompt)
        history.clear()
        assertTrue(history.load().isEmpty())
    }
}
