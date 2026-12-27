package com.phoneuse.model

import com.anthropic.client.AnthropicClient
import com.anthropic.models.messages.MessageCountTokensParams
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.MessageParam
import kotlinx.coroutines.future.await

/** Provider output cap, with an estimated (not exact) input pre-count and explicit headroom. */
internal object AgentSetuClaudeCap {
    suspend fun params(client: AnthropicClient, model: String, instructions: String,
                       messages: List<MessageParam>, allocation: Int): MessageCreateParams {
        require(allocation in 16..1_000_000)
        // Same model, system and messages; no search, tools, cache breakpoints or
        // adaptive thinking options. Provider counting is documented as estimated.
        val countRequest = MessageCountTokensParams.builder().model(model)
            .system(instructions).messages(messages).build()
        val count = client.async().messages().countTokens(countRequest).await().inputTokens()
        require(count in 1..allocation.toLong()) { "Claude input estimate exceeds allocation" }
        val headroom = maxOf(64L, (count + 9L) / 10L)
        val output = minOf(4096L, allocation.toLong() - count - headroom)
        require(output >= 16) { "Insufficient estimated Claude token allocation" }
        return MessageCreateParams.builder().model(model).system(instructions)
            .messages(messages).maxTokens(output).build()
    }
}
