package com.example.locationbasedapp

import androidx.activity.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import java.text.DateFormat
import java.util.Date
import android.Manifest.permission.*
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.LocationManager
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.core.location.LocationManagerCompat
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.locationbasedapp.ui.theme.LocationBasedAppTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val model by viewModels<LocationViewModel>()

    private fun access() = when {
        checkSelfPermission(ACCESS_FINE_LOCATION) == PERMISSION_GRANTED -> "Precise"
        checkSelfPermission(ACCESS_COARSE_LOCATION) == PERMISSION_GRANTED -> "Approximate"
        else -> "No location access"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LocationBasedAppTheme {
                var permission by remember { mutableStateOf(access()) }
                var message by rememberSaveable { mutableStateOf("") }
                var pending by rememberSaveable { mutableStateOf(false) }
                var showLocationPrompt by rememberSaveable { mutableStateOf(false) }
                fun locationEnabled() = LocationManagerCompat.isLocationEnabled(
                    getSystemService(LocationManager::class.java)!!
                )
                if (showLocationPrompt) {
                    AlertDialog(
                        onDismissRequest = { showLocationPrompt = false },
                        title = { Text("Turn on device Location") },
                        text = { Text("Location is off on this phone. Turn it on in Settings, then return and tap Start Tracking.") },
                        confirmButton = {
                            TextButton(onClick = {
                                showLocationPrompt = false
                                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            }) { Text("Open Location settings") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showLocationPrompt = false }) { Text("Cancel") }
                        }
                    )
                }
                LifecycleResumeEffect(Unit) {
                    permission = access()
                    if (permission != "No location access") message = ""
                    onPauseOrDispose {}
                }
                val notifications = rememberLauncherForActivityResult(RequestPermission()) {
                    pending = true
                }
                fun authorized() {
                    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(POST_NOTIFICATIONS) != PERMISSION_GRANTED)
                        notifications.launch(POST_NOTIFICATIONS)
                    else pending = true
                }
                val location = rememberLauncherForActivityResult(RequestMultiplePermissions()) {
                    permission = access()
                    if (permission != "No location access") authorized()
                    else message = if (shouldShowRequestPermissionRationale(ACCESS_COARSE_LOCATION))
                        "Allow approximate or precise location to record a visit. Tap Start to retry."
                    else "Location denied. Enable it in App settings, then tap Start."
                }
                val state by model.state.collectAsStateWithLifecycle()
                val lifecycleState by lifecycle.currentStateFlow.collectAsState()
                LaunchedEffect(pending, lifecycleState) {
                    if (pending && lifecycleState == Lifecycle.State.RESUMED) {
                        pending = false
                        if (locationEnabled()) model.start()
                        else showLocationPrompt = true
                    }
                }
                val fix = state.latest
                val hidden = !androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()
                LocationScreen(state.status, permission, listOf(
                    "Updates" to state.count.toString(),
                    "Latitude" to (fix?.latitude?.toString() ?: "—"),
                    "Longitude" to (fix?.longitude?.toString() ?: "—"),
                    "Accuracy" to (fix?.accuracy?.let { "±$it m" } ?: "—"),
                    "Speed" to (fix?.speed?.let { "$it m/s" } ?: "—"),
                    "Measured at" to (fix?.let { DateFormat.getDateTimeInstance().format(Date(it.timestamp)) } ?: "—")
                ), state.active, message.ifBlank {
                    if (hidden) "Notifications disabled. Return here to stop tracking." else ""
                }, {
                    if (!locationEnabled()) showLocationPrompt = true
                    else if (access() == "No location access")
                        location.launch(arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION))
                    else authorized()
                }, model::stop, {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                })
            }
        }
    }
}
