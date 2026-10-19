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
import androidx.activity.SystemBarStyle
import android.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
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
            val darkTheme by model.darkTheme.collectAsStateWithLifecycle()
            SideEffect {
                if (darkTheme) enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
                else enableEdgeToEdge(SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT), SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
            }
            var requested by rememberSaveable { mutableStateOf(false) }
            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                model.refresh()
            }
            SignalCheckerTheme(darkTheme = darkTheme) {
                SignalScreen(
                    state = state,
                    onSelectSim = model::selectSim,
                    onRetry = model::refresh,
                    onSelectSource = model::selectSource,
                    darkTheme = darkTheme,
                    onToggleTheme = model::toggleTheme,
                    onPermission = {
                        if (requested && !shouldShowRequestPermissionRationale(Manifest.permission.READ_PHONE_STATE)) {
                            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
                        } else {
                            requested = true
                            permission.launch(Manifest.permission.READ_PHONE_STATE)
                        }
                    },
                    onSettings = { startActivity(Intent(if (state.source == SignalSource.WIFI) Settings.ACTION_WIFI_SETTINGS else Settings.ACTION_WIRELESS_SETTINGS)) },
                )
            }
        }
    }

    override fun onStart() { super.onStart(); model.start() }
    override fun onStop() { model.stop(); super.onStop() }
}
