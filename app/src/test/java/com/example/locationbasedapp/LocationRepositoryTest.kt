package com.example.locationbasedapp

import org.junit.Assert.*
import org.junit.Test

class LocationRepositoryTest {
    private val repo = LocationRepository()
    private val fix = LocationData(12.0, 77.0, 5f, null, 100L)

    @Test fun duplicateStartPreservesSession() {
        assertFalse(repo.state.value.active)
        repo.begin()
        repo.record(fix)
        repo.begin()
        assertEquals(TrackingState(true, fix, 1), repo.state.value)
    }

    @Test fun stopIgnoresLateFixAndRestartResets() {
        repo.begin()
        repo.record(fix)
        repo.end()
        repo.record(fix.copy(timestamp = 200L))
        assertEquals(TrackingState(false, fix, 1), repo.state.value)
        repo.begin()
        assertEquals(TrackingState(active = true), repo.state.value)
    }

    @Test fun destructionPreservesFailureUntilRetry() {
        repo.begin()
        repo.end("Denied")
        repo.end()
        assertEquals("Denied", repo.state.value.status)
        repo.begin()
        assertNull(repo.state.value.error)
    }
}
