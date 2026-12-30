package com.phoneuse.coding

import com.phoneuse.app.ModelProviders
import com.phoneuse.auth.PlanModels
import com.phoneuse.model.modelStreamSource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** Unverified providers may return a continuation hint. Never follow a server-supplied URL or guess a cursor contract. */
internal fun parseProviderCatalog(kind: ProviderKind, raw: String, continuationHeader: Boolean = false): ModelCatalog {
    val page = Json.parseToJsonElement(raw).jsonObject
    val rows = if (kind == ProviderKind.CHATGPT) page["models"] ?: page["data"] else page["data"]
    val entries = rows as? JsonArray ?: error("Model catalog shape unavailable")
    require(entries.size <= 20_000)
    val ids = if (kind == ProviderKind.CHATGPT || kind == ProviderKind.OPENAI) {
        PlanModels.parse(raw).let { if (kind == ProviderKind.OPENAI) it.filter(ModelProviders::openAiChatModel).sorted() else it }
    } else entries.mapNotNull {
        ((it as? JsonObject)?.get("id") as? JsonPrimitive)?.takeIf { id -> id.isString }?.content?.let { id -> if (kind == ProviderKind.GEMINI) id.removePrefix("models/") else id }
    }
    // Different compatible endpoints advertise pagination differently. Detect continuation
    // signals conservatively, but only Anthropic has an implemented verified cursor contract.
    val metadata = listOfNotNull(page, page["pagination"] as? JsonObject, page["meta"] as? JsonObject)
    val more = continuationHeader || metadata.any { obj ->
        listOf("has_more", "hasMore").any { name ->
            obj[name]?.let { it != JsonPrimitive(false) && it != JsonNull } == true
        } || listOf("next", "next_page", "nextPageToken", "next_page_token", "next_cursor", "nextCursor", "next_url", "nextUrl", "continuation_token", "continuationToken").any { name ->
            obj[name]?.let { it != JsonNull && it != JsonPrimitive("") && it != JsonPrimitive(false) } == true
        }
    }
    return ModelCatalog(ids.distinct(), if (more) CatalogCoverage.PARTIAL_UNSUPPORTED_CURSOR else CatalogCoverage.PROVIDER_PAGINATION_UNKNOWN)
}

internal suspend fun providerModelCatalog(http: OkHttpClient, profile: ProviderProfile, key: String,
    endpoint: HttpUrl): ModelCatalog = withContext(Dispatchers.IO) {
    val req = Request.Builder().url(endpoint).apply {
        if (key.isNotEmpty()) header("Authorization", "Bearer $key")
    }.get().build()
    // The coroutine deadline must cancel the HTTP call, including a slow body.
    coroutineScope {
        val call = http.newCall(req)
        val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
            try { awaitCancellation() } finally { call.cancel() }
        }
        try {
            call.execute().use { r ->
                require(r.isSuccessful) { "Model catalog request rejected" }
                // Do not parse or follow links (which can contain credentials).
                // Any explicit continuation header makes coverage partial.
                val more = r.headers("Link").any { it.contains(Regex("(?i)rel\\s*=\\s*[\"']?next\\b")) } ||
                    listOf("X-Next-Page", "X-Next-Cursor", "Next-Page-Token").any { !r.header(it).isNullOrBlank() }
                val raw = modelStreamSource(r.body.source(), 2L * 1024 * 1024).readUtf8()
                parseProviderCatalog(profile.kind, raw, more).copy(requestAttempts = 1)
            }
        } finally { watcher.cancel() }
    }
}
