package io.github.pendiego.tidemark.data

import android.content.Context
import io.github.pendiego.tidemark.Pace
import io.github.pendiego.tidemark.R
import io.github.pendiego.tidemark.pace
import io.github.pendiego.tidemark.widget.UsageWidgetProvider
import io.github.pendiego.tidemark.windows

class UsageRefreshManager(
    context: Context,
    private val registry: AccountRegistry = AccountRegistry(context),
    private val usageClient: ClaudeUsageClient = ClaudeUsageClient(),
    private val wearSyncRepository: WearSyncRepository = WearSyncRepository(context),
    private val usageAlertNotifier: UsageAlertNotifier = UsageAlertNotifier(context),
) {
    private val appContext = context.applicationContext
    private val settings = UsageSettings(appContext)

    fun updateTileShowsSevenDay(enabled: Boolean) {
        settings.setTileShowsSevenDay(enabled)
        wearSyncRepository.publishAccounts()
    }

    fun updateHighUsageAlerts(enabled: Boolean) {
        settings.setHighUsageAlerts(enabled)
        wearSyncRepository.publishAccounts()
    }

    fun updatePaceAlerts(enabled: Boolean) {
        settings.setPaceAlerts(enabled)
    }

    /** Whether background refresh has anything to do. */
    fun hasAnyAccount(): Boolean = registry.all().isNotEmpty()

    /** Makes [account] the one the widget, Tile and complications show for its provider. */
    fun setActive(account: Account) {
        registry.setActive(account)
        publish()
    }

    fun rename(account: Account, name: String) {
        registry.rename(account.id, name)
        publish()
    }

    /** Signs the account out, deletes its stored usage and forgets it. */
    fun remove(account: Account) {
        when (account.provider) {
            Provider.Claude -> {
                ClaudeAccount(appContext, account.id).signOut()
                UsageRepository(appContext, account.id).clear()
            }
            Provider.Codex -> {
                CodexAccount(appContext, account.id).signOut()
                CodexRepository(appContext, account.id).clear()
            }
        }
        UsageHistory(appContext, account.id).clear()
        registry.remove(account.id)
        publish()
        UsageResetWatcher(appContext).check()
    }

    fun refreshIfStale(force: Boolean = false) = refresh(registry.all(), force)

    fun refreshAccount(account: Account) = refresh(listOf(account), force = true)

    /** Failures are stored per account; the widget is redrawn and renewals checked once at the end, whatever path was taken. */
    private fun refresh(accounts: List<Account>, force: Boolean) {
        try {
            accounts.forEach { account ->
                runCatching {
                    when (account.provider) {
                        Provider.Claude -> refreshClaude(account, force)
                        Provider.Codex -> CodexRefresher(appContext, account).refreshIfStale(force)
                    }
                }
            }
        } finally {
            publish()
            runCatching { alertPace(accounts) }
            UsageResetWatcher(appContext).check()
        }
    }

    /** Warns once per window that the current pace will not last until it resets. */
    private fun alertPace(accounts: List<Account>) {
        if (!settings.paceAlertsEnabled) return
        val usages = accountUsages(appContext).filter { it.hasUsage && it.account in accounts }
        val alerted = appContext.getSharedPreferences("usage_pace", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis() / 1000
        synchronized(PACE_LOCK) {
            usages.forEach { usage ->
                usage.windows.forEach windows@{ window ->
                    val pace = window.pace(now) as? Pace.RunsOut ?: return@windows
                    val tag = paceTag(usage.account, window.kind)
                    if (sameWindow(alerted.getLong(tag, 0L), window.resetAt, window.kind)) return@windows
                    if (usageAlertNotifier.notifyPace(usage.account, window, pace.at)) {
                        alerted.edit().putLong(tag, window.resetAt).apply()
                    }
                }
            }
        }
    }

    private fun refreshClaude(account: Account, force: Boolean) {
        val repository = UsageRepository(appContext, account.id)
        val current = repository.currentSnapshot()
        val token = ClaudeAccount(appContext, account.id).accessToken()
        if (token.isNullOrBlank()) {
            if (current.hasUsage) repository.save(current.copy(hasUsage = false))
            return
        }

        val now = System.currentTimeMillis()
        if (!force && current.hasUsage && now - repository.lastRefreshAt() < CACHE_TTL_MS) return

        usageClient.fetch(token)
            .onSuccess { refreshed ->
                repository.save(refreshed)
                repository.markRefreshedAt(now)
                UsageHistory(appContext, account.id).record(
                    UsageSample(
                        now / 1000,
                        refreshed.fiveHourPercent,
                        refreshed.sevenDayPercent,
                        refreshed.fiveHourResetAt,
                        refreshed.sevenDayResetAt,
                    ),
                )
                if (!isHighUsage(current.fiveHourPercent, current.sevenDayPercent) &&
                    isHighUsage(refreshed.fiveHourPercent, refreshed.sevenDayPercent)
                ) {
                    usageAlertNotifier.notifyHighUsage(account, refreshed.fiveHourPercent, refreshed.sevenDayPercent)
                }
            }
            .onFailure { error ->
                repository.save(current.copy(error = error.userMessage(appContext, R.string.status_refresh_failed)))
            }
    }

    private fun publish() {
        UsageWidgetProvider.updateAll(appContext)
        wearSyncRepository.publishAccounts()
    }

    companion object {
        const val CACHE_TTL_MS = 60_000L

        // Two refreshes finishing together must not both alert.
        private val PACE_LOCK = Any()
    }
}
