package com.example.locationbasedapp

import android.app.Application
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent

@HiltAndroidApp
class TrackerApp : Application()

@Module
@InstallIn(SingletonComponent::class)
abstract class LocationModule {
    @Binds abstract fun client(implementation: FusedClient): LocationClient
}
