package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Test

class RelayUiTargetTest {
    private val destination = RelayEndpoint("com.example.app", "", "Project A", "Composer", "Send", "Working")
    private val title = PhoneNode(listOf(0), "Project A", false, false, false, "")
    // Android may expose the placeholder as text; isShowingHintText distinguishes it from a real draft.
    private val composer = PhoneNode(listOf(1), "Message", true, true, false, "", hint = true, viewId = "Composer")
    private val screen = PhoneView(destination.pkg, 7, listOf(title, composer))

    @Test fun validatesOnlyExactUniqueVisibleScope() {
        requireRelayAnchor(screen, destination)
        assertEquals(composer, requireRelayControl(screen, destination.input, edit = true))
        val duplicate = screen.copy(nodes = screen.nodes + title.copy(path = listOf(2)))
        assertTrue(assertThrows(RelayTargetBlocked::class.java) { requireRelayAnchor(duplicate, destination) }
            .diagnostic.contains("ambiguous"))
        assertThrows(RelayTargetBlocked::class.java) { requireRelayAnchor(screen.copy(app = "com.example.other"), destination) }
        assertThrows(RelayTargetBlocked::class.java) { requireRelayAnchor(screen.copy(nodes = listOf(composer)), destination) }
        assertThrows(RelayTargetBlocked::class.java) { requireRelayControl(screen, destination.input, edit = false) }
    }
    @Test fun previewReportsReadinessWithoutPrivateScreenLabels() {
        val send = PhoneNode(listOf(3), "Send", true, false, false, "")
        val busy = PhoneNode(listOf(4), "Working", false, false, false, "")
        val ready = previewRelaySelectors(screen.copy(nodes = screen.nodes + send), destination)
        assertEquals(SelectorState.UNIQUE, ready.anchor)
        assertEquals(SelectorState.UNIQUE, ready.composer)
        assertEquals(SelectorState.UNIQUE, ready.send)
        assertEquals(SelectorState.ABSENT, ready.busy)
        val draft = composer.copy(rawText = "private draft", hint = false)
        val changed = previewRelaySelectors(screen.copy(nodes = listOf(title, draft, send.copy(enabled = false), busy)), destination)
        assertEquals(SelectorState.DRAFT_PRESENT, changed.composer)
        assertEquals(SelectorState.DISABLED, changed.send)
        assertEquals(SelectorState.ACTIVE, changed.busy)
        assertFalse(changed.summary().contains("private draft"))
        assertEquals(SelectorState.AMBIGUOUS, previewRelaySelectors(screen.copy(nodes = screen.nodes + title), destination).anchor)
        assertFalse(previewRelaySelectors(screen.copy(app = "com.example.other"), destination).packageMatches)
    }
}
