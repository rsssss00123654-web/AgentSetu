package com.phoneuse.coding

import kotlinx.serialization.Serializable
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import java.io.IOException

/** HTTP dispatch attempts, not provider billing receipts. Unknown SDK classification is explicit. */
@Serializable
data class ProviderWireUsage(val generation: Int = 0, val ancillary: Int = 0, val unclassified: Int = 0) {
    val total: Int get() = generation + ancillary + unclassified
    internal fun validate() {
        require(generation in 0..8 && ancillary in 0..8 && unclassified in 0..8 && total <= 8)
    }
}

internal class ProviderWireMeter(profile: ProviderProfile) {
    private val base = profile.credentialDestination().toHttpUrl()
    private var counts = ProviderWireUsage()

    internal fun permits(url: HttpUrl): Boolean = url.isHttps && url.host == base.host && url.port == base.port &&
        url.username.isEmpty() && url.password.isEmpty() && url.encodedPath.startsWith(base.encodedPath) &&
        url.fragment == null

    @Synchronized fun record(url: HttpUrl? = null) {
        // Block before transmission; never count a rejected local destination as an HTTP attempt.
        if (url != null && !permits(url)) throw IOException("Provider destination not approved")
        if (counts.total >= 8) throw IOException("Provider HTTP attempt ceiling reached")
        counts = when {
            url == null -> counts.copy(unclassified = counts.unclassified + 1)
            url.encodedPath.removePrefix(base.encodedPath) in setOf("responses", "chat/completions", "messages") ->
                counts.copy(generation = counts.generation + 1)
            url.encodedPath.removePrefix(base.encodedPath) in setOf("responses/input_tokens", "messages/count_tokens", "key", "models") ->
                counts.copy(ancillary = counts.ancillary + 1)
            else -> counts.copy(unclassified = counts.unclassified + 1)
        }
    }

    @Synchronized fun snapshot(): ProviderWireUsage = counts

    fun interceptor() = Interceptor { chain ->
        record(chain.request().url)
        chain.proceed(chain.request())
    }
}
