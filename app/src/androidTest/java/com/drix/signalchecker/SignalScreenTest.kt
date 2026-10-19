package com.drix.signalchecker

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsSelected

class SignalScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun showsPercentageRawReadingAndExplanation() {
        compose.setContent {
            SignalCheckerTheme { SignalScreen(liveState(), {}, {}, {}, {}) }
        }
        compose.onNodeWithText("63").assertIsDisplayed()
        compose.onNodeWithText("-95 dBm · RSRP").assertIsDisplayed()
        compose.onNodeWithText("Closer to zero means stronger.").assertIsDisplayed()
        compose.onNodeWithContentDescription("3 of 4 signal bars").assertIsDisplayed()
    }

    @Test fun simControlForwardsSelectedSubscription() {
        var selected: Int? = null
        compose.setContent {
            SignalCheckerTheme {
                SignalScreen(liveState(), { selected = it }, {}, {}, {})
            }
        }
        compose.onNodeWithContentDescription("SIM 2, Smart").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(2, selected) }
    }

    @Test fun permissionIsRequestedOnlyWhenButtonIsPressed() {
        var requests = 0
        compose.setContent {
            SignalCheckerTheme { SignalScreen(MeterState(), {}, { requests++ }, {}, {}) }
        }
        compose.runOnIdle { assertEquals(0, requests) }
        compose.onNodeWithText("Allow phone access").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, requests) }
    }

    @Test fun missingReadingDoesNotBecomeOnePercent() {
        compose.setContent {
            SignalCheckerTheme { SignalScreen(MeterState(status = MeterStatus.NO_SIM), {}, {}, {}, {}) }
        }
        compose.onNodeWithText("No active SIM").assertIsDisplayed()
        compose.onNodeWithContentDescription("Signal strength unavailable").assertIsDisplayed()
        compose.onNodeWithText("— dBm").assertIsDisplayed()
    }

    @Test fun wifiSelectionWorksWithoutRequestingPhonePermission() {
        val state = mutableStateOf(MeterState())
        var permissionRequests = 0
        compose.setContent {
            SignalCheckerTheme {
                SignalScreen(state.value, {}, { permissionRequests++ }, {}, {}, onSelectSource = {
                    state.value = MeterState(source = it, status = MeterStatus.WIFI_DISCONNECTED)
                })
            }
        }
        compose.onNodeWithText("Wi-Fi").performClick().assertIsSelected()
        compose.onNodeWithText("No Wi-Fi connection").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Allow phone access").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, permissionRequests) }
    }

    @Test fun wifiShowsRssiAndBandAndHidesSimControls() {
        compose.setContent {
            SignalCheckerTheme { SignalScreen(liveState().copy(source = SignalSource.WIFI,
                reading = RadioReading(-70, SignalMetric.WIFI), wifiFrequency = 5180), {}, {}, {}, {}) }
        }
        compose.onNodeWithText("51").assertIsDisplayed()
        compose.onNodeWithText("-70 dBm · RSSI").assertIsDisplayed()
        compose.onNodeWithText("Connected Wi-Fi  ·  5 GHz").assertIsDisplayed()
        compose.onNodeWithText("SELECT SIM").assertDoesNotExist()
    }

    @Test fun darkModeIsDefaultAndThemeSwitchWorks() {
        val dark = mutableStateOf(true)
        compose.setContent {
            SignalCheckerTheme(dark.value) { SignalScreen(liveState(), {}, {}, {}, {},
                darkTheme = dark.value, onToggleTheme = { dark.value = !dark.value }) }
        }
        compose.onNodeWithContentDescription("Switch to light mode").performClick()
        compose.onNodeWithContentDescription("Switch to dark mode").assertIsDisplayed()
    }

    @Test fun largeFontsKeepWifiSettingsReachable() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                SignalCheckerTheme { SignalScreen(MeterState(source = SignalSource.WIFI, status = MeterStatus.WIFI_OFF), {}, {}, {}, {}) }
            }
        }
        compose.onNodeWithText("Open Wi-Fi settings").performScrollTo().assertIsDisplayed()
    }

    private fun liveState() = MeterState(
        sims = listOf(SimOption(1, 0, "Globe", true), SimOption(2, 1, "Smart", false)),
        selectedId = 1, status = MeterStatus.LIVE, reading = RadioReading(-95, SignalMetric.LTE),
    )
}
