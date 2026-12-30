package com.phoneuse.coding

import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Candidate endpoints, not a claim of account entitlement or verified live compatibility. */
@Serializable
enum class ProviderKind(val label: String, val fixedBase: String? = null, val keyRequired: Boolean = true) {
    CHATGPT("ChatGPT subscription", keyRequired = false),
    OPENAI("OpenAI API"),
    CLAUDE("Anthropic Claude"),
    GEMINI("Google Gemini"),
    GROK("xAI Grok"),
    DEEPSEEK("DeepSeek", "https://api.deepseek.com/"),
    GROQ("Groq", "https://api.groq.com/openai/v1/"),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1/"),
    MISTRAL("Mistral", "https://api.mistral.ai/v1/"),
    QWEN("Qwen (Alibaba Cloud)"),
    NVIDIA("NVIDIA NIM"),
    CEREBRAS("Cerebras", "https://api.cerebras.ai/v1/"),
    CLOUDFLARE("Cloudflare Workers AI"),
    FREEMODEL("FreeModel", "https://freemodel.in/v1/"),
    BLUESMINDS("BluesMinds", "https://api.bluesminds.com/v1/"),
    OLLAMA("Ollama (HTTPS gateway)", keyRequired = false),
    LM_STUDIO("LM Studio (HTTPS gateway)", keyRequired = false),
    CUSTOM("Custom OpenAI-compatible", keyRequired = false);

    val native: Boolean get() = this in setOf(CHATGPT, OPENAI, CLAUDE, GEMINI, GROK)
    val needsBase: Boolean get() = !native && fixedBase == null
}

@Serializable
data class ProviderProfile(
    val id: String,
    val kind: ProviderKind,
    val model: String,
    val baseUrl: String = "",
    val enabled: Boolean = true,
    val requireProviderSpendCap: Boolean = false,
    val planAccountFingerprint: String? = null,
    val chatRequestReasoningEffort: Boolean = false,
    val chatRequestStreamUsage: Boolean = true,
) {
    internal val configurableChatParameters: Boolean get() =
        kind !in setOf(ProviderKind.CHATGPT, ProviderKind.OPENAI, ProviderKind.CLAUDE) &&
            kind.tokenCoverage == ProviderTokenCoverage.OBSERVED_ONLY

    fun validate() {
        require(configurableChatParameters || (!chatRequestReasoningEffort && chatRequestStreamUsage))
        require(planAccountFingerprint == null || (kind == ProviderKind.CHATGPT &&
            planAccountFingerprint.matches(Regex("[0-9a-f]{64}"))))
        require(!requireProviderSpendCap || kind == ProviderKind.OPENROUTER)
        require(id.matches(Regex("[A-Za-z0-9_-]{1,64}")))
        require(model.matches(Regex("[A-Za-z0-9@][A-Za-z0-9_.:/@+-]{0,159}")))
        // Router-wide auto model selection is not an explicitly selected model.
        require(model.lowercase() !in setOf("auto", "openrouter/auto"))
        if (kind.needsBase) endpoint() else require(baseUrl.isEmpty())
    }

    fun endpoint(): String {
        require(!kind.native)
        val raw = kind.fixedBase ?: baseUrl
        require(raw.length in 12..500 && raw.startsWith("https://") &&
            raw.none { it.isWhitespace() || it == '\\' })
        require('@' !in raw.substringAfter("https://").substringBefore('/'))
        val url = requireNotNull(raw.toHttpUrlOrNull())
        require(url.isHttps && url.username.isEmpty() && url.password.isEmpty() &&
            url.query == null && url.fragment == null)
        require(url.encodedPath.matches(Regex("/[A-Za-z0-9_./-]*")) &&
            raw.split('/').none { it == ".." || it == "." })
        if (kind == ProviderKind.CLOUDFLARE) {
            require(url.host == "api.cloudflare.com" && url.port == 443 &&
                url.encodedPath.trimEnd('/').matches(Regex("/client/v4/accounts/[A-Fa-f0-9]{32}/ai/v1")))
        }
        val canonical = url.toString().trimEnd('/') + "/"
        return canonical
    }
}

@Serializable
enum class ProviderMode { SINGLE, FALLBACK, PARALLEL, COMBINED, SMART_AUTO }

@Serializable
enum class ProviderRole { PLANNER, DEVELOPER, REVIEWER }

@Serializable
data class ProviderRoute(val mode: ProviderMode = ProviderMode.SINGLE, val profileIds: List<String> = emptyList()) {
    fun validate(known: Set<String>) {
        require(profileIds.size <= 4 && profileIds.distinct() == profileIds && profileIds.all { it in known })
        if (profileIds.isNotEmpty()) {
            require(if (mode == ProviderMode.SINGLE) profileIds.size == 1 else profileIds.size >= 2)
        }
    }
}

/** The entire settings envelope is encrypted by ProviderSettingsStore; never log keys or serialize into workflow history. */
@Serializable
data class ProviderSettings(
    val schema: Int = 1,
    val profiles: List<ProviderProfile> = emptyList(),
    val planner: ProviderRoute = ProviderRoute(),
    val reviewer: ProviderRoute = ProviderRoute(),
    val keys: Map<String, String> = emptyMap(),
    val maxCalls: Int = 8,
    val maxObservedTokens: Long = 8192,
    val developer: ProviderRoute = ProviderRoute(),
) {
    fun route(role: ProviderRole): ProviderRoute = when (role) {
        ProviderRole.PLANNER -> planner
        ProviderRole.DEVELOPER -> developer
        ProviderRole.REVIEWER -> reviewer
    }

    internal fun withProfileKey(profile: ProviderProfile, key: String): ProviderSettings {
        require(profiles.singleOrNull { it.id == profile.id } == profile && profile.kind != ProviderKind.CHATGPT)
        val next = if (key.isEmpty()) keys - profile.id else keys + (profile.id to key)
        return copy(keys = next).also { it.validate() }
    }

    fun validate() {
        require(schema == 1 && profiles.size <= 20 && profiles.map { it.id }.distinct().size == profiles.size)
        profiles.forEach { it.validate() }
        val ids = profiles.map { it.id }.toSet()
        require(keys.keys.all { it in ids })
        profiles.forEach { p ->
            val key = keys[p.id].orEmpty()
            require(key.length <= 4096 && key.none { it.isWhitespace() || it.isISOControl() })
            if (p.kind == ProviderKind.CHATGPT) require(key.isEmpty())
        }
        val enabledIds = profiles.filter { it.enabled }.map { it.id }.toSet()
        planner.validate(enabledIds)
        developer.validate(enabledIds)
        reviewer.validate(enabledIds)
        require(maxCalls in 1..40 && maxObservedTokens in 1..1_000_000)
    }
    override fun toString() = "ProviderSettings(profiles=${profiles.size}, credentials=redacted)"
}
