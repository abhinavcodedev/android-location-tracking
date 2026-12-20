package com.example.locationbasedapp

import android.Manifest.permission.*
import android.annotation.SuppressLint
import android.content.*
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.location.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject

data class LocationData(
    val latitude: Double, val longitude: Double, val accuracy: Float?,
    val speed: Float?, val timestamp: Long
)

interface LocationClient {
    fun updates(): Flow<LocationData>
}

class FusedClient @Inject constructor(@ApplicationContext private val context: Context) : LocationClient {
    private val provider = LocationServices.getFusedLocationProviderClient(context)
    private val manager = context.getSystemService(LocationManager::class.java)!!

    @SuppressLint("MissingPermission")
    override fun updates() = callbackFlow<LocationData> {
        val precise = context.checkSelfPermission(ACCESS_FINE_LOCATION) == PERMISSION_GRANTED
        if (!precise && context.checkSelfPermission(ACCESS_COARSE_LOCATION) != PERMISSION_GRANTED)
            throw SecurityException("Location access required")
        val priority = if (precise) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
        val request = LocationRequest.Builder(priority, 10_000L)
            .setMinUpdateIntervalMillis(5_000L).setMaxUpdateAgeMillis(0).build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                for (fix in result.locations) {
                    trySend(LocationData(fix.latitude, fix.longitude,
                        fix.accuracy.takeIf { fix.hasAccuracy() },
                        fix.speed.takeIf { fix.hasSpeed() }, fix.time))
                }
            }
        }
        fun checkSettings() {
            if (!LocationManagerCompat.isLocationEnabled(manager))
                close(IllegalStateException("Turn on device Location and start again."))
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = checkSettings()
        }
        ContextCompat.registerReceiver(context, receiver,
            IntentFilter(LocationManager.MODE_CHANGED_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
        val closed = java.util.concurrent.atomic.AtomicBoolean()
        try {
            if (!LocationManagerCompat.isLocationEnabled(manager)) {
                throw IllegalStateException("Turn on device Location and start again.")
            } else {
                provider.requestLocationUpdates(request, callback, Looper.getMainLooper())
                    .addOnFailureListener { close(it) }
                    .addOnCanceledListener { close(IllegalStateException("Request cancelled")) }
                    .addOnSuccessListener {
                        if (closed.get()) provider.removeLocationUpdates(callback)
                    }
            }
            // A late registration success must also remove this callback.
            awaitClose { closed.set(true) }
        } finally {
            closed.set(true)
            context.unregisterReceiver(receiver)
            provider.removeLocationUpdates(callback)
        }
    }
}
