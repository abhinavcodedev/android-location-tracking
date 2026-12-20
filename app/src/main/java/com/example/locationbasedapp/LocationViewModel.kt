package com.example.locationbasedapp

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

@HiltViewModel
class LocationViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: LocationRepository
) : ViewModel() {
    val state = repository.state
    private fun service() = Intent(context, LocationTrackingService::class.java)

    fun start() {
        if (state.value.active) return
        repository.begin()
        try {
            if (context.startForegroundService(service()) == null)
                repository.end("Service unavailable")
        } catch (e: SecurityException) {
            repository.end("Check location permission and retry.")
        } catch (e: IllegalStateException) {
            repository.end("Start tracking while this screen is visible.")
        }
    }

    fun stop() {
        if (!context.stopService(service())) repository.end()
    }
}
