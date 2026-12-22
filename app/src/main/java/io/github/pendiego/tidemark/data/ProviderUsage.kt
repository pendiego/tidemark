package io.github.pendiego.tidemark.data

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import io.github.pendiego.tidemark.R
import io.github.pendiego.tidemark.WindowKind
import io.github.pendiego.tidemark.WindowUsage

internal data class ProviderUsage(
    val windows: List<WindowUsage> = emptyList(),
    val plan: String = "",
    val error: String = "",
)

internal class ProviderUsageRepository(context: Context, accountId: String) {
    private val prefs = context.applicationContext.getSharedPreferences("provider_usage_$accountId", Context.MODE_PRIVATE)

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    fun read(): ProviderUsage {
        val windows = WindowKind.entries.mapNotNull { kind ->
            val percentKey = "${kind.key}_percent"
            if (!prefs.contains(percentKey)) return@mapNotNull null
            WindowUsage(
                kind = kind,
                percent = prefs.getInt(percentKey, 0),
                resetAt = prefs.getLong("${kind.key}_reset_at", 0L),
            )
        }
        return ProviderUsage(
            windows = windows,
            plan = prefs.getString(KEY_PLAN, null).orEmpty(),
            error = prefs.getString(KEY_ERROR, null).orEmpty(),
        )
    }

    fun save(usage: ProviderUsage) {
        val editor = prefs.edit()
        WindowKind.entries.forEach { kind ->
            val window = usage.windows.firstOrNull { it.kind == kind }
            if (window != null) {
                editor.putInt("${kind.key}_percent", window.percent)
                editor.putLong("${kind.key}_reset_at", window.resetAt)
            } else {
                editor.remove("${kind.key}_percent")
                editor.remove("${kind.key}_reset_at")
            }
        }
        editor
            .putString(KEY_PLAN, usage.plan)
            .putString(KEY_ERROR, usage.error)
            .apply()
    }

    fun lastRefreshAt(): Long = prefs.getLong(KEY_LAST_REFRESH_AT, 0L)

    fun markRefreshedAt(timestamp: Long) {
        prefs.edit().putLong(KEY_LAST_REFRESH_AT, timestamp).apply()
    }

    fun clear() = prefs.edit().clear().apply()

    private companion object {
        const val KEY_PLAN = "plan"
        const val KEY_ERROR = "error"
        const val KEY_LAST_REFRESH_AT = "last_refresh_at"
    }
}

internal fun providerVault(context: Context, account: Account) =
    TokenVault(context, "${account.provider.id}_vault_${account.id}")

internal class SignInRejectedException(@StringRes messageRes: Int) : UserMessageException(messageRes)

internal class ProviderRefresher(
    context: Context,
    private val account: Account,
    private val repository: ProviderUsageRepository = ProviderUsageRepository(context, account.id),
) {
    private val appContext = context.applicationContext
    private val vault = providerVault(appContext, account)

    fun refreshIfStale(force: Boolean = false): ProviderUsage {
        if (!vault.hasReadableToken()) return repository.read()
        val current = repository.read()
        val now = System.currentTimeMillis()
        if (!force && current.windows.isNotEmpty() && now - repository.lastRefreshAt() < UsageRefreshManager.CACHE_TTL_MS) {
            return current
        }

        val fetched = try {
            when (account.provider) {
                Provider.OpenCode -> OpenCodeApi.fetchUsage(vault.readToken().orEmpty())
                Provider.Copilot -> CopilotApi.fetchUsage(CopilotAccount(appContext, account).accessToken())
                else -> error("Unsupported provider ${account.provider.id}")
            }
        } catch (e: SignInRejectedException) {
            signOut()
            return ProviderUsage()
        } catch (e: Exception) {
            return synchronized(LOCK) {
                if (!vault.hasReadableToken()) return@synchronized repository.read()
                val failed = current.copy(error = e.userMessage(appContext, R.string.status_refresh_failed))
                repository.save(failed)
                failed
            }
        }

        return synchronized(LOCK) {
            // A sign-out may have landed while the usage request was in flight; do not resurrect it.
            if (!vault.hasReadableToken()) return@synchronized repository.read()
            if (fetched.windows.isNotEmpty() && fetched.error.isBlank()) {
                UsageHistory(appContext, account.id).record(usageSample(now / 1000, fetched.windows))
            }
            repository.save(fetched)
            repository.markRefreshedAt(now)
            if (!isHighUsage(current.windows) && fetched.windows.isNotEmpty() && isHighUsage(fetched.windows)) {
                UsageAlertNotifier(appContext).notifyHighUsage(account, fetched.windows)
            }
            fetched
        }
    }

    fun signOut() = synchronized(LOCK) {
        if (account.provider == Provider.Copilot) {
            CopilotAccount(appContext, account).signOut()
        } else {
            vault.saveToken("")
        }
        repository.clear()
    }
}

private val LOCK = Any()
