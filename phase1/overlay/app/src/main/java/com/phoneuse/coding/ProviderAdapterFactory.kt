package com.phoneuse.coding

import com.phoneuse.app.AuthMode
import com.phoneuse.app.ModelBackend
import com.phoneuse.app.ModelProviders
import com.phoneuse.auth.ApiKeyAuth
import com.phoneuse.model.AgentSetuChatOutputCap
import com.phoneuse.model.ClaudeClient
import com.phoneuse.model.agentSetuClaudeClient
import com.phoneuse.model.ModelOptions
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Reuse the pinned upstream clients. Intentionally not wired to the offline UI.
 * Explicit owner live-verification authorization and app-owned PlanAuth are required.
 */
internal class ProviderAdapterFactory private constructor(
    settings: ProviderSettings,
    private val planSession: AuthorizedPlanSession?,
    liveVerificationApproved: Boolean,
    private val onStreamProgress: (String, Int) -> Unit,
    private val onStreamText: (String, String) -> Unit,
    internal val requestTimeoutMs: Long,
) : ProviderResolver {
    constructor(settings: ProviderSettings, planSession: AuthorizedPlanSession? = null, liveVerificationApproved: Boolean = false,
        onStreamProgress: (String, Int) -> Unit = { _, _ -> }, onStreamText: (String, String) -> Unit = { _, _ -> }) :
        this(settings, planSession, liveVerificationApproved, onStreamProgress, onStreamText, 30_000L)

    companion object {
        /** Manual role tests use the same request deadline as automatic routing. */
        fun roleRouting(settings: ProviderSettings, planSession: AuthorizedPlanSession?, liveVerificationApproved: Boolean): ProviderAdapterFactory =
            ProviderAdapterFactory(settings, planSession, liveVerificationApproved, { _, _ -> }, { _, _ -> }, ROLE_REQUEST_TIMEOUT_MS)
    }
    private val settings = settings.copy(profiles = settings.profiles.toList(), keys = settings.keys.toMap(), credentialBindings = settings.credentialBindings.toMap())
    // Fresh client, no inherited interceptors or credential-logging configuration.
    private fun http(meter: ProviderWireMeter) = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .addInterceptor(meter.interceptor())
        .retryOnConnectionFailure(false).apply {
            callTimeout(requestTimeoutMs + 5_000L, TimeUnit.MILLISECONDS)
            if (requestTimeoutMs == ROLE_REQUEST_TIMEOUT_MS) readTimeout(requestTimeoutMs, TimeUnit.MILLISECONDS)
        }.build()

    init {
        check(liveVerificationApproved) { "Provider live verification not authorized" }
        settings.validate()
    }

    override fun resolve(profile: ProviderProfile): AdapterLease? {
        profile.validate()
        require(settings.profiles.singleOrNull { it.id == profile.id } == profile)
        if (settings.profileBlock(profile, if (planSession == null) null else PlanStatus.READY) != null) return null
        // Divide the configured observed-token budget conservatively across all
        // reserved calls. OpenAI pre-counts input; Claude uses an estimated count
        // with headroom. Both cap output on the provider request.
        val allocation = (settings.maxObservedTokens / settings.maxCalls).toInt()
        val coverage = profile.kind.tokenCoverage
        val strictAllocation = allocation.takeIf { coverage.usesInputPreflight }
        val outputCap = if (coverage == ProviderTokenCoverage.OUTPUT_CAP_ONLY) {
            AgentSetuChatOutputCap(profile.endpoint(), allocation.coerceAtMost(4096), profile.requireProviderSpendCap)
        } else null
        val options = ModelOptions(profile.model, false, "low", webSearch = false, allowCompatibilityRetry = false,
            strictTurnTokens = strictAllocation, chatOutputCap = outputCap,
            chatRequestReasoningEffort = profile.chatRequestReasoningEffort,
            chatRequestStreamUsage = profile.chatRequestStreamUsage)
        val key = settings.keyFor(profile)
        val meter = ProviderWireMeter(profile)
        val backend = when (profile.kind) {
            ProviderKind.CHATGPT -> {
                val auth = planSession?.modelAuth(profile.planAccountFingerprint ?: return null) ?: return null
                ModelBackend.OpenAi(AuthMode.CHATGPT, auth)
            }
            ProviderKind.OPENAI -> ModelBackend.OpenAi(AuthMode.API_KEY, ApiKeyAuth(key))
            ProviderKind.CLAUDE -> {
                // A separate SDK client per lease; upstream shared cache closes old keys,
                // which would corrupt concurrent requests across multiple Claude profiles.
                val sdk = agentSetuClaudeClient(key, endpoint = "https://api.anthropic.com", onDispatch = { meter.record() })
                return AdapterLease(Phase2ModelAdapter(ClaudeClient(sdk, options), timeoutMs = requestTimeoutMs, streamProgress = { onStreamProgress(profile.id, it) }, streamText = { onStreamText(profile.id, it) }), meter::snapshot) { sdk.close() }
            }
            ProviderKind.GEMINI -> ModelBackend.Chat(AuthMode.GEMINI, checkNotNull(ModelProviders.endpoint(AuthMode.GEMINI)), key)
            ProviderKind.GROK -> ModelBackend.Chat(AuthMode.GROK, checkNotNull(ModelProviders.endpoint(AuthMode.GROK)), key)
            else -> ModelBackend.Chat(AuthMode.COMPATIBLE, ModelProviders.compatibleEndpoint(profile.endpoint()), key)
        }
        return AdapterLease(Phase2ModelAdapter(backend.client(options, http(meter)), timeoutMs = requestTimeoutMs, streamProgress = { onStreamProgress(profile.id, it) }, streamText = { onStreamText(profile.id, it) }), meter::snapshot)
    }
}
