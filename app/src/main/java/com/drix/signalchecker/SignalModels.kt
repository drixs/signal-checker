package com.drix.signalchecker

import kotlin.math.ceil
import kotlin.math.roundToInt

/** App-defined practical ranges, not a percentage of physical power or internet speed. */
enum class SignalMetric(val network: String, val label: String, val weak: Int, val strong: Int, val valid: IntRange) {
    NR("5G", "SS-RSRP", -120, -80, -156..-31),
    LTE("4G", "RSRP", -120, -80, -140..-43),
    WCDMA("3G", "RSCP", -115, -75, -120..-24),
    TDSCDMA("3G", "RSCP", -110, -70, -120..-24),
    GSM("2G", "RSSI", -110, -70, -113..-51),
    CDMA("CDMA", "RSSI", -110, -75, -120..-30);
}

data class RadioReading(val dbm: Int, val metric: SignalMetric) {
    val percent: Int get() = SignalScale.percent(dbm, metric) ?: error("Invalid reading")
    val bars: Int get() = SignalScale.bars(percent)
}

object SignalScale {
    fun percent(dbm: Int, metric: SignalMetric): Int? {
        if (dbm !in metric.valid) return null
        val fraction = (dbm - metric.weak).toDouble() / (metric.strong - metric.weak)
        return (1 + 99 * fraction.coerceIn(0.0, 1.0)).roundToInt()
    }

    fun bars(percent: Int): Int = ceil(percent.coerceIn(1, 100) / 25.0).toInt()

    // Use a fixed technology priority; never compare unlike dBm metrics by magnitude.
    fun select(readings: List<RadioReading>): RadioReading? = readings
        .filter { percent(it.dbm, it.metric) != null }
        .minByOrNull { it.metric.ordinal }
}

data class SimOption(val id: Int, val slot: Int, val name: String, val isDataSim: Boolean)
enum class MeterStatus { PERMISSION, UNSUPPORTED, NO_SIM, WAITING, LIVE, UNAVAILABLE, NO_SERVICE, AIRPLANE, ERROR }
data class MeterState(
    val sims: List<SimOption> = emptyList(),
    val selectedId: Int? = null,
    val status: MeterStatus = MeterStatus.PERMISSION,
    val reading: RadioReading? = null,
    val reportedAt: Long? = null,
)
