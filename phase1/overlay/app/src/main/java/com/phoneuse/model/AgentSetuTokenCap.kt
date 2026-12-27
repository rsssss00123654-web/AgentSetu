package com.phoneuse.model

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

/** Only the ordinary OpenAI API-key route supports this pre-count + provider output cap.
 * ChatGPT plan SIWC explicitly does not accept max_output_tokens.
 * The total is a bounded request allocation, not a provider billing guarantee.
 */
internal object AgentSetuTokenCap {
    private val media = "application/json".toMediaType()
    private val countFields = setOf("model", "instructions", "input", "tools", "reasoning", "text", "parallel_tool_calls")

    suspend fun limit(body: String, auth: ModelAuth, http: OkHttpClient, allocation: Int): String {
        require(!auth.planUsage && allocation in 16..1_000_000) { "Unsupported token cap" }
        val generation = Json.parseToJsonElement(body).jsonObject
        require("max_output_tokens" !in generation)
        val count = JsonObject(generation.filterKeys { it in countFields })
        require("model" in count && "input" in count && "instructions" in count)
        val builder = Request.Builder().url(auth.baseUrl + "responses/input_tokens")
            .post(count.toString().toRequestBody(media))
        auth.headers().forEach { (name, value) -> builder.header(name, value) }
        val input = withContext(Dispatchers.IO) {
            http.newCall(builder.build()).execute().use { response ->
                val source = checkNotNull(response.body).source()
                check(!source.request(65_537)) { "Input token response too large" }
                val raw = source.readUtf8()
                if (!response.isSuccessful) {
                    // Preserve a bounded structured error code, not provider text.
                    val code = runCatching {
                        val error = Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        (error?.get("code") as? JsonPrimitive)?.content?.takeIf { it.length <= 128 }
                    }.getOrNull()
                    throw ModelException(response.code, "Input token count unavailable; no generation sent",
                        code = code, retryable = false)
                }
                val result = Json.parseToJsonElement(raw).jsonObject
                check(result["object"]?.jsonPrimitive?.content == "response.input_tokens")
                val value = result["input_tokens"] as? JsonPrimitive ?: error("Invalid input count")
                check(!value.isString)
                checkNotNull(value.intOrNull).also { check(it in 0..1_000_000) }
            }
        }
        val remaining = allocation - input
        check(remaining >= 16) { "No bounded output allocation; no generation sent" }
        return JsonObject(generation + ("max_output_tokens" to JsonPrimitive(minOf(remaining, 4096)))).toString()
    }
}
