package com.phoneuse.coding

internal class RelayTargetBlocked(val diagnostic: String) : IllegalStateException(diagnostic)

internal fun requireRelayAnchor(view: PhoneView, endpoint: RelayEndpoint) {
    if (view.app != endpoint.pkg) throw RelayTargetBlocked("The active app does not match the configured destination.")
    when (view.nodes.count { !it.edit && it.label == endpoint.anchor }) {
        0 -> throw RelayTargetBlocked("The configured conversation anchor is missing.")
        1 -> Unit
        else -> throw RelayTargetBlocked("The configured conversation anchor is ambiguous.")
    }
}

internal fun requireRelayControl(view: PhoneView, selector: String, edit: Boolean): PhoneNode {
    val matches = view.nodes.filter { it.edit == edit && (it.label == selector || it.viewId == selector) }
    val control = if (edit) "composer" else "Send control"
    return when (matches.size) {
        0 -> throw RelayTargetBlocked("The configured $control is missing.")
        1 -> matches.single()
        else -> throw RelayTargetBlocked("The configured $control is ambiguous.")
    }
}

internal enum class SelectorState { UNIQUE, MISSING, AMBIGUOUS, DISABLED, DRAFT_PRESENT, UNSAFE, ACTIVE, ABSENT }

internal data class RelaySelectorPreview(
    val packageMatches: Boolean,
    val anchor: SelectorState?,
    val composer: SelectorState?,
    val send: SelectorState?,
    val busy: SelectorState?,
) {
    fun summary(): String = if (!packageMatches) "Wrong app. Open the configured destination manually."
    else "Anchor: $anchor · composer: $composer · Send: $send · busy: $busy. " +
        "Send may be absent until a draft exists. This read-only check does not verify account or workspace identity."
}

/** Local selector checks only. No raw labels, draft text, IDs or screen contents in results. */
internal fun previewRelaySelectors(view: PhoneView, endpoint: RelayEndpoint): RelaySelectorPreview {
    if (view.app != endpoint.pkg) return RelaySelectorPreview(false, null, null, null, null)
    fun count(matches: Int) = when (matches) {
        0 -> SelectorState.MISSING
        1 -> SelectorState.UNIQUE
        else -> SelectorState.AMBIGUOUS
    }
    fun control(selector: String, edit: Boolean): SelectorState {
        val candidates = view.nodes.filter { it.edit == edit && (it.label == selector || it.viewId == selector) }
        if (candidates.size != 1) return count(candidates.size)
        val node = candidates.single()
        return when {
            !node.enabled -> SelectorState.DISABLED
            edit && node.rawText.isNotBlank() && !node.hint -> SelectorState.DRAFT_PRESENT
            !edit && (!node.click || com.phoneuse.risk.RiskGuard.classify(node.label, view.app) !=
                com.phoneuse.risk.RiskCategory.SEND) -> SelectorState.UNSAFE
            else -> SelectorState.UNIQUE
        }
    }
    return RelaySelectorPreview(
        true, count(view.nodes.count { !it.edit && it.label == endpoint.anchor }),
        control(endpoint.input, true), control(endpoint.send, false),
        if (view.nodes.any { it.label == endpoint.busy }) SelectorState.ACTIVE else SelectorState.ABSENT,
    )
}
