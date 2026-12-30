package com.phoneuse.model

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.math.BigDecimal

/** Ordinary inference key only; read-only provider metadata. Never create or modify a key.
 * The provider owns enforcement; this check is not an atomic spend reservation.
 */
internal object AgentSetuOpenRouterSpend {
    private const val ENDPOINT = "https://openrouter.ai/api/v1/key"
    private const val MAX_BYTES = 65_536L

    internal data class KeySnapshot(
        val limit: BigDecimal?, val remaining: BigDecimal?, val usage: BigDecimal?,
        val usageDaily: BigDecimal?, val byokUsage: BigDecimal?, val includeByok: Boolean?,
        val ordinaryKey: Boolean,
    ) {
        val finiteAvailable: Boolean get() = ordinaryKey && includeByok == true &&
            limit != null && remaining != null && limit.signum() > 0 &&
            remaining.signum() > 0 && remaining <= limit
    }

    internal fun snapshot(raw: String): KeySnapshot? = runCatching {
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_BYTES)
        val data = ((Json.parseToJsonElement(raw) as? JsonObject)?.get("data") as? JsonObject)
            ?: return null
        fun flag(name: String) = (data[name] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
        fun amount(name: String): BigDecimal? = (data[name] as? JsonPrimitive)
            ?.takeUnless { it.isString }?.content?.takeIf { it.length <= 64 }?.toBigDecimalOrNull()
            ?.takeIf { it.scale() in -12..24 && it.precision() <= 40 && it.signum() >= 0 }
        KeySnapshot(amount("limit"), amount("limit_remaining"), amount("usage"), amount("usage_daily"),
            amount("byok_usage"), flag("include_byok_in_limit"),
            flag("is_management_key") == false && flag("is_provisioning_key") == false)
    }.getOrNull()

    internal fun available(raw: String): Boolean = snapshot(raw)?.finiteAvailable == true

    suspend fun requireAvailable(key: String, http: OkHttpClient) {
        check(fetchSnapshot(key, http).finiteAvailable) {
            "OpenRouter finite BYOK-inclusive cap missing, exhausted or unverified"
        }
    }

    /** Provider-reported aggregate snapshot, never an attempt-level billing receipt. */
    suspend fun fetchSnapshot(key: String, http: OkHttpClient): KeySnapshot = withContext(Dispatchers.IO) {
        require(key.isNotBlank())
        require(!http.followRedirects && !http.followSslRedirects && !http.retryOnConnectionFailure)
        coroutineScope {
            val request = Request.Builder().url(ENDPOINT).header("Authorization", "Bearer $key").get().build()
            val call = http.newCall(request)
            val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
                try { awaitCancellation() } finally { call.cancel() }
            }
            try {
                call.execute().use { response ->
                    check(response.isSuccessful) { "OpenRouter cap verification unavailable" }
                    val bytes = response.peekBody(MAX_BYTES + 1).bytes()
                    check(bytes.size.toLong() <= MAX_BYTES)
                    checkNotNull(snapshot(bytes.toString(Charsets.UTF_8))).also {
                        check(it.ordinaryKey) { "Ordinary inference key required" }
                    }
                }
            } finally { watcher.cancel() }
        }
    }
}
