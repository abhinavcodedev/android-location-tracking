package com.example.locationbasedapp

import android.app.*
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

object TrackingNotification {
    const val ID = 101
    const val STOP = "com.example.locationbasedapp.STOP"
    private const val CHANNEL = "visits"

    fun create(context: Context): Notification {
        val manager = checkNotNull(context.getSystemService(NotificationManager::class.java))
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Field visits", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(context, 1,
            Intent(context, LocationTrackingService::class.java).setAction(STOP),
            PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Location tracking active")
            .setContentText("Tap to view this visit")
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(0, "Stop Tracking", stop)
            .build()
    }
}
