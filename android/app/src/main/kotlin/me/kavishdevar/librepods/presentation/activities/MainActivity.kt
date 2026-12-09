/*
    LibrePods - AirPods liberated from Apple’s ecosystem
    Copyright (C) 2025 LibrePods contributors

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/

package me.kavishdevar.librepods.presentation.activities

import android.app.Activity
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import me.kavishdevar.librepods.BuildConfig
import me.kavishdevar.librepods.LibrePodsApplication
import me.kavishdevar.librepods.data.app.Design
import me.kavishdevar.librepods.data.app.NightTheme
import me.kavishdevar.librepods.presentation.design.LibrePodsTheme
import me.kavishdevar.librepods.presentation.navigation.NavigationRoot
import me.kavishdevar.librepods.presentation.utils.LocalDebugMode

class MainActivity : ComponentActivity() {
    private val app by lazy { application as LibrePodsApplication }
    val appDataRepository by lazy { app.appDataRepository }
    val deviceManager by lazy { app.deviceManager }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by appDataRepository.settings.collectAsState()

            val systemDarkTheme = isSystemInDarkTheme()

            val darkTheme = when (settings.nightMode) {
                NightTheme.Dark -> true
                NightTheme.Light -> false
                NightTheme.System -> systemDarkTheme
            }

            val view = LocalView.current
            val window = (view.context as Activity).window

            LaunchedEffect(darkTheme) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            }

            LaunchedEffect(settings.useHighestRefreshRate) {
                if (settings.useHighestRefreshRate) {
                    val display = getSystemService(DisplayManager::class.java)
                        .getDisplay(Display.DEFAULT_DISPLAY)

                    val highest = display.supportedModes
                        .maxByOrNull { it.refreshRate }

                    highest?.let {
                        window.attributes = window.attributes.apply {
                            preferredRefreshRate = it.refreshRate
                        }
                    }
                } else {
                    window.attributes = window.attributes.apply {
                        preferredRefreshRate = 0f
                    }
                }
            }

            CompositionLocalProvider(
                LocalDebugMode provides settings.debugMode
            ) {
                LibrePodsTheme(
                    design = Design(
                        system = settings.designSystem,
                        iconStyle = settings.iconStyle,
                        blurTopBarInMaterial = settings.blurTopBarInMaterial,
                        progressiveBlurEnabled = settings.progressiveBlurTopBar,
                        hazePerformanceMode = settings.hazePerformanceMode,
                        hazeBlurStyle = settings.hazeBlurStyle,
                        colorStyle = settings.colorStyle,
                        paletteStyle = settings.paletteStyle,
                        overrideMaterialColor = settings.overrideMaterialColor,
                        contrastLevel = settings.contrastLevel,
                        amoledMode = settings.amoledMode
                    ),
                    accessibilitySettings = settings.accessibilitySettings,
                    fontSettings = settings.fontSettings,
                    darkTheme = darkTheme
                ) {
                    Main()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (appDataRepository.state.value.hasCompletedOnboarding) {
            deviceManager.start()
        }
    }

    override fun onStop() {
        deviceManager.stop()
        super.onStop()
    }
}

@Composable
fun Main() {
    val app = LocalContext.current.applicationContext as LibrePodsApplication
    val appDataRepository = app.appDataRepository
    val deviceManager = app.deviceManager
    val appState by appDataRepository.state.collectAsState()

    val onboardingComplete = appState.hasCompletedOnboarding

    val currentVersion = BuildConfig.VERSION_NAME.removeSuffix("-debug").removeSuffix("-play")
    val lastVersionShown = appState.lastVersionShown
    val releaseNotesShown = lastVersionShown == currentVersion

    val devicesState = deviceManager.devices.collectAsState()

    NavigationRoot(
        showReleaseNotes = !releaseNotesShown,
        updatesShown = {
            appDataRepository.updateState {
                it.copy(lastVersionShown = currentVersion)
            }
        },
        showOnboarding = !onboardingComplete,
        onboardingComplete = {
            appDataRepository.updateState {
                it.copy(hasCompletedOnboarding = true)
            }
            deviceManager.start()
        },
        devicesState = devicesState
    )
}
