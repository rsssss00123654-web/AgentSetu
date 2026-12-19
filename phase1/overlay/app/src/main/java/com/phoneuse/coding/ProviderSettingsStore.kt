package com.phoneuse.coding

import android.content.Context
import com.phoneuse.security.KeystoreSecretBox
import com.phoneuse.security.SecretBox
import kotlinx.serialization.json.Json

/** Separate encrypted settings from the workflow. No plaintext fallback or automatic reset. */
class ProviderSettingsStore internal constructor(
    private val box: SecretBox,
    private val read: () -> String?,
    private val write: (String) -> Boolean,
) {
    constructor(context: Context) : this(
        KeystoreSecretBox("agentsetu_provider_profiles_v1"),
        { context.applicationContext.getSharedPreferences("agentsetu_providers", Context.MODE_PRIVATE).getString("encrypted", null) },
        { value -> context.applicationContext.getSharedPreferences("agentsetu_providers", Context.MODE_PRIVATE)
            .edit().putString("encrypted", value).commit() },
    )
    private val json = Json { ignoreUnknownKeys = false; isLenient = false }

    @Synchronized fun load(): ProviderSettings {
        val encrypted = read() ?: return ProviderSettings()
        require(encrypted.length <= 256_000)
        val plain = checkNotNull(box.open(encrypted)) { "Provider settings unavailable" }
        return json.decodeFromString(ProviderSettings.serializer(), plain).also { it.validate() }
    }

    @Synchronized fun save(settings: ProviderSettings) {
        settings.validate()
        val plain = json.encodeToString(ProviderSettings.serializer(), settings)
        val encrypted = box.seal(plain)
        require(encrypted.length <= 256_000)
        check(write(encrypted)) { "Provider settings could not be stored" }
    }
}
