package com.example.locationbasedapp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

data class TrackingState(
    val active: Boolean = false,
    val latest: LocationData? = null,
    val count: Int = 0,
    val error: String? = null
) {
    val status get() = error ?: when {
        !active -> "Stopped"
        latest == null -> "Waiting for a fix…"
        else -> "Tracking"
    }
}

@Singleton
class LocationRepository @Inject constructor() {
    private val mutable = MutableStateFlow(TrackingState())
    val state = mutable.asStateFlow()

    fun begin() = mutable.update { if (it.active) it else TrackingState(active = true) }
    fun record(data: LocationData) = mutable.update {
        if (it.active) it.copy(latest = data, count = it.count + 1) else it
    }
    fun end(error: String? = null) = mutable.update {
        it.copy(active = false, error = error ?: it.error)
    }
}
