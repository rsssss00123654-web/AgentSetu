package com.phoneuse.coding

import android.content.Context
import com.phoneuse.app.AuthMode
import com.phoneuse.app.ModelProviders
import com.phoneuse.app.SettingsStore
import com.phoneuse.auth.PlanAuth
import com.phoneuse.auth.PlanLogin
import com.phoneuse.auth.PlanRegistration
import com.phoneuse.auth.PlanStore
import com.phoneuse.auth.PlanTokenClient
import com.phoneuse.auth.PlanTokens
import com.phoneuse.auth.SettingsPlanStore
import com.phoneuse.security.KeystoreSecretBox
import com.phoneuse.model.ModelAuth
import com.phoneuse.model.ModelException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.concurrent.TimeUnit

/** No tokens, email or account IDs are returned to UI. No login is invoked by the offline launcher. */
internal enum class PlanStatus { SIGNED_OUT, NO_PLAN_SCOPE, REFRESH_REQUIRED, READY }

internal fun planStatus(tokens: PlanTokens?, now: Long): PlanStatus = when {
    tokens == null -> PlanStatus.SIGNED_OUT
    !tokens.canUsePlan -> PlanStatus.NO_PLAN_SCOPE
    tokens.expiresAt - now <= 180 -> PlanStatus.REFRESH_REQUIRED
    else -> PlanStatus.READY
}

/** Opaque local selection; never expose registration client IDs or tokens to Compose. */
internal data class PlanAccountChoice(val key: String, val label: String)

internal fun planAccountChoices(registrations: List<PlanRegistration>): List<PlanAccountChoice> =
    registrations.mapIndexed { index, registration ->
        PlanAccountChoice(HostProofProtocol.sha256(registration.clientId.toByteArray()),
            "Registered account ${index + 1}")
    }

internal class AuthorizedPlanSession private constructor(
    private val store: PlanStore,
    private val auth: PlanAuth,
    private val login: PlanLogin,
) {
    private val guard = Mutex()
    suspend fun status(now: Long = System.currentTimeMillis() / 1000): PlanStatus =
        planStatus(store.load(), now)

    suspend fun accounts(): List<PlanAccountChoice> = guard.withLock {
        planAccountChoices(store.registrations())
    }

    suspend fun signIn(accountKey: String?, openBrowser: (String) -> Unit, consent: Boolean = false): PlanStatus = guard.withLock {
        // A null selection is an explicit new account registration, not an implicit
        // repeat of dynamic registration for a previously authorized account.
        val saved = store.registrations()
        val account = accountKey?.let { key ->
            saved.singleOrNull { HostProofProtocol.sha256(it.clientId.toByteArray()) == key }
                ?: error("Registration selection is no longer available")
        }
        val hint = store.load()?.takeIf { account != null && it.clientId == account.clientId }?.idToken
        // Upstream PlanLogin handles app-owned registration, PKCE, state, nonce,
        // token validation and loopback cleanup. No browser automation/token copying.
        require(!consent || account != null) { "Re-consent requires a saved registration" }
        val t = login.login(account = account, consent = consent, idTokenHint = hint, openBrowser = openBrowser)
        if (!t.canUsePlan) PlanStatus.NO_PLAN_SCOPE else status()
    }

    suspend fun signOut(): Boolean = guard.withLock { auth.signOut() }

    suspend fun activeAccountFingerprint(): String? = guard.withLock { planAccountFingerprint(store.load()) }

    suspend fun activeRegistrationKey(): String? = guard.withLock {
        val client = store.load()?.clientId ?: return@withLock null
        store.registrations().singleOrNull { it.clientId == client }
            ?.let { HostProofProtocol.sha256(it.clientId.toByteArray()) }
    }

    /** Each header and refresh is tied to the selected profile under the account-switch guard. */
    internal fun modelAuth(fingerprint: String): ModelAuth = accountBoundPlanAuth(auth, guard, fingerprint) {
        planAccountFingerprint(store.load()?.takeIf { it.canUsePlan })
    }

    companion object {
        fun prepare(context: Context, approved: Boolean = false): AuthorizedPlanSession {
            check(approved) { "Live sign-in not authorized" }
            val http = secureProviderHttp()
            val store = SettingsPlanStore(SettingsStore(context.applicationContext, KeystoreSecretBox("agentsetu_plan_auth_v1")))
            val tokens = PlanTokenClient(http)
            return AuthorizedPlanSession(store, PlanAuth(store, tokens), PlanLogin(http, store, tokens))
        }
    }
}

internal fun planAccountFingerprint(tokens: PlanTokens?): String? {
    val subject = tokens?.subject?.takeIf { it.isNotBlank() } ?: return null
    return HostProofProtocol.sha256("${tokens.clientId}\u0000$subject".toByteArray())
}

internal fun accountBoundPlanAuth(auth: ModelAuth, guard: Mutex, expected: String,
    activeFingerprint: suspend () -> String?): ModelAuth = object : ModelAuth by auth {
    override suspend fun headers(): Map<String, String> = guard.withLock {
        if (activeFingerprint() != expected) throw ModelException(401, "ChatGPT profile account does not match the active sign-in", retryable = false)
        val headers = auth.headers()
        if (activeFingerprint() != expected) throw ModelException(401, "ChatGPT account changed during refresh", retryable = false)
        headers
    }

    override suspend fun onUnauthorized(): Boolean = guard.withLock {
        activeFingerprint() == expected && auth.onUnauthorized() && activeFingerprint() == expected
    }

    override suspend fun onUnauthorized(rejected: Map<String, String>): Boolean = guard.withLock {
        activeFingerprint() == expected && auth.onUnauthorized(rejected) && activeFingerprint() == expected
    }
}

internal fun secureProviderHttp(): OkHttpClient = OkHttpClient.Builder().followRedirects(false)
    .followSslRedirects(false).retryOnConnectionFailure(false).callTimeout(30, TimeUnit.SECONDS).build()

internal enum class CatalogCoverage {
    COMPLETE_PROVIDER_PAGES, PARTIAL_LIMIT, PARTIAL_UNSUPPORTED_CURSOR, PROVIDER_PAGINATION_UNKNOWN
}

internal data class ModelCatalog(val models: List<String>, val coverage: CatalogCoverage, val requestAttempts: Int? = null) {
    val coverageLabel: String get() = when (coverage) {
        CatalogCoverage.COMPLETE_PROVIDER_PAGES -> "Provider reported end of catalog; filtered to chat candidates."
        CatalogCoverage.PARTIAL_LIMIT -> "Catalog is partial (page or display limit reached). Use a manual exact model ID if needed."
        CatalogCoverage.PARTIAL_UNSUPPORTED_CURSOR -> "Provider advertised more pages, but its cursor contract is not supported. Use a manual exact model ID."
        CatalogCoverage.PROVIDER_PAGINATION_UNKNOWN -> "Provider pagination coverage is unverified; use a manual exact model ID if needed."
    }
}

internal fun interface ModelCatalogLoader {
    suspend fun models(profile: ProviderProfile): ModelCatalog
}

/** Treat catalog results as untrusted strings; discovery never changes a selected model automatically. */
internal class ModelDiscovery(private val loader: ModelCatalogLoader) {
    suspend fun discover(profile: ProviderProfile): ModelCatalog {
        profile.validate()
        val catalog = try { withTimeout(30_000) { loader.models(profile) } }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { throw IllegalStateException("Model discovery failed") }
        require(catalog.models.size <= 20_000) { "Model catalog too large" }
        val candidates = catalog.models.asSequence().filter {
            it.matches(Regex("[A-Za-z0-9@][A-Za-z0-9_.:/@+-]{0,159}")) &&
                it.lowercase() !in setOf("auto", "openrouter/auto") && ModelProviders.chatCapable(it)
        }.distinct().take(501).toList()
        return catalog.copy(models = candidates.take(500), coverage = if (candidates.size > 500) CatalogCoverage.PARTIAL_LIMIT else catalog.coverage)
    }

    companion object {
        fun prepare(settings: ProviderSettings, plan: AuthorizedPlanSession? = null,
                    approved: Boolean = false): ModelDiscovery {
            check(approved) { "Live discovery not authorized" }
            settings.validate()
            val frozen = settings.copy(profiles = settings.profiles.toList(), keys = settings.keys.toMap(), credentialBindings = settings.credentialBindings.toMap())
            return ModelDiscovery(ModelCatalogLoader { p ->
                require(frozen.profiles.singleOrNull { it.id == p.id } == p)
                val mode = when (p.kind) {
                    ProviderKind.CHATGPT -> AuthMode.CHATGPT
                    ProviderKind.OPENAI -> AuthMode.API_KEY
                    ProviderKind.CLAUDE -> AuthMode.CLAUDE
                    ProviderKind.GEMINI -> AuthMode.GEMINI
                    ProviderKind.GROK -> AuthMode.GROK
                    else -> AuthMode.COMPATIBLE
                }
                val key = if (mode == AuthMode.CHATGPT) {
                    val session = checkNotNull(plan)
                    check(session.status() in setOf(PlanStatus.READY, PlanStatus.REFRESH_REQUIRED))
                    val binding = checkNotNull(p.planAccountFingerprint)
                    checkNotNull(session.modelAuth(binding).headers()["Authorization"]).removePrefix("Bearer ")
                } else frozen.keyFor(p)
                require(!p.kind.keyRequired || key.isNotBlank())
                val meter = ProviderWireMeter(p)
                val http = secureProviderHttp().newBuilder().addInterceptor(meter.interceptor()).build()
                val result = if (mode == AuthMode.CLAUDE) claudeModelCatalog(http, key)
                else providerModelCatalog(http, p, key, (p.credentialDestination() + "models").toHttpUrl())
                result.copy(requestAttempts = meter.snapshot().total)
            })
        }
    }
}
