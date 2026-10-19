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
    CDMA("CDMA", "RSSI", -110, -75, -120..-30),
    WIFI("Wi-Fi", "RSSI", -90, -50, -126..-1);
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
        .filter { it.metric != SignalMetric.WIFI && percent(it.dbm, it.metric) != null }
        .minByOrNull { it.metric.ordinal }
}

data class SimOption(val id: Int, val slot: Int, val name: String, val isDataSim: Boolean)
enum class SignalSource { CELLULAR, WIFI }
enum class MeterStatus { PERMISSION, UNSUPPORTED, NO_SIM, WAITING, LIVE, UNAVAILABLE, NO_SERVICE, AIRPLANE, ERROR, WIFI_OFF, WIFI_DISCONNECTED }
data class MeterState(
    val sims: List<SimOption> = emptyList(),
    val selectedId: Int? = null,
    val status: MeterStatus = MeterStatus.PERMISSION,
    val reading: RadioReading? = null,
    val reportedAt: Long? = null,
    val source: SignalSource = SignalSource.CELLULAR,
    val wifiFrequency: Int? = null,
)

fun wifiBand(frequency: Int?): String? = when (frequency) {
    in 2400..2500 -> "2.4 GHz"
    in 4900..5895 -> "5 GHz"
    in 5925..7125 -> "6 GHz"
    in 58320..70200 -> "60 GHz"
    else -> null
}

data class WifiSample(val reading: RadioReading?, val frequency: Int?, val internetCapable: Boolean, val reportedAt: Long?)

/** Keeps a disappearing network from leaving its signal on screen. Contains no Android objects. */
internal class WifiSamples {
    private val networks = linkedMapOf<Long, WifiSample>()
    val current: WifiSample? get() = networks.values.firstOrNull { it.internetCapable } ?: networks.values.firstOrNull()

    fun update(id: Long, rssi: Int?, frequency: Int?, internetCapable: Boolean, at: Long) {
        val reading = rssi?.takeIf { SignalScale.percent(it, SignalMetric.WIFI) != null }?.let { RadioReading(it, SignalMetric.WIFI) }
        val previous = networks[id]
        // A validation/capability change is not evidence of a new RSSI measurement.
        val timestamp = if (reading == null) null else if (previous?.reading == reading && previous.frequency == frequency) previous.reportedAt else at
        networks[id] = WifiSample(reading, frequency, internetCapable, timestamp)
    }

    fun remove(id: Long) { networks.remove(id) }
    fun clear() { networks.clear() }
}
