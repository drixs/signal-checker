package com.drix.signalchecker

import org.junit.Assert.*
import org.junit.Test

class WifiSamplesTest {
    @Test fun wifiUsesItsOwnScaleAndRejectsDisconnectedSentinel() {
        assertEquals(1, SignalScale.percent(-90, SignalMetric.WIFI))
        assertEquals(51, SignalScale.percent(-70, SignalMetric.WIFI))
        assertEquals(100, SignalScale.percent(-50, SignalMetric.WIFI))
        assertNull(SignalScale.percent(-127, SignalMetric.WIFI))
        assertNull(SignalScale.percent(0, SignalMetric.WIFI))
    }

    @Test fun losingNetworkClearsItsReadingAndUsesRemainingConnection() {
        val samples = WifiSamples()
        samples.update(1, -50, 2412, true, 100)
        samples.update(2, -80, 5180, false, 200)
        assertEquals(-50, samples.current?.reading?.dbm)
        samples.remove(1)
        assertEquals(-80, samples.current?.reading?.dbm)
        samples.remove(2)
        assertNull(samples.current)
    }

    @Test fun internetCapabilityIsPreferredButNotRequired() {
        val samples = WifiSamples()
        samples.update(1, -80, 2412, false, 100)
        assertEquals(-80, samples.current?.reading?.dbm)
        samples.update(2, -60, 5180, true, 200)
        assertEquals(-60, samples.current?.reading?.dbm)
    }

    @Test fun capabilityChangeDoesNotMakeOldRssiAppearFresh() {
        val samples = WifiSamples()
        samples.update(1, -70, 2412, false, 100)
        samples.update(1, -70, 2412, true, 200)
        assertEquals(100L, samples.current?.reportedAt)
        samples.update(1, -71, 2412, true, 300)
        assertEquals(300L, samples.current?.reportedAt)
    }

    @Test fun invalidReadingNeverRetainsPreviousGoodSample() {
        val samples = WifiSamples()
        samples.update(1, -50, 2412, true, 100)
        samples.update(1, -127, 2412, true, 200)
        assertNull(samples.current?.reading)
        assertNull(samples.current?.reportedAt)
        samples.clear()
        assertNull(samples.current)
    }

    @Test fun wifiSamplesNeverEnterCellularSelection() {
        assertNull(SignalScale.select(listOf(RadioReading(-50, SignalMetric.WIFI))))
    }

    @Test fun frequencyLabelsHandleAllBandsAndUnknownValues() {
        assertEquals("2.4 GHz", wifiBand(2412))
        assertEquals("5 GHz", wifiBand(5180))
        assertEquals("6 GHz", wifiBand(6115))
        assertEquals("60 GHz", wifiBand(60480))
        assertNull(wifiBand(0))
        assertNull(wifiBand(null))
    }
}
