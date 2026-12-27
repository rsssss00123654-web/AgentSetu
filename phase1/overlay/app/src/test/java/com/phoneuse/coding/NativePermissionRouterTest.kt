package com.phoneuse.coding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NativePermissionRouterTest {
    @Test fun noRouteCanRunWithoutAccessibility() {
        for (route in NativeRoute.values()) {
            assertEquals(NativeBlock.ACCESSIBILITY,
                NativePermissionRouter.blocked(route, NativePermissionState(false, true)))
        }
    }

    @Test fun onlyTermuxRouteRequiresCommandPermission() {
        val state = NativePermissionState(true, false)
        assertNull(NativePermissionRouter.blocked(NativeRoute.SUPERVISED_MOBILE, state))
        assertNull(NativePermissionRouter.blocked(NativeRoute.UI_RELAY, state))
        assertEquals(NativeBlock.TERMUX_COMMAND, NativePermissionRouter.blocked(NativeRoute.TERMUX_RELAY, state))
    }

    @Test fun revokedPermissionBlocksNextDispatch() {
        assertNull(NativePermissionRouter.blocked(NativeRoute.TERMUX_RELAY, NativePermissionState(true, true)))
        assertEquals(NativeBlock.TERMUX_COMMAND,
            NativePermissionRouter.blocked(NativeRoute.TERMUX_RELAY, NativePermissionState(true, false)))
    }
}
