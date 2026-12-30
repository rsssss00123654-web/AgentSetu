package com.phoneuse.coding

/** Local prefix hints only. Never send a key to trial endpoints to determine its origin. */
internal object SmartProviderSetup {
    private val hints = listOf(
        "fm_" to ProviderKind.FREEMODEL,
        "sk-ant-" to ProviderKind.CLAUDE,
        "sk-or-v1-" to ProviderKind.OPENROUTER,
        "sk-proj-" to ProviderKind.OPENAI,
        "xai-" to ProviderKind.GROK,
        "AIza" to ProviderKind.GEMINI,
        "gsk_" to ProviderKind.GROQ,
        "nvapi-" to ProviderKind.NVIDIA,
        "csk-" to ProviderKind.CEREBRAS,
    )

    fun suggest(key: String): ProviderKind? {
        val value = key.trim()
        if (value.length !in 12..4096 || value.any { it.isWhitespace() || it.isISOControl() }) return null
        return hints.firstOrNull { (prefix, _) -> value.startsWith(prefix) }?.second
    }

    /** A catalog request has no selected model. The placeholder is never sent as a chat model. */
    fun catalogSettings(kind: ProviderKind, base: String, key: String,
        accountFingerprint: String? = null): Pair<ProviderSettings, ProviderProfile> {
        val profile = ProviderProfile("catalog-probe", kind, "catalog-probe", if (kind.needsBase) base.trim() else "",
            planAccountFingerprint = accountFingerprint)
        require(!kind.keyRequired || key.isNotBlank())
        require(kind != ProviderKind.CHATGPT || key.isEmpty())
        val settings = ProviderSettings(profiles = listOf(profile)).let {
            if (key.isEmpty()) it else it.withProfileKey(profile, key)
        }
        settings.validate()
        return settings to profile
    }

    /** Explicit user action only: keep existing ordering and never silently replace consensus. */
    fun addFallback(route: ProviderRoute, id: String): ProviderRoute {
        require(route.mode in setOf(ProviderMode.SINGLE, ProviderMode.FALLBACK, ProviderMode.SMART_AUTO))
        if (id in route.profileIds) return route
        require(route.profileIds.size < 4)
        val ids = route.profileIds + id
        return ProviderRoute(if (ids.size == 1) ProviderMode.SINGLE else
            if (route.mode == ProviderMode.SMART_AUTO) ProviderMode.SMART_AUTO else ProviderMode.FALLBACK, ids)
    }
}
