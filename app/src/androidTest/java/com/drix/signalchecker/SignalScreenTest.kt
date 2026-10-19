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

    private fun liveState() = MeterState(
        sims = listOf(SimOption(1, 0, "Globe", true), SimOption(2, 1, "Smart", false)),
        selectedId = 1, status = MeterStatus.LIVE, reading = RadioReading(-95, SignalMetric.LTE),
    )
}
