package com.example.concure.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.concure.MainActivity
import com.example.concure.R

object NotificationHelper {
    const val CHANNEL_ID_ALERTS = "concure_alerts"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = context.getString(R.string.app_name) + " Alerts"
            val descriptionText = "ConCure threshold alerts"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID_ALERTS, name, importance).apply {
                description = descriptionText
                enableLights(true)
                lightColor = Color.RED
                enableVibration(true)
            }
            val notificationManager: NotificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildContentIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, 0, intent, flags)
    }

    private fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun notifyHighTemperature(context: Context, temperatureC: Float) {
        if (!canPostNotifications(context)) return
        val color = ContextCompat.getColor(context, R.color.error)
        val title = "High temperature"
        val content = "Temperature ${"%.1f".format(temperatureC)}°C exceeds 40°C threshold"

        val builder = NotificationCompat.Builder(context, CHANNEL_ID_ALERTS)
            .setSmallIcon(R.drawable.ic_notification_small)
            .setColor(color)
            .setContentTitle(title)
            .setContentText(content)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(buildContentIntent(context))
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))

        with(NotificationManagerCompat.from(context)) {
            notify(1001, builder.build())
        }
    }

    fun notifyLowMoisture(context: Context, moisturePercent: Float) {
        if (!canPostNotifications(context)) return
        val color = ContextCompat.getColor(context, R.color.warning)
        val title = "Low moisture"
        val content = "Moisture ${"%.1f".format(moisturePercent)}% is below 50% threshold"

        val builder = NotificationCompat.Builder(context, CHANNEL_ID_ALERTS)
            .setSmallIcon(R.drawable.ic_notification_small)
            .setColor(color)
            .setContentTitle(title)
            .setContentText(content)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(buildContentIntent(context))
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))

        with(NotificationManagerCompat.from(context)) {
            notify(1002, builder.build())
        }
    }
}
