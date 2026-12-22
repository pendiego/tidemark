package io.github.pendiego.tidemark.data

import android.Manifest
import android.app.NotificationChannel
import android.app.PendingIntent
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.pendiego.tidemark.MainActivity
import io.github.pendiego.tidemark.R

class UsageAlertNotifier(context: Context) {
    private val appContext = context.applicationContext
    private val notificationManager = NotificationManagerCompat.from(appContext)

    fun notifyHighUsage(account: Account, fiveHourPercent: Int, sevenDayPercent: Int) {
        if (!UsageSettings(appContext).highUsageAlertsEnabled || !isHighUsage(fiveHourPercent, sevenDayPercent)) return
        if (!canPostNotifications()) return

        createChannel(CHANNEL_ID, appContext.getString(R.string.notification_high_usage_channel))
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(appContext.getString(R.string.notification_high_usage_title))
            .setContentText("${account.label} · 5h $fiveHourPercent% · 7d $sevenDayPercent%")
            .setContentIntent(openApp())
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        // Tagged per account so two accounts near their limit both stay visible.
        notificationManager.notify(account.id, NOTIFICATION_ID, notification)
    }

    internal fun notifyRenewed(window: UsageWindow) {
        if (!canPostNotifications()) return

        createChannel(RENEWAL_CHANNEL_ID, appContext.getString(R.string.notification_renewal_channel))
        val notification = NotificationCompat.Builder(appContext, RENEWAL_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(
                appContext.getString(
                    if (window.key.endsWith("_5h")) R.string.notification_renewed_title_5h else R.string.notification_renewed_title_7d,
                    window.label,
                ),
            )
            .setContentText(appContext.getString(R.string.notification_renewed_text, window.percent))
            .setContentIntent(openApp())
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            // The watch app posts its own copy; keep a mirrored one (if the user enables it) off the watch.
            .setLocalOnly(true)
            .build()

        // Tagged per window: a 5h and a 7d renewal at the same time both stay visible.
        notificationManager.notify(window.key, RENEWAL_NOTIFICATION_ID, notification)
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        appContext,
        0,
        Intent(appContext, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun canPostNotifications(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    private fun createChannel(id: String, name: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(id, name, NotificationManager.IMPORTANCE_DEFAULT)
        appContext.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "usage_alerts"
        private const val NOTIFICATION_ID = 9001
        private const val RENEWAL_CHANNEL_ID = "usage_renewals"
        private const val RENEWAL_NOTIFICATION_ID = 9100
    }
}

internal const val HIGH_USAGE_PERCENT = 90

internal fun isHighUsage(fiveHourPercent: Int, sevenDayPercent: Int): Boolean =
    fiveHourPercent >= HIGH_USAGE_PERCENT || sevenDayPercent >= HIGH_USAGE_PERCENT
