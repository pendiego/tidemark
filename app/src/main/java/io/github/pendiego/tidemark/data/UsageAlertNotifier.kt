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
import io.github.pendiego.tidemark.WindowKind
import io.github.pendiego.tidemark.WindowUsage
import io.github.pendiego.tidemark.atLabel
import io.github.pendiego.tidemark.shortLabel

class UsageAlertNotifier(context: Context) {
    private val appContext = context.applicationContext
    private val notificationManager = NotificationManagerCompat.from(appContext)

    internal fun notifyHighUsage(account: Account, windows: List<WindowUsage>) {
        if (!UsageSettings(appContext).highUsageAlertsEnabled) return
        if (!canPostNotifications()) return

        createChannel(CHANNEL_ID, appContext.getString(R.string.notification_high_usage_channel))
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mark)
            .setContentTitle(appContext.getString(R.string.notification_high_usage_title))
            .setContentText(
                "${account.label} · " + windows.joinToString(" · ") {
                    "${it.kind.shortLabel(appContext)} ${it.percent}%"
                },
            )
            .setContentIntent(openApp())
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        // Tagged per account so two accounts near their limit both stay visible.
        notificationManager.notify(account.id, NOTIFICATION_ID, notification)
    }

    internal fun notifyPace(account: Account, window: WindowUsage, runsOutAt: Long): Boolean {
        if (!canPostNotifications()) return false

        createChannel(PACE_CHANNEL_ID, appContext.getString(R.string.notification_pace_channel))
        val notification = NotificationCompat.Builder(appContext, PACE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mark)
            .setContentTitle(appContext.getString(R.string.overview_runs_out, account.label))
            .setContentText(
                appContext.getString(
                    R.string.pace_runs_out_window,
                    appContext.getString(window.kind.label),
                    atLabel(appContext, runsOutAt, System.currentTimeMillis() / 1000),
                ),
            )
            .setContentIntent(openApp())
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(paceTag(account, window.kind), PACE_NOTIFICATION_ID, notification)
        return true
    }

    internal fun notifyRenewed(window: UsageWindow) {
        if (!canPostNotifications()) return

        createChannel(RENEWAL_CHANNEL_ID, appContext.getString(R.string.notification_renewal_channel))
        val notification = NotificationCompat.Builder(appContext, RENEWAL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mark)
            .setContentTitle(
                appContext.getString(
                    when {
                        window.key.endsWith("_5h") -> R.string.notification_renewed_title_5h
                        window.key.endsWith("_7d") -> R.string.notification_renewed_title_7d
                        else -> R.string.notification_renewed_title_month
                    },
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

    fun notifyUpdate(version: String): Boolean {
        if (!canPostNotifications()) return false

        createChannel(UPDATE_CHANNEL_ID, appContext.getString(R.string.notification_update_channel))
        val notification = NotificationCompat.Builder(appContext, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mark)
            .setContentTitle(appContext.getString(R.string.update_available, version))
            .setContentText(appContext.getString(R.string.notification_update_text))
            .setContentIntent(openApp(openSettings = true))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(UPDATE_NOTIFICATION_ID, notification)
        return true
    }

    fun notifyUpdated(version: String) {
        if (!canPostNotifications()) return

        createChannel(UPDATE_CHANNEL_ID, appContext.getString(R.string.notification_update_channel))
        val notification = NotificationCompat.Builder(appContext, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mark)
            .setContentTitle(appContext.getString(R.string.notification_updated_title, version))
            .setContentText(appContext.getString(R.string.notification_updated_text))
            .setContentIntent(openApp())
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(UPDATE_NOTIFICATION_ID, notification)
    }

    private fun openApp(openSettings: Boolean = false): PendingIntent = PendingIntent.getActivity(
        appContext,
        if (openSettings) 1 else 0,
        Intent(appContext, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_SETTINGS, openSettings),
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
        private const val PACE_CHANNEL_ID = "usage_pace"
        private const val PACE_NOTIFICATION_ID = 9200
        private const val UPDATE_CHANNEL_ID = "app_updates"
        private const val UPDATE_NOTIFICATION_ID = 9300
    }
}

internal fun paceTag(account: Account, kind: WindowKind): String =
    "${account.id}_${kind.key}"

internal const val HIGH_USAGE_PERCENT = 90

internal fun crossedHighUsage(before: List<WindowUsage>, after: List<WindowUsage>): Boolean = after.any { w ->
    w.percent >= HIGH_USAGE_PERCENT && (before.firstOrNull { it.kind == w.kind }?.percent ?: 0) < HIGH_USAGE_PERCENT
}
