package io.github.pendiego.tidemark.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

enum class Provider(val id: String, val title: String) {
    Claude("claude", "Claude"),
    Codex("codex", "Codex"),
}

data class Account(val id: String, val provider: Provider, val name: String) {
    /** Name used outside the app's own provider context: notifications, widget, watch. */
    val label: String
        get() = if (name.contains(provider.title, ignoreCase = true)) name else "${provider.title} ($name)"
}

const val MAX_ACCOUNT_NAME = 24

internal fun defaultAccountName(provider: Provider, taken: Collection<String>): String =
    generateSequence(1) { it + 1 }.map { "${provider.title} $it" }.first { it !in taken }

/** One account with the last usage the phone saw for it, whichever provider it belongs to. */
data class AccountUsage(
    val account: Account,
    /** Featured on the widget, Tile and complications for its provider. */
    val active: Boolean,
    val signedIn: Boolean,
    val hasUsage: Boolean,
    val fiveHourPercent: Int,
    val sevenDayPercent: Int,
    /** Epoch seconds; 0 = unknown. */
    val fiveHourResetAt: Long,
    val sevenDayResetAt: Long,
    /** Codex plan; blank for Claude. */
    val planType: String,
    /** Last refresh failure; blank when fine. */
    val error: String,
    /** Epoch ms of the last successful fetch; 0 = never. */
    val refreshedAt: Long,
)

/** The accounts the user connected, the active one per provider, and the pre-multi-account migration. */
class AccountRegistry(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("accounts", Context.MODE_PRIVATE)

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    /** Claude accounts first, then Codex; creation order within a provider. */
    fun all(): List<Account> = synchronized(LOCK) {
        migrateLegacy()
        readList()
    }

    fun active(provider: Provider): Account? = synchronized(LOCK) {
        val accounts = readList().filter { it.provider == provider }
        accounts.firstOrNull { it.id == prefs.getString(activeKey(provider), null) } ?: accounts.firstOrNull()
    }

    fun add(provider: Provider): Account = synchronized(LOCK) { addLocked(provider) }

    fun setActive(account: Account) = synchronized(LOCK) {
        prefs.edit().putString(activeKey(account.provider), account.id).apply()
    }

    fun rename(id: String, name: String) = synchronized(LOCK) {
        val trimmed = name.trim().take(MAX_ACCOUNT_NAME)
        if (trimmed.isBlank()) return@synchronized
        writeList(readList().map { if (it.id == id) it.copy(name = trimmed) else it })
    }

    fun remove(id: String) = synchronized(LOCK) {
        val accounts = readList()
        val removed = accounts.firstOrNull { it.id == id } ?: return@synchronized
        writeList(accounts.filter { it.id != id })
        if (prefs.getString(activeKey(removed.provider), null) == id) {
            prefs.edit().remove(activeKey(removed.provider)).apply()
        }
    }

    private fun addLocked(provider: Provider): Account {
        val accounts = readList()
        val nextId = prefs.getInt(KEY_NEXT_ID, 1)
        // Ids are never reused: a late write from an in-flight refresh of a removed account lands in an orphan file.
        val account = Account(
            id = "${provider.id}_$nextId",
            provider = provider,
            name = defaultAccountName(provider, accounts.filter { it.provider == provider }.map { it.name }),
        )
        prefs.edit().putInt(KEY_NEXT_ID, nextId + 1).apply()
        writeList(accounts + account)
        return account
    }

    private fun readList(): List<Account> {
        val json = prefs.getString(KEY_LIST, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(json)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                Account(o.getString("id"), Provider.entries.first { it.id == o.getString("provider") }, o.getString("name"))
            }
        }.getOrDefault(emptyList()).sortedBy { it.provider.ordinal }
    }

    private fun writeList(accounts: List<Account>) {
        val array = JSONArray(
            accounts.map { JSONObject().put("id", it.id).put("provider", it.provider.id).put("name", it.name) },
        )
        prefs.edit().putString(KEY_LIST, array.toString()).apply()
    }

    /** Moves the single pre-multi-account Claude and Codex sign-ins into the first account of each provider. */
    private fun migrateLegacy() {
        if (prefs.getBoolean(KEY_MIGRATED, false)) return
        val legacyClaude = TokenVault(appContext, LEGACY_CLAUDE_VAULT)
        legacyClaude.readToken()?.takeIf { it.isNotBlank() }?.let { token ->
            claudeVault(appContext, addLocked(Provider.Claude).id).saveToken(token)
            legacyClaude.saveToken("")
        }
        val legacyCodex = TokenVault(appContext, LEGACY_CODEX_VAULT)
        legacyCodex.readToken()?.takeIf { it.isNotBlank() }?.let { token ->
            val account = addLocked(Provider.Codex)
            codexVault(appContext, account.id).saveToken(token)
            // Shows the account as connected before its first refresh.
            CodexRepository(appContext, account.id).save(CodexUsage.SignedOut.copy(signedIn = true))
            legacyCodex.saveToken("")
        }
        prefs.edit().putBoolean(KEY_MIGRATED, true).apply()
    }

    private fun activeKey(provider: Provider) = "active_${provider.id}"

    private companion object {
        // Process-wide: the UI, the alarm receiver and the Wear listener all touch the registry.
        val LOCK = Any()
        const val KEY_LIST = "list"
        const val KEY_NEXT_ID = "next_id"
        const val KEY_MIGRATED = "migrated"
        const val LEGACY_CLAUDE_VAULT = "token_vault"
        const val LEGACY_CODEX_VAULT = "codex_vault"
    }
}

/** Every account with its stored usage; reads the keystore, so call off the main thread. */
fun accountUsages(context: Context): List<AccountUsage> {
    val registry = AccountRegistry(context)
    val accounts = registry.all()
    val activeIds = Provider.entries.mapNotNull { registry.active(it)?.id }.toSet()
    return accounts.map { account ->
        val active = account.id in activeIds
        when (account.provider) {
            Provider.Claude -> {
                val repository = UsageRepository(context, account.id)
                val snapshot = repository.currentSnapshot()
                AccountUsage(
                    account = account,
                    active = active,
                    signedIn = ClaudeAccount(context, account.id).isSignedIn(),
                    hasUsage = snapshot.hasUsage,
                    fiveHourPercent = snapshot.fiveHourPercent,
                    sevenDayPercent = snapshot.sevenDayPercent,
                    fiveHourResetAt = snapshot.fiveHourResetAt,
                    sevenDayResetAt = snapshot.sevenDayResetAt,
                    planType = "",
                    error = snapshot.error,
                    refreshedAt = repository.lastRefreshAt(),
                )
            }
            Provider.Codex -> {
                val repository = CodexRepository(context, account.id)
                val usage = repository.read()
                AccountUsage(
                    account = account,
                    active = active,
                    signedIn = usage.signedIn,
                    hasUsage = usage.signedIn && usage.hasUsage,
                    fiveHourPercent = usage.fiveHourPercent,
                    sevenDayPercent = usage.sevenDayPercent,
                    fiveHourResetAt = usage.fiveHourResetAt,
                    sevenDayResetAt = usage.sevenDayResetAt,
                    planType = usage.planType,
                    error = usage.error,
                    refreshedAt = repository.lastRefreshAt(),
                )
            }
        }
    }
}
