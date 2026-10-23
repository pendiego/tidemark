package io.github.pendiego.tidemark.data

import android.content.Context
import io.github.pendiego.tidemark.R
import io.github.pendiego.tidemark.widget.UsageWidgetProvider
import java.io.IOException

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
            UsageResetWatcher(appContext).check()
        }
    }

    private fun refreshClaude(account: Account, force: Boolean) {
        val repository = UsageRepository(appContext, account.id)
        val current = repository.currentSnapshot()
        val token = try {
            ClaudeAccount(appContext, account.id).accessToken()
        } catch (e: IOException) {
            repository.save(current.copy(error = e.userMessage(appContext, R.string.status_refresh_failed)))
            return
        }
        if (token.isBlank()) {
            if (current.hasUsage) repository.save(current.copy(hasUsage = false))
            return
        }

        val now = System.currentTimeMillis()
        if (!force && current.hasUsage && now - repository.lastRefreshAt() < CACHE_TTL_MS) return

        usageClient.fetch(token)
            .onSuccess { refreshed ->
                repository.save(refreshed)
                repository.markRefreshedAt(now)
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
    }
}
