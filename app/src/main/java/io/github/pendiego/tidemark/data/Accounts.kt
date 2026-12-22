package io.github.pendiego.tidemark.data

import android.content.Context
import android.content.SharedPreferences
import io.github.pendiego.tidemark.WindowUsage
import org.json.JSONArray
import org.json.JSONObject

enum class Provider(val id: String, val title: String) {
    Claude("claude", "Claude"),
    Codex("codex", "Codex"),
    OpenCode("opencode", "OpenCode Go"),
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
internal data class AccountUsage(
    val account: Account,
    /** Feature slot for the widget and Tile. */
    val slotted: Boolean,
    /** Featured on the widget, Tile and complications for its provider. */
    val active: Boolean,
    val signedIn: Boolean,
    val hasUsage: Boolean,
    val windows: List<WindowUsage>,
    /** Codex or Copilot plan; blank for the others. */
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

    /** Makes [account] active for its provider and one of the up to two accounts on the widget and Tile. */
    fun feature(account: Account) = synchronized(LOCK) {
        val existing = readList().map { it.id }.toSet()
        val picked = slotPicks().filter { it in existing }
        val slots = ((picked - account.id) + account.id).takeLast(2)
        prefs.edit()
            .putString(activeKey(account.provider), account.id)
            .putString(KEY_SLOTS, slots.joinToString(","))
            .apply()
    }

    internal fun slotPicks(): List<String> = synchronized(LOCK) {
        prefs.getString(KEY_SLOTS, "").orEmpty().split(",").filter { it.isNotBlank() }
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
        const val KEY_SLOTS = "slots"
        const val LEGACY_CLAUDE_VAULT = "token_vault"
        const val LEGACY_CODEX_VAULT = "codex_vault"
    }
}

/** The up to two accounts on the widget and the Tile: the user's picks, then each provider's active one, then the rest. */
internal fun slotAccounts(accounts: List<Account>, picked: List<String>, active: Set<String>): List<Account> =
    accounts.sortedBy { if (it.id in picked) 0 else if (it.id in active) 1 else 2 }
        .take(2)
        .sortedBy(accounts::indexOf)

/** Every account with its stored usage; reads the keystore, so call off the main thread. */
internal fun accountUsages(context: Context): List<AccountUsage> {
    val registry = AccountRegistry(context)
    val accounts = registry.all()
    val activeIds = Provider.entries.mapNotNull { registry.active(it)?.id }.toSet()
    val slottedIds = slotAccounts(accounts, registry.slotPicks(), activeIds).map { it.id }.toSet()
    return accounts.map { account ->
        val active = account.id in activeIds
        val slotted = account.id in slottedIds
        when (account.provider) {
            Provider.Claude -> {
                val repository = UsageRepository(context, account.id)
                val snapshot = repository.currentSnapshot()
                AccountUsage(
                    account = account,
                    slotted = slotted,
                    active = active,
                    signedIn = ClaudeAccount(context, account.id).isSignedIn(),
                    hasUsage = snapshot.hasUsage,
                    windows = snapshot.windows,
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
                    slotted = slotted,
                    active = active,
                    signedIn = usage.signedIn,
                    hasUsage = usage.signedIn && usage.hasUsage,
                    windows = usage.windows,
                    planType = usage.planType,
                    error = usage.error,
                    refreshedAt = repository.lastRefreshAt(),
                )
            }
            Provider.OpenCode -> {
                val vault = providerVault(context, account)
                val repository = ProviderUsageRepository(context, account.id)
                val usage = repository.read()
                val signedIn = vault.hasReadableToken()
                AccountUsage(
                    account = account,
                    slotted = slotted,
                    active = active,
                    signedIn = signedIn,
                    hasUsage = signedIn && usage.windows.isNotEmpty(),
                    windows = usage.windows,
                    planType = usage.plan,
                    error = usage.error,
                    refreshedAt = repository.lastRefreshAt(),
                )
            }
        }
    }
}
