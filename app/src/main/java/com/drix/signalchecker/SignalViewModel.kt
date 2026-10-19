package com.drix.signalchecker

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.telephony.CellSignalStrengthCdma
import android.telephony.CellSignalStrengthGsm
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.CellSignalStrengthTdscdma
import android.telephony.CellSignalStrengthWcdma
import android.telephony.ServiceState
import android.telephony.AccessNetworkConstants
import android.telephony.SignalStrength
import android.telephony.SubscriptionManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SignalViewModel(application: Application) : AndroidViewModel(application) {
    private val context: Context get() = getApplication<Application>()
    private val subscriptions = context.getSystemService(SubscriptionManager::class.java)
    private val telephony = context.getSystemService(TelephonyManager::class.java)
    private val mutableState = MutableStateFlow(MeterState())
    val state = mutableState.asStateFlow()
    private var started = false
    private var subscriptionListener: SubscriptionManager.OnSubscriptionsChangedListener? = null
    private var receiverRegistered = false
    private var radio: TelephonyManager? = null
    private var radioCallback: TelephonyCallback? = null
    private var generation = 0
    private var waitJob: Job? = null

    private val airplaneReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { reloadSims(force = true) }
    }

    fun start() {
        if (started) return
        started = true
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
            clear(MeterStatus.UNSUPPORTED)
            return
        }
        if (!hasPermission()) {
            clear(MeterStatus.PERMISSION)
            return
        }
        val listener = object : SubscriptionManager.OnSubscriptionsChangedListener() {
            override fun onSubscriptionsChanged() { if (started) reloadSims() }
        }
        try {
            subscriptionListener = listener
            subscriptions.addOnSubscriptionsChangedListener(context.mainExecutor, listener)
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(airplaneReceiver, IntentFilter(Intent.ACTION_AIRPLANE_MODE_CHANGED), Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(airplaneReceiver, IntentFilter(Intent.ACTION_AIRPLANE_MODE_CHANGED))
            }
            receiverRegistered = true
            reloadSims(force = true)
        } catch (_: SecurityException) {
            clear(MeterStatus.PERMISSION)
        } catch (_: UnsupportedOperationException) {
            clear(MeterStatus.UNSUPPORTED)
        }
    }

    fun stop() {
        started = false
        detachRadio()
        subscriptionListener?.let { subscriptions.removeOnSubscriptionsChangedListener(it) }
        subscriptionListener = null
        if (receiverRegistered) context.unregisterReceiver(airplaneReceiver)
        receiverRegistered = false
    }

    fun refresh() {
        stop()
        start()
    }

    fun selectSim(id: Int) {
        if (id == state.value.selectedId || state.value.sims.none { it.id == id }) return
        mutableState.update { it.copy(selectedId = id, reading = null, reportedAt = null) }
        if (started) observeSelectedSim()
    }

    private fun hasPermission() = context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
    private fun airplaneOn() = Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1

    @SuppressLint("MissingPermission")
    private fun reloadSims(force: Boolean = false) {
        if (!started) return
        if (!hasPermission()) {
            detachRadio()
            clear(MeterStatus.PERMISSION)
            return
        }
        try {
            val dataId = SubscriptionManager.getDefaultDataSubscriptionId()
            val sims = subscriptions.activeSubscriptionInfoList.orEmpty().map {
                SimOption(it.subscriptionId, it.simSlotIndex, it.displayName?.toString()?.takeIf(String::isNotBlank) ?: "SIM ${it.simSlotIndex + 1}", it.subscriptionId == dataId)
            }
            val old = state.value
            val selected = old.selectedId?.takeIf { id -> sims.any { it.id == id } }
                ?: sims.firstOrNull { it.isDataSim }?.id ?: sims.firstOrNull()?.id
            mutableState.update { it.copy(sims = sims, selectedId = selected) }
            if (force || selected != old.selectedId || radioCallback == null) observeSelectedSim()
        } catch (_: SecurityException) {
            detachRadio()
            clear(MeterStatus.PERMISSION)
        } catch (_: UnsupportedOperationException) {
            detachRadio()
            clear(MeterStatus.UNSUPPORTED)
        }
    }

    @SuppressLint("MissingPermission")
    private fun observeSelectedSim() {
        detachRadio()
        if (airplaneOn()) { clear(MeterStatus.AIRPLANE); return }
        val selected = state.value.selectedId ?: run { clear(MeterStatus.NO_SIM); return }
        clear(MeterStatus.WAITING)
        val token = generation
        val manager = telephony.createForSubscriptionId(selected)
        var serviceUnavailable = false
        val callback = object : TelephonyCallback(), TelephonyCallback.SignalStrengthsListener, TelephonyCallback.ServiceStateListener {
            override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                if (!started || token != generation || state.value.selectedId != selected || serviceUnavailable) return
                waitJob?.cancel()
                val reading = signalStrength.toReading()
                mutableState.update {
                    it.copy(status = if (reading == null) MeterStatus.UNAVAILABLE else MeterStatus.LIVE,
                        reading = reading, reportedAt = if (reading == null) null else signalStrength.timestampMillis)
                }
            }

            override fun onServiceStateChanged(serviceState: ServiceState) {
                if (!started || token != generation || state.value.selectedId != selected) return
                val registrations = serviceState.networkRegistrationInfoList.filter {
                    it.transportType == AccessNetworkConstants.TRANSPORT_TYPE_WWAN
                }
                // Check both voice and data registration, excluding Wi-Fi calling.
                serviceUnavailable = serviceState.state == ServiceState.STATE_POWER_OFF ||
                    (registrations.isNotEmpty() && registrations.none {
                        if (Build.VERSION.SDK_INT >= 35) it.isNetworkRegistered
                        else @Suppress("DEPRECATION") it.isRegistered
                    })
                if (serviceUnavailable) clear(if (airplaneOn()) MeterStatus.AIRPLANE else MeterStatus.NO_SERVICE)
                else if (state.value.status == MeterStatus.NO_SERVICE) {
                    clear(MeterStatus.WAITING)
                    scheduleTimeout(token)
                }
            }
        }
        radio = manager
        radioCallback = callback
        try {
            // No location or cell-identity access is needed for these callbacks.
            if (Build.VERSION.SDK_INT >= 33) {
                manager.registerTelephonyCallback(TelephonyManager.INCLUDE_LOCATION_DATA_NONE, context.mainExecutor, callback)
            } else {
                manager.registerTelephonyCallback(context.mainExecutor, callback)
            }
            scheduleTimeout(token)
        } catch (_: SecurityException) {
            detachRadio()
            clear(MeterStatus.PERMISSION)
        } catch (_: UnsupportedOperationException) {
            detachRadio()
            clear(MeterStatus.UNSUPPORTED)
        } catch (_: IllegalStateException) {
            detachRadio()
            clear(MeterStatus.ERROR)
        }
    }

    private fun scheduleTimeout(token: Int) {
        waitJob?.cancel()
        waitJob = viewModelScope.launch {
            delay(12_000)
            if (token == generation && state.value.status == MeterStatus.WAITING) clear(MeterStatus.UNAVAILABLE)
        }
    }

    private fun detachRadio() {
        generation++ // Queued callbacks from the previous SIM can no longer update the meter.
        waitJob?.cancel()
        radioCallback?.let { callback ->
            try { radio?.unregisterTelephonyCallback(callback) } catch (_: SecurityException) { /* Permission revoked. */ }
        }
        radioCallback = null
        radio = null
    }

    private fun clear(status: MeterStatus) {
        mutableState.update {
            if (status == MeterStatus.PERMISSION || status == MeterStatus.UNSUPPORTED) MeterState(status = status)
            else it.copy(status = status, reading = null, reportedAt = null)
        }
    }

    override fun onCleared() { stop() }
}

internal fun SignalStrength.toReading(): RadioReading? = SignalScale.select(cellSignalStrengths.mapNotNull {
    when (it) {
        is CellSignalStrengthNr -> RadioReading(it.ssRsrp, SignalMetric.NR)
        is CellSignalStrengthLte -> RadioReading(it.rsrp, SignalMetric.LTE)
        is CellSignalStrengthWcdma -> RadioReading(it.dbm, SignalMetric.WCDMA)
        is CellSignalStrengthTdscdma -> RadioReading(it.dbm, SignalMetric.TDSCDMA)
        is CellSignalStrengthGsm -> RadioReading(it.dbm, SignalMetric.GSM)
        is CellSignalStrengthCdma -> RadioReading(it.cdmaDbm, SignalMetric.CDMA)
        else -> null
    }
})
