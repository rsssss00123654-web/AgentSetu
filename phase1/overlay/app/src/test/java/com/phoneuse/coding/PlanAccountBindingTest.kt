package com.phoneuse.coding

import com.phoneuse.auth.PlanTokens
import com.phoneuse.model.ModelAuth
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Test

class PlanAccountBindingTest {
    @Test fun lossOfPlanGrantDuringRefreshWithholdsHeaders() = runBlocking {
        var eligible: String? = "approved"
        val delegate = object : ModelAuth {
            override val baseUrl = "https://api.example.invalid"
            override val unauthorizedMessage = "Fixture unauthorized"
            override suspend fun headers(): Map<String, String> {
                eligible = null
                return mapOf("Authorization" to "Bearer refreshed-fixture")
            }
            override suspend fun onUnauthorized() = error("A removed plan grant must prevent another refresh")
        }
        val auth = accountBoundPlanAuth(delegate, Mutex(), "approved") { eligible }
        assertTrue(runCatching { auth.headers() }.isFailure)
        assertFalse(auth.onUnauthorized())
    }
    @Test fun authenticationNeverUsesCredentialsFromAnotherAccount() = runBlocking {
        var active = "approved"
        var requests = 0
        var refreshes = 0
        val delegate = object : ModelAuth {
            override val baseUrl = "https://api.example.invalid"
            override val unauthorizedMessage = "Fixture unauthorized"
            override suspend fun headers(): Map<String, String> {
                requests++
                return mapOf("Authorization" to "Bearer fixture")
            }
            override suspend fun onUnauthorized(): Boolean { refreshes++; return true }
        }
        val auth = accountBoundPlanAuth(delegate, Mutex(), "approved") { active }
        assertEquals("Bearer fixture", auth.headers()["Authorization"])
        assertTrue(auth.onUnauthorized())
        active = "another"
        assertTrue(runCatching { auth.headers() }.isFailure)
        assertFalse(auth.onUnauthorized(emptyMap()))
        assertEquals(1, requests)
        assertEquals(1, refreshes)
    }

    @Test fun fingerprintUsesValidatedSubjectAndRegistrationInsteadOfTokenValues() {
        val initial = PlanTokens("client-a", "fixture-id", "fixture-access", "fixture-refresh", 10, emptyList(), "subject-a")
        val fingerprint = checkNotNull(planAccountFingerprint(initial))
        assertEquals(fingerprint, planAccountFingerprint(initial.copy(accessToken = "rotated", expiresAt = 20)))
        assertNotEquals(fingerprint, planAccountFingerprint(initial.copy(clientId = "client-b")))
        assertNotEquals(fingerprint, planAccountFingerprint(initial.copy(subject = "subject-b")))
        assertNull(planAccountFingerprint(initial.copy(subject = null)))
        val legacy = ProviderProfile("legacy", ProviderKind.CHATGPT, "fixture")
        assertNotNull(ProviderSettings(profiles = listOf(legacy)).profileBlock(legacy, PlanStatus.READY))
        assertNull(ProviderSettings().profileBlock(legacy.copy(planAccountFingerprint = fingerprint), PlanStatus.READY))
    }
}
