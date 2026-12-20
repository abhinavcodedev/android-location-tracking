package com.example.locationbasedapp

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.ServiceCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import javax.inject.Inject

@AndroidEntryPoint
class LocationTrackingService : Service() {
    @Inject lateinit var repository: LocationRepository
    @Inject lateinit var client: LocationClient
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collection: Job? = null

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == TrackingNotification.STOP) {
            collection?.cancel()
            stopSelf()
            return START_NOT_STICKY
        }
        if (collection?.isActive == true) return START_NOT_STICKY
        try {
            ServiceCompat.startForeground(this, TrackingNotification.ID,
                TrackingNotification.create(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            repository.begin()
            collection = scope.launch {
                try {
                    client.updates().collect { repository.record(it) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    fail(e)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            fail(e)
        }
        return START_NOT_STICKY
    }

    private fun fail(error: Exception) {
        repository.end(when (error) {
            is SecurityException -> "Location permission lost. Check App settings."
            is IllegalStateException -> error.message ?: "Location unavailable."
            else -> "Tracking failed. Check Google Play services and device settings."
        })
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        repository.end()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
