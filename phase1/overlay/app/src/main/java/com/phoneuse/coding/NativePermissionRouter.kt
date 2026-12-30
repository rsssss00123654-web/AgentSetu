package com.phoneuse.coding

/** Native permission state is sampled from Android at the dispatch boundary, not model output. */
internal enum class NativeRoute { SUPERVISED_MOBILE, UI_RELAY, TERMUX_RELAY }
internal enum class NativeBlock { ACCESSIBILITY, TERMUX_SERVICE, TERMUX_COMMAND }
internal data class NativePermissionState(val accessibilityConnected: Boolean, val termuxCommandGranted: Boolean,
    val termuxServiceAvailable: Boolean = true)

internal object NativePermissionRouter {
    fun blocked(route: NativeRoute, state: NativePermissionState): NativeBlock? = when {
        !state.accessibilityConnected -> NativeBlock.ACCESSIBILITY
        route == NativeRoute.TERMUX_RELAY && !state.termuxServiceAvailable -> NativeBlock.TERMUX_SERVICE
        route == NativeRoute.TERMUX_RELAY && !state.termuxCommandGranted -> NativeBlock.TERMUX_COMMAND
        else -> null
    }
}
