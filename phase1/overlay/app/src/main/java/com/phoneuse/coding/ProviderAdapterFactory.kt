package com.phoneuse.coding

import com.phoneuse.app.AuthMode
import com.phoneuse.app.ModelBackend
import com.phoneuse.app.ModelProviders
import com.phoneuse.auth.ApiKeyAuth
import com.phoneuse.auth.PlanAuth
import com.phoneuse.model.AgentSetuChatOutputCap
import com.phoneuse.model.ClaudeClient
import com.phoneuse.model.ModelOptions
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Reuse the pinned upstream clients. Intentionally not wired to the offline UI.
 * Explicit owner live-verification authorization and app-owned PlanAuth are required.
 */
internal class ProviderAdapterFactory(
    settings: ProviderSettings,
    private val planAuth: PlanAuth? = null,
    liveVerificationApproved: Boolean = false,
    private val onStreamProgress: (String, Int) -> Unit = { _, _ -> },
    private val onStreamText: (String, String) -> Unit = { _, _ -> },
) : ProviderResolver {
    private val settings = settings.copy(profiles = settings.profiles.toList(), keys = settings.keys.toMap())
    // Fresh client, no inherited interceptors or credential-logging configuration.
    private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).callTimeout(35, TimeUnit.SECONDS).build()

    init {
        check(liveVerificationApproved) { "Provider live verification not authorized" }
        settings.validate()
    }

    override fun resolve(profile: ProviderProfile): AdapterLease? {
        profile.validate()
        require(settings.profiles.singleOrNull { it.id == profile.id } == profile)
        if (!profile.enabled) return null
        // Divide the configured observed-token budget conservatively across all
        // reserved calls. OpenAI pre-counts input; Claude uses an estimated count
        // with headroom. Both cap output on the provider request.
        val strictAllocation = if (profile.kind in setOf(ProviderKind.OPENAI, ProviderKind.CLAUDE)) {
            (settings.maxObservedTokens / settings.maxCalls).toInt().takeIf { it >= 16 } ?: return null
        } else null
        val outputCap = if (profile.kind in setOf(ProviderKind.GROQ, ProviderKind.CEREBRAS, ProviderKind.DEEPSEEK, ProviderKind.OPENROUTER)) {
            val allocation = (settings.maxObservedTokens / settings.maxCalls).toInt().takeIf { it >= 16 } ?: return null
            AgentSetuChatOutputCap(profile.endpoint(), allocation.coerceAtMost(4096), profile.requireProviderSpendCap)
        } else null
        val options = ModelOptions(profile.model, false, "low", webSearch = false,
            strictTurnTokens = strictAllocation, chatOutputCap = outputCap)
        val key = settings.keys[profile.id].orEmpty()
        if (profile.kind.keyRequired && key.isBlank()) return null
        val backend = when (profile.kind) {
            ProviderKind.CHATGPT -> {
                val auth = planAuth ?: return null
                ModelBackend.OpenAi(AuthMode.CHATGPT, auth)
            }
            ProviderKind.OPENAI -> ModelBackend.OpenAi(AuthMode.API_KEY, ApiKeyAuth(key))
            ProviderKind.CLAUDE -> {
                // A separate SDK client per lease; upstream shared cache closes old keys,
                // which would corrupt concurrent requests across multiple Claude profiles.
                val sdk = ClaudeClient.build(key)
                return AdapterLease(Phase2ModelAdapter(ClaudeClient(sdk, options), streamProgress = { onStreamProgress(profile.id, it) }, streamText = { onStreamText(profile.id, it) })) { sdk.close() }
            }
            ProviderKind.GEMINI -> ModelBackend.Chat(AuthMode.GEMINI, checkNotNull(ModelProviders.endpoint(AuthMode.GEMINI)), key)
            ProviderKind.GROK -> ModelBackend.Chat(AuthMode.GROK, checkNotNull(ModelProviders.endpoint(AuthMode.GROK)), key)
            else -> ModelBackend.Chat(AuthMode.COMPATIBLE, ModelProviders.compatibleEndpoint(profile.endpoint()), key)
        }
        return AdapterLease(Phase2ModelAdapter(backend.client(options, http), streamProgress = { onStreamProgress(profile.id, it) }, streamText = { onStreamText(profile.id, it) }))
    }
}
