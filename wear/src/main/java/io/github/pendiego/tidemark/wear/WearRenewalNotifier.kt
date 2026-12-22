package io.github.pendiego.tidemark.wear

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import com.google.android.gms.wearable.DataMap

/** Shows the phone's "limit renewed" alert on the watch (path [PATH_USAGE_RENEWED]). */
class WearRenewalNotifier(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("wear_renewals", Context.MODE_PRIVATE)

    fun show(key: String, data: DataMap, nowSeconds: Long = System.currentTimeMillis() / 1000) {
        val renewedAt = data.getLong(KEY_RENEWED_AT, 0L)
        // Items are redelivered on reconnect or reinstall: once per event, and only while still news.
        if (renewedAt <= prefs.getLong(key, 0L) || nowSeconds - renewedAt > MAX_AGE_SECONDS) return
        prefs.edit().putLong(key, renewedAt).apply()
        if (appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return

        val provider = data.getString(KEY_PROVIDER) ?: return
        val label = data.getString(KEY_LABEL) ?: provider
        val manager = appContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                appContext.getString(R.string.notification_channel_renewal),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val open = PendingIntent.getActivity(
            appContext,
            0,
            Intent(appContext, WearMainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val body = appContext.getString(
            when {
                key.endsWith("_5h") -> R.string.notification_renewed_5h
                key.endsWith("_7d") -> R.string.notification_renewed_7d
                else -> R.string.notification_renewed_month
            },
            data.getInt(KEY_PERCENT),
        )
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(brandRes(provider.lowercase().substringBefore(' ')))
            // The round screen fits ~18 title characters: the account label goes in the title, the rest below.
            .setContentTitle(label)
            .setContentText(body)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(key, NOTIFICATION_ID, notification)
    }

    companion object {
        const val PATH_USAGE_RENEWED = "/usage_renewed"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_LABEL = "label"
        private const val KEY_PERCENT = "percent"
        private const val KEY_RENEWED_AT = "renewed_at"
        private const val CHANNEL_ID = "usage_renewals"
        private const val NOTIFICATION_ID = 9100
        private const val MAX_AGE_SECONDS = 6 * 3600L
    }
}
