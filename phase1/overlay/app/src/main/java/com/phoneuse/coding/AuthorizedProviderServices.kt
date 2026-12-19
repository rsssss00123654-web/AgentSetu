package com.phoneuse.coding

import android.content.Context
import com.phoneuse.app.AuthMode
import com.phoneuse.app.ModelProviders
import com.phoneuse.app.SettingsStore
import com.phoneuse.auth.PlanAuth
import com.phoneuse.auth.PlanLogin
import com.phoneuse.auth.PlanStore
import com.phoneuse.auth.PlanTokenClient
import com.phoneuse.auth.PlanTokens
import com.phoneuse.auth.SettingsPlanStore
import com.phoneuse.security.KeystoreSecretBox
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** No tokens, email or account IDs are returned to UI. No login is invoked by the offline launcher. */
internal enum class PlanStatus { SIGNED_OUT, NO_PLAN_SCOPE, REFRESH_REQUIRED, READY }

internal fun planStatus(tokens: PlanTokens?, now: Long): PlanStatus = when {
    tokens == null -> PlanStatus.SIGNED_OUT
    !tokens.canUsePlan -> PlanStatus.NO_PLAN_SCOPE
    tokens.expiresAt - now <= 180 -> PlanStatus.REFRESH_REQUIRED
    else -> PlanStatus.READY
}

internal class AuthorizedPlanSession private constructor(
    private val store: PlanStore,
    private val auth: PlanAuth,
    private val login: PlanLogin,
) {
    private val guard = Mutex()
    suspend fun status(now: Long = System.currentTimeMillis() / 1000): PlanStatus =
        planStatus(store.load(), now)

    suspend fun signIn(openBrowser: (String) -> Unit): PlanStatus = guard.withLock {
        // Upstream PlanLogin handles app-owned registration, PKCE, state, nonce,
        // token validation and loopback cleanup. No browser automation/token copying.
        val t = login.login(openBrowser = openBrowser)
        if (!t.canUsePlan) PlanStatus.NO_PLAN_SCOPE else status()
    }

    suspend fun signOut(): Boolean = guard.withLock { auth.signOut() }

    /** Only an explicitly verified app session may be handed to the gated adapter. */
    internal fun modelAuth(): PlanAuth = auth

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

internal fun secureProviderHttp(): OkHttpClient = OkHttpClient.Builder().followRedirects(false)
    .followSslRedirects(false).retryOnConnectionFailure(false).callTimeout(30, TimeUnit.SECONDS).build()

internal fun interface ModelCatalogLoader {
    suspend fun models(profile: ProviderProfile): List<String>
}

/** Treat catalog results as untrusted strings; discovery never changes a selected model automatically. */
internal class ModelDiscovery(private val loader: ModelCatalogLoader) {
    suspend fun discover(profile: ProviderProfile): List<String> {
        profile.validate()
        val list = try { withTimeout(30_000) { loader.models(profile) } }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { throw IllegalStateException("Model discovery failed") }
        require(list.size <= 20_000) { "Model catalog too large" }
        return list.asSequence().filter {
            it.matches(Regex("[A-Za-z0-9@][A-Za-z0-9_.:/@+-]{0,159}")) &&
                it.lowercase() !in setOf("auto", "openrouter/auto") && ModelProviders.chatCapable(it)
        }.distinct().take(500).toList()
    }

    companion object {
        fun prepare(settings: ProviderSettings, plan: AuthorizedPlanSession? = null,
                    approved: Boolean = false): ModelDiscovery {
            check(approved) { "Live discovery not authorized" }
            settings.validate()
            val frozen = settings.copy(profiles = settings.profiles.toList(), keys = settings.keys.toMap())
            val http = secureProviderHttp()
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
                    checkNotNull(session.modelAuth().headers()["Authorization"]).removePrefix("Bearer ")
                } else frozen.keys[p.id].orEmpty()
                require(!p.kind.keyRequired || key.isNotBlank())
                ModelProviders.listModels(mode, key, http, if (mode == AuthMode.COMPATIBLE) p.endpoint() else "")
            })
        }
    }
}
