package com.example.ui

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object NotificationHelper {
    private const val CHANNEL_ID = "weather_alerts"
    private const val CHANNEL_NAME = "Weather Alerts"
    private const val CHANNEL_DESC = "Weather situation updates and alerts"

    fun createNotificationChannel(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val importance = NotificationManager.IMPORTANCE_HIGH
                val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                    description = CHANNEL_DESC
                }
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notificationManager.createNotificationChannel(channel)
            }
        } catch (t: Throwable) {
            android.util.Log.e("NotificationHelper", "Failed to create notification channel", t)
        }
    }

    fun triggerWeatherAlert(context: Context, locationName: String, condition: String, temp: Float, aqi: Int) {
        val title: String
        val text: String

        val isExtremeHeat = temp >= 35.0f
        val isAqiBad = aqi > 100
        val cond = condition.lowercase()

        when {
            cond.contains("storm") || cond.contains("thunder") || cond.contains("lightning") -> {
                title = "⛈️ Severe Storm Alert!"
                text = "Aggressive thunder or lightning detected in $locationName. Remain indoors if possible."
            }
            cond.contains("rain") || cond.contains("drizzle") || cond.contains("shower") -> {
                title = "🌧️ Rainfall Notification"
                text = "Rain has started falling in $locationName. Keep an umbrella handy!"
            }
            isExtremeHeat -> {
                title = "🥵 Dangerous Heatwave Alert"
                text = "Severe heatwave warning in $locationName: ($temp°C). Stay hydrated and avoid outdoor exposure."
            }
            isAqiBad -> {
                title = "😷 Hazardous Air Quality Alert"
                text = "The Air Quality Index is critically low ($aqi) in $locationName. Protect yourself outdoors."
            }
            else -> {
                // Informative weather notification fallback
                title = "🌤️ Weather update: $locationName"
                text = "Weather is currently $condition at $temp°C."
            }
        }

        sendNotification(context, title, text)
    }

    private fun sendNotification(context: Context, title: String, message: String) {
        createNotificationChannel(context)

        // On Android 13 (API 33)+, check runtime permission first.
        if (Build.VERSION.SDK_INT >= 33) {
            val permission = "android.permission.POST_NOTIFICATIONS"
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                android.util.Log.w("NotificationHelper", "POST_NOTIFICATIONS not granted. Skipping notification.")
                return
            }
        }

        try {
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info) // Stable public system icon to prevent Resources$NotFoundException
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)

            val notificationManager = NotificationManagerCompat.from(context)
            notificationManager.notify(System.currentTimeMillis().toInt(), builder.build())
        } catch (t: Throwable) {
            android.util.Log.e("NotificationHelper", "Failed to build or show notification", t)
        }
    }
}
