package com.phoneuse.coding

import org.junit.Assert.*
import org.junit.Test

class AgentSetuPageTest {
    @Test fun liveVariantsRequireExplicitSimulationEntryUnlessRecoveringAnActiveRun() {
        assertFalse(showOfflineSimulation(hasLiveRoutes = true, selected = false, activeRun = false))
        assertTrue(showOfflineSimulation(hasLiveRoutes = true, selected = true, activeRun = false))
        assertTrue(showOfflineSimulation(hasLiveRoutes = true, selected = false, activeRun = true))
        assertTrue(showOfflineSimulation(hasLiveRoutes = false, selected = false, activeRun = false))
    }
    @Test fun restoredRoutesRespectVariantAndCurrentSession() {
        assertFalse(AgentSetuPage.HOST.available(false, false, true))
        assertFalse(AgentSetuPage.ACTIONS.available(false, false, true))
        assertTrue(AgentSetuPage.HOST.available(true, false, false))
        assertTrue(AgentSetuPage.ACTIONS.available(true, false, false))
        assertFalse(AgentSetuPage.ADVISORY.available(true, false, false))
        assertFalse(AgentSetuPage.CHAT.available(true, true, false))
        assertTrue(AgentSetuPage.CHAT.available(true, false, true))
        assertFalse(AgentSetuPage.PHONE_AGENT.available(true, false, true))
        assertTrue(AgentSetuPage.PHONE_AGENT.available(true, true, true))
        assertTrue(AgentSetuPage.PROVIDERS.available(false, false, false))
    }
}
