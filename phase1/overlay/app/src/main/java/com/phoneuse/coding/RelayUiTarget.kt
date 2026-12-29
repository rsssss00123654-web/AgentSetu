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
