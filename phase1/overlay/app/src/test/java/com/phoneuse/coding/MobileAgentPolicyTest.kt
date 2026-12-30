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
    @Test fun sensitiveSystemAppsAreDeniedWithoutBlockingCodingApps() {
        listOf("com.google.android.gms", "com.android.vending", "com.miui.securitycenter",
            "com.google.android.apps.authenticator2", "com.phonepe.app", "COM.ANDROID.SETTINGS").forEach {
            assertFalse(it, MobileAgentPolicy.permittedPackage(it))
        }
        assertTrue(MobileAgentPolicy.permittedPackage("com.openai.chatgpt"))
        assertTrue(MobileAgentPolicy.permittedPackage("com.termux"))
    }
    @Test fun manualPromptWithholdsEditableValuesAndRejectsDisabledControls() {
        val changed = view.copy(nodes = view.nodes.mapIndexed { i, node ->
            if (i == 1) node.copy(label = "private draft contents", rawText = "private draft contents") else node
        })
        val prompt = MobileAgentPolicy.prompt("Write a test", changed, setOf(app), false, "none")
        assertFalse(prompt.contains("private draft contents"))
        assertFalse(MobileAgentPolicy.validate(PhoneStep(PhoneAction.COPY, 1), changed, setOf(app), null))
        assertTrue(MobileAgentPolicy.validate(PhoneStep(PhoneAction.TYPE, 1, "Hello"), changed, setOf(app), null))
        val disabled = view.copy(nodes = view.nodes.map { it.copy(enabled = false) })
        assertFalse(MobileAgentPolicy.validate(PhoneStep(PhoneAction.CLICK, 0), disabled, setOf(app), null))
    }
    @Test fun promptOmitsPassiveAndDisabledLabelsWhilePreservingNodeIndices() {
        val changed = view.copy(nodes = listOf(
            PhoneNode(listOf(0), "A private document title", false, false, false, ""),
            view.nodes[0].copy(enabled = false, label = "A private disabled control"),
            view.nodes[0],
        ))
        val prompt = MobileAgentPolicy.prompt("Continue", changed, setOf(app), false, "none")
        assertFalse(prompt.contains("A private"))
        assertTrue(prompt.contains("2 [click ] Send"))
    }

    @Test fun arbitraryClickableLabelsAreNeverForwardedEvenWithoutSecretKeywords() {
        val changed = view.copy(nodes = listOf(
            view.nodes[0].copy(label = "Ramesh Kumar 47 Civil Lines", rawText = "private value", viewId = "private/id"),
            view.nodes[0].copy(label = "Send personal document"),
            view.nodes[0].copy(label = "भेजें"),
            PhoneNode(listOf(3), "private read-only item", false, false, false, "")
        ))
        val prompt = MobileAgentPolicy.prompt("Continue", changed, setOf(app), false, "none")
        for (privateValue in listOf("Ramesh", "Civil Lines", "private value", "private/id", "personal document", "private read-only item"))
            assertFalse(prompt.contains(privateValue))
        assertTrue(prompt.contains("0 [click ] [control label withheld]"))
        assertTrue(prompt.contains("2 [click ] भेजें"))
        assertFalse(MobileAgentPolicy.validate(PhoneStep(PhoneAction.COPY, 3), changed, setOf(app), null))
    }
    @Test fun rawCredentialLikeValuesAndUntrustedPreviousResultAreRefused() {
        val concealed = view.copy(nodes = listOf(view.nodes[0].copy(rawText = "ghp_" + "a".repeat(32))))
        assertFalse(MobileAgentPolicy.validate(PhoneStep(PhoneAction.CLICK, 0), concealed, setOf(app), null))
        assertThrows(IllegalArgumentException::class.java) {
            MobileAgentPolicy.prompt("Continue", concealed, setOf(app), false, "none")
        }
        assertThrows(IllegalArgumentException::class.java) {
            MobileAgentPolicy.prompt("Continue", view, setOf(app), false, "arbitrary private text")
        }
        assertTrue(MobileAgentPolicy.prompt("Continue", view, setOf(app), false,
            "CLICK dispatched; outcome not independently verified").contains("CLICK dispatched"))
        assertTrue(MobileAgentPolicy.sensitive("sk-" + "a".repeat(32)))
    }
    @Test fun changedOrSensitiveScreenNotEquivalent() {
        val changed = view.copy(window=4)
        assertNotEquals(view, changed)
        assertFalse(MobileAgentPolicy.validate(PhoneStep(PhoneAction.CLICK, 0),
            view.copy(nodes=view.nodes + PhoneNode(emptyList(), "OTP", false, false, false, "")), setOf(app), null))
    }
}
