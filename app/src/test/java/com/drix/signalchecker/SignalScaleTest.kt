package com.drix.signalchecker

import org.junit.Assert.*
import org.junit.Test

class SignalScaleTest {
    @Test fun practicalEndpointsAndMidpoint() {
        assertEquals(1, SignalScale.percent(-120, SignalMetric.LTE))
        assertEquals(100, SignalScale.percent(-80, SignalMetric.LTE))
        assertEquals(51, SignalScale.percent(-100, SignalMetric.LTE))
        assertEquals(63, SignalScale.percent(-95, SignalMetric.LTE))
    }

    @Test fun validReadingsClampToOneThroughOneHundred() {
        SignalMetric.entries.forEach { metric ->
            assertEquals(1, SignalScale.percent(metric.valid.first, metric))
            assertEquals(100, SignalScale.percent(metric.valid.last, metric))
            val values = metric.valid.map { SignalScale.percent(it, metric)!! }
            assertTrue(values.all { it in 1..100 })
            assertTrue(values.zipWithNext().all { (a, b) -> b >= a })
        }
    }

    @Test fun invalidAndAndroidUnavailableValuesProduceNoPercentage() {
        SignalMetric.entries.forEach { metric ->
            listOf(Int.MAX_VALUE, Int.MIN_VALUE, 0, 99, metric.valid.first - 1, metric.valid.last + 1).forEach {
                assertNull(SignalScale.percent(it, metric))
            }
        }
    }

    @Test fun barsAgreeWithPercentageIncludingBoundaries() {
        listOf(1 to 1, 25 to 1, 26 to 2, 50 to 2, 51 to 3, 75 to 3, 76 to 4, 100 to 4).forEach { (percent, bars) ->
            assertEquals(bars, SignalScale.bars(percent))
        }
    }

    @Test fun usesNetworkSpecificScale() {
        assertNotEquals(SignalScale.percent(-90, SignalMetric.LTE), SignalScale.percent(-90, SignalMetric.GSM))
    }

    @Test fun nrWinsOverLteWhenBothHaveValidReadings() {
        val nr = RadioReading(-110, SignalMetric.NR)
        assertEquals(nr, SignalScale.select(listOf(RadioReading(-80, SignalMetric.LTE), nr)))
    }

    @Test fun unavailableNrFallsBackToLteAndDoesNotInvent5gReading() {
        val lte = RadioReading(-100, SignalMetric.LTE)
        assertEquals(lte, SignalScale.select(listOf(RadioReading(Int.MAX_VALUE, SignalMetric.NR), lte)))
        assertNull(SignalScale.select(emptyList()))
        assertNull(SignalScale.select(listOf(RadioReading(Int.MAX_VALUE, SignalMetric.LTE))))
    }
}
