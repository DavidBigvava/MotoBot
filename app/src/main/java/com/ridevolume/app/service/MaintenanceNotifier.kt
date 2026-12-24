package com.ridevolume.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.ridevolume.app.R
import com.ridevolume.app.data.maintenance.BikeMaintenanceState
import com.ridevolume.app.data.maintenance.MaintenanceBikeId
import com.ridevolume.app.data.maintenance.dueAttentionCount
import com.ridevolume.app.data.maintenance.overdueCount
import com.ridevolume.app.ui.MainActivity

object MaintenanceNotifier {
    private const val CHANNEL_ID = "ride_volume_care"
    private const val NOTIFICATION_ID = 43

    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.care_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.care_channel_desc)
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }

    fun notifyIfParkedDue(
        context: Context,
        bikes: Map<String, BikeMaintenanceState>,
        rideRunning: Boolean,
    ) {
        if (rideRunning) return
        ensureChannel(context)
        var overdue = 0
        var dueSoon = 0
        MaintenanceBikeId.entries.forEach { bike ->
            val state = bikes[bike.name] ?: return@forEach
            overdue += overdueCount(bike, state)
            dueSoon += dueAttentionCount(bike, state) - overdueCount(bike, state)
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (overdue <= 0 && dueSoon <= 0) {
            nm.cancel(NOTIFICATION_ID)
            return
        }
        val openIntent = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = when {
            overdue > 0 -> "$overdue part${if (overdue == 1) "" else "s"} overdue"
            else -> "$dueSoon part${if (dueSoon == 1) "" else "s"} due soon"
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(context.getString(R.string.care_due_title))
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        nm.notify(NOTIFICATION_ID, notification)
    }
}
