package com.phoneuse.coding

import com.phoneuse.security.SecretBox
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

class RelaySetupStoreTest {
    @Test fun storesOnlyValidatedRouteHintsAndClearsExplicitly() {
        var saved: String? = null
        val box = object : SecretBox {
            override fun seal(plain: String): String {
                checkPlain(plain)
                storedPlain = plain
                return "encrypted"
            }
            override fun open(sealed: String): String? = storedPlain.takeIf { sealed == "encrypted" }
            private var storedPlain = ""
        }
        val store = RelaySetupStore(box, { saved }, { saved = it; true })
        assertNull(store.load())
        val setup = RelaySetup("demo/repo", "feat/test", true, true)
        store.save(setup)
        assertEquals("encrypted", saved)
        assertEquals(setup, store.load())
        assertThrows(IllegalArgumentException::class.java) { store.save(setup.copy(branch = "main")) }
        assertEquals(setup, store.load())
        store.save(null)
        assertNull(store.load())
        saved = "corrupt"
        assertTrue(runCatching { store.load() }.isFailure)
    }

    private fun checkPlain(plain: String) {
        assertEquals(setOf("repository", "branch", "apiPlanning", "termux"), Json.parseToJsonElement(plain).jsonObject.keys)
    }
}
