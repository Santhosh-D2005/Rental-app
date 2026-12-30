package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NearbyNotificationHelper {
    const val CHANNEL_ID = "nearby_homes"
    const val EXTRA_PROPERTY_ID = "extra_nearby_property_id"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Nearby Rental Homes",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts when homes appear within your chosen search radius."
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        } && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun notifyNearbyProperty(
        context: Context,
        property: Property,
        distanceKm: Double
    ): Boolean {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_PROPERTY_ID, property.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            property.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val distText = Formatters.formatDistance(distanceKm)
        val contentText =
            "${Formatters.formatInr(property.rentInr)}/mo · ${property.parsedPreference.shortLabel} · ${property.locality} ($distText)"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_basera_fg)
            .setContentTitle("New home nearby: ${property.title}")
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(property.id.hashCode(), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
