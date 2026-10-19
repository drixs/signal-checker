package com.drix.signalchecker

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.net.toUri

class MainActivity : ComponentActivity() {
    private val model by lazy { ViewModelProvider(this)[SignalViewModel::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            var requested by rememberSaveable { mutableStateOf(false) }
            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                model.refresh()
            }
            SignalCheckerTheme {
                SignalScreen(
                    state = state,
                    onSelectSim = model::selectSim,
                    onRetry = model::refresh,
                    onPermission = {
                        if (requested && !shouldShowRequestPermissionRationale(Manifest.permission.READ_PHONE_STATE)) {
                            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
                        } else {
                            requested = true
                            permission.launch(Manifest.permission.READ_PHONE_STATE)
                        }
                    },
                    onSettings = { startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) },
                )
            }
        }
    }

    override fun onStart() { super.onStart(); model.start() }
    override fun onStop() { model.stop(); super.onStop() }
}
