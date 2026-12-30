package com.phoneuse.coding

import com.phoneuse.model.modelStreamSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Fixed Anthropic models endpoint with a bounded cursor walk. */
internal suspend fun claudeModelCatalog(http: OkHttpClient, key: String,
    endpoint: HttpUrl = "https://api.anthropic.com/v1/models".toHttpUrl()): ModelCatalog = withContext(Dispatchers.IO) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25)
    val models = linkedSetOf<String>()
    val cursors = mutableSetOf<String>()
    var cursor: String? = null
    repeat(5) {
        ensureActive()
        val url = endpoint.newBuilder().addQueryParameter("limit", "100").apply {
            cursor?.let { addQueryParameter("after_id", it) }
        }.build()
        val request = Request.Builder().url(url).header("x-api-key", key)
            .header("anthropic-version", "2023-06-01").get().build()
        val page = http.newCall(request).apply { timeout().deadlineNanoTime(deadline) }.execute().use { response ->
            require(response.isSuccessful) { "Anthropic catalog request failed" }
            val content = modelStreamSource(response.body.source(), limit = 256L * 1024).readUtf8()
            Json.parseToJsonElement(content).jsonObject
        }
        val entries = page.getValue("data").jsonArray
        require(entries.size <= 100) { "Anthropic catalog page exceeds its entry limit" }
        entries.map { it.jsonObject.getValue("id").jsonPrimitive }.filter { it.isString }
            .map { it.content }.filter { it.matches(Regex("claude[A-Za-z0-9_.-]{0,153}")) }
            .forEach(models::add)
        val more = page.getValue("has_more").jsonPrimitive
        require(!more.isString && more.booleanOrNull != null) { "Invalid Anthropic catalog pagination" }
        if (more.booleanOrNull == false) return@withContext ModelCatalog(models.toList(), CatalogCoverage.COMPLETE_PROVIDER_PAGES)
        val next = page.getValue("last_id").jsonPrimitive
        require(next.isString && next.content.matches(Regex("[A-Za-z0-9_.-]{1,160}")) && cursors.add(next.content)) {
            "Invalid or repeated Anthropic catalog cursor"
        }
        cursor = next.content
    }
    ModelCatalog(models.toList(), CatalogCoverage.PARTIAL_LIMIT)
}
