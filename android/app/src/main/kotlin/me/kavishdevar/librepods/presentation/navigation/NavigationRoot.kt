package me.kavishdevar.librepods.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.navigation3.runtime.NavBackStack
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.serializer
import me.kavishdevar.librepods.core.bluetooth.MacAddress
import me.kavishdevar.librepods.core.devices.AppleDevice
import me.kavishdevar.librepods.core.devices.ConnectionState
import me.kavishdevar.librepods.core.devices.Device

@Composable
fun rememberScreenNavBackStack(vararg elements: Screen): NavBackStack<Screen> {
    return rememberSerializable(serializer = serializer()) {
        NavBackStack(*elements)
    }
}

@Composable
fun NavigationRoot(
    showReleaseNotes: Boolean = false,
    updatesShown: () -> Unit = {},
    showOnboarding: Boolean = false,
    onboardingComplete: () -> Unit = {},
    devicesState: State<Map<MacAddress, Device<*, *, *>>>
) {
    val devices by devicesState

    val backStack = rememberScreenNavBackStack(
        when {
            showOnboarding -> Screen.Onboarding
            else -> Screen.DeviceList
        }
    )

    val connectedDevice by produceState<Device<*, *, *>?>(initialValue = null, key1 = devices) {
        val deviceList = devices.values.toList()
        if (deviceList.isEmpty()) {
            value = null
        } else {
            combine(
                deviceList.map { device -> device.connectionState.map { state -> device to state } }
            ) { pairs ->
                pairs.firstOrNull { (_, state) -> state == ConnectionState.CONNECTED }?.first
            }.collect { connected ->
                value = connected
            }
        }
    }

    LaunchedEffect(connectedDevice) {
        val device = connectedDevice
        if (device != null && !showOnboarding) {
            val targetScreen = when (device) {
                is AppleDevice -> Screen.AppleScreen(device.macAddress)
            }

            if (targetScreen !in backStack) {
                backStack.add(targetScreen)
            }
        }
    }

    AppNavGraph(
        backStack = backStack,
        devicesState = devicesState,
        showReleaseNotes = showReleaseNotes,
        updatesShown = updatesShown,
        onboardingComplete = onboardingComplete,
    )
}
