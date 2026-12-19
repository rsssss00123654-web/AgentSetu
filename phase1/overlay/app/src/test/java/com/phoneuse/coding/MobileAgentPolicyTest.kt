package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Test

class MobileAgentPolicyTest {
    private val app = "com.example.chat"
    private val view = PhoneView(app, 3, listOf(
        PhoneNode(listOf(0), "Send", true, false, false, "0 0 1 1"),
        PhoneNode(listOf(1), "Message", false, true, false, "0 1 1 2"),
        PhoneNode(listOf(2), "Delete account", true, false, false, "0 2 1 3")
    ))
    @Test fun exactTargetAndPermittedAction() {
        val step = MobileAgentPolicy.parse("""{"action":"CLICK","node":0}""")
        assertTrue(MobileAgentPolicy.validate(step, view, setOf(app), null))
        assertFalse(MobileAgentPolicy.validate(step, view, setOf("com.other.app"), null))
        assertFalse(MobileAgentPolicy.validate(step.copy(node=2), view, setOf(app), null))
    }
    @Test fun deniesUnknownAndExtraArguments() {
        listOf("""{"action":"SHELL","text":"anything"}""", """{"action":"CLICK","node":0,"admin":true}""",
            """{"action":"TYPE","node":1,"text":"password: secret"}""", """{"action":"DONE","node":1}""").forEach {
            assertTrue(runCatching { MobileAgentPolicy.parse(it) }.isFailure)
        }
    }
    @Test fun relayIsBoundedAndPackageScoped() {
        val paste = PhoneStep(PhoneAction.PASTE, 1)
        assertFalse(MobileAgentPolicy.validate(paste, view, setOf(app), null))
        assertTrue(MobileAgentPolicy.validate(paste, view, setOf(app), "hello"))
        assertFalse(MobileAgentPolicy.validate(paste, view, setOf(app), "access token"))
        assertFalse(MobileAgentPolicy.validate(PhoneStep(PhoneAction.OPEN, text="com.other.app"), view, setOf(app), null))
        assertFalse(MobileAgentPolicy.permittedPackage("com.android.settings"))
    }
    @Test fun changedOrSensitiveScreenNotEquivalent() {
        val changed = view.copy(window=4)
        assertNotEquals(view, changed)
        assertFalse(MobileAgentPolicy.validate(PhoneStep(PhoneAction.CLICK, 0),
            view.copy(nodes=view.nodes + PhoneNode(emptyList(), "OTP", false, false, false, "")), setOf(app), null))
    }
}
