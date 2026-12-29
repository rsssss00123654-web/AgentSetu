package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Test

class RelayUiTargetTest {
    private val destination = RelayEndpoint("com.example.app", "", "Project A", "Composer", "Send", "Working")
    private val title = PhoneNode(listOf(0), "Project A", false, false, false, "")
    private val composer = PhoneNode(listOf(1), "Message", true, true, false, "", viewId = "Composer")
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
}
