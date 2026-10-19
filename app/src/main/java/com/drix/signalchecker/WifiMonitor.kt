package com.drix.signalchecker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/** Passive connection callbacks only: no scans, network requests, or internet traffic. */
internal class WifiMonitor(private val context: Context, private val onUpdate: (MeterStatus, WifiSample?) -> Unit) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val wifi = context.getSystemService(WifiManager::class.java)
    private val samples = WifiSamples()
    private var callback: ConnectivityManager.NetworkCallback? = null
    private var receiver: BroadcastReceiver? = null
    private var generation = 0

    fun start() {
        stop()
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI)) {
            onUpdate(MeterStatus.UNSUPPORTED, null)
            return
        }
        val token = generation
        val listener = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                if (token != generation) return
                if (!wifi.isWifiEnabled) { samples.clear(); publish(); return }
                val info = capabilities.transportInfo as? WifiInfo
                samples.update(network.networkHandle, info?.rssi, info?.frequency,
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET), SystemClock.elapsedRealtime())
                publish()
            }
            override fun onLost(network: Network) {
                if (token != generation) return
                samples.remove(network.networkHandle)
                publish()
            }
        }
        val stateReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (token != generation) return
                if (!wifi.isWifiEnabled) samples.clear()
                publish()
            }
        }
        try {
            // The default callback omits location-sensitive fields such as SSID/BSSID.
            val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
            connectivity.registerNetworkCallback(request, listener, Handler(Looper.getMainLooper()))
            callback = listener
            val filter = IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION)
            if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(stateReceiver, filter)
            }
            receiver = stateReceiver
            publish()
        } catch (_: SecurityException) {
            stop()
            onUpdate(MeterStatus.ERROR, null)
        } catch (_: RuntimeException) {
            stop()
            onUpdate(MeterStatus.ERROR, null)
        }
    }

    fun stop() {
        generation++
        callback?.let { connectivity.unregisterNetworkCallback(it) }
        callback = null
        receiver?.let { context.unregisterReceiver(it) }
        receiver = null
        samples.clear()
    }

    private fun publish() {
        val sample = samples.current
        when {
            !wifi.isWifiEnabled -> onUpdate(MeterStatus.WIFI_OFF, null)
            sample == null -> onUpdate(MeterStatus.WIFI_DISCONNECTED, null)
            sample.reading == null -> onUpdate(MeterStatus.UNAVAILABLE, null)
            else -> onUpdate(MeterStatus.LIVE, sample)
        }
    }
}
