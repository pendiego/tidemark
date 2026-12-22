package io.github.pendiego.tidemark.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import io.github.pendiego.tidemark.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Finds newer phone builds on GitHub Releases and installs them. Android itself refuses an APK not signed with this app's key. */
class AppUpdater(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("app_update", Context.MODE_PRIVATE)
    private val installer = appContext.packageManager.packageInstaller

    val currentVersion: String =
        appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName.orEmpty()

    private class Release(val version: String, val apkUrl: String)

    /** Newer version found by the last check; null when up to date. */
    fun availableVersion(): String? = prefs.getString(KEY_LATEST, null)?.takeIf { isNewerVersion(it, currentVersion) }

    fun unannouncedVersion(): String? = availableVersion()?.takeIf { it != prefs.getString(KEY_ANNOUNCED, null) }

    fun markAnnounced(version: String) = prefs.edit().putString(KEY_ANNOUNCED, version).apply()

    fun checkIfDue() {
        val age = System.currentTimeMillis() - prefs.getLong(KEY_CHECKED_AT, 0L)
        if (age !in 0L until CHECK_INTERVAL_MS) check()
    }

    fun check() {
        markChecked()
        val release = latestRelease()
        prefs.edit().putString(KEY_LATEST, release?.version).apply()
    }

    private fun markChecked() {
        prefs.edit().putLong(KEY_CHECKED_AT, System.currentTimeMillis()).apply()
    }

    /** True once, on the first run after an update installed from inside the app. */
    fun takeInstalled(): Boolean {
        if (prefs.getString(KEY_INSTALLING, null) != currentVersion) return false
        prefs.edit().remove(KEY_INSTALLING).apply()
        return true
    }

    /** Downloads and installs the latest build. A silent install stops this process; otherwise the system dialog takes over. */
    suspend fun install() = withContext(Dispatchers.IO) {
        val release = latestRelease()?.takeIf { isNewerVersion(it.version, currentVersion) }
            ?: throw UserMessageException(R.string.error_update_install)
        val sessionId = stage(release.apkUrl)
        // Synchronous: the install kills this process.
        prefs.edit().putString(KEY_INSTALLING, release.version).commit()
        commit(sessionId)
    }

    private fun latestRelease(): Release? {
        val connection = (URL(RELEASE_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "tidemark")
        }
        try {
            if (connection.responseCode == 404) return null
            if (connection.responseCode != 200) throw UserMessageException(R.string.error_update_check)
            val o = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val assets = o.optJSONArray("assets") ?: return null
            val apkUrl = (0 until assets.length())
                .map { assets.getJSONObject(it) }
                .firstOrNull { it.optString("name") == "tidemark-phone.apk" }
                ?.optString("browser_download_url")
                ?.takeIf { it.isNotBlank() }
                ?: return null
            return Release(o.optString("tag_name").removePrefix("v"), apkUrl)
        } finally {
            connection.disconnect()
        }
    }

    private fun stage(url: String): Int {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", "tidemark")
        }
        try {
            if (connection.responseCode != 200) throw UserMessageException(R.string.error_update_install)
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(appContext.packageName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }
            val sessionId = installer.createSession(params)
            try {
                installer.openSession(sessionId).use { session ->
                    session.openWrite("tidemark", 0, connection.contentLengthLong).use { out ->
                        connection.inputStream.use { it.copyTo(out) }
                        session.fsync(out)
                    }
                }
            } catch (e: Exception) {
                installer.abandonSession(sessionId)
                throw e
            }
            return sessionId
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun commit(sessionId: Int) {
        val result = CompletableDeferred<Intent>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                result.complete(intent)
            }
        }
        ContextCompat.registerReceiver(appContext, receiver, IntentFilter(ACTION_RESULT), ContextCompat.RECEIVER_NOT_EXPORTED)
        try {
            // Mutable: the system fills in the result.
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val callback = PendingIntent.getBroadcast(
                appContext,
                sessionId,
                Intent(ACTION_RESULT).setPackage(appContext.packageName),
                flags,
            )
            installer.openSession(sessionId).use { it.commit(callback.intentSender) }
            val intent = result.await()
            when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_SUCCESS -> Unit
                PackageInstaller.STATUS_PENDING_USER_ACTION ->
                    IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                        ?.let { appContext.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                else -> {
                    Log.w(TAG, "Install failed ($status): ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                    throw UserMessageException(R.string.error_update_install)
                }
            }
        } finally {
            appContext.unregisterReceiver(receiver)
        }
    }

    private companion object {
        const val KEY_LATEST = "latest"
        const val KEY_CHECKED_AT = "checked_at"
        const val KEY_ANNOUNCED = "announced"
        const val KEY_INSTALLING = "installing"
        const val CHECK_INTERVAL_MS = 12 * 3_600_000L
        const val ACTION_RESULT = "io.github.pendiego.tidemark.UPDATE_RESULT"
        const val TAG = "AppUpdater"
        const val RELEASE_URL = "https://api.github.com/repos/pendiego/tidemark/releases/latest"
    }
}

/** Compares dotted numbers ("0.1.10" > "0.1.9"); anything that is not plain numbers is never newer. */
internal fun isNewerVersion(candidate: String, current: String): Boolean {
    val a = versionParts(candidate) ?: return false
    val b = versionParts(current) ?: return false
    val n = maxOf(a.size, b.size)
    for (i in 0 until n) {
        val x = a.getOrElse(i) { 0L }
        val y = b.getOrElse(i) { 0L }
        if (x != y) return x > y
    }
    return false
}

private fun versionParts(version: String): List<Long>? {
    val parts = version.split('.')
    if (parts.any { part -> part.isEmpty() || part.any { it !in '0'..'9' } }) return null
    return parts.map { it.toLongOrNull() ?: return null }
}
