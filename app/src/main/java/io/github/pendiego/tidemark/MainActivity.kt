package io.github.pendiego.tidemark

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.pendiego.tidemark.data.Account
import io.github.pendiego.tidemark.data.AccountRegistry
import io.github.pendiego.tidemark.data.AccountUsage
import io.github.pendiego.tidemark.data.AppLanguage
import io.github.pendiego.tidemark.data.ClaudeAccount
import io.github.pendiego.tidemark.data.ClaudeOAuth
import io.github.pendiego.tidemark.data.CodexAccount
import io.github.pendiego.tidemark.data.CodexApi
import io.github.pendiego.tidemark.data.CodexRepository
import io.github.pendiego.tidemark.data.MAX_ACCOUNT_NAME
import io.github.pendiego.tidemark.data.Provider
import io.github.pendiego.tidemark.data.UsageRefreshManager
import io.github.pendiego.tidemark.data.UsageRefreshScheduler
import io.github.pendiego.tidemark.data.UsageRepository
import io.github.pendiego.tidemark.data.UsageResetWatcher
import io.github.pendiego.tidemark.data.UsageSettings
import io.github.pendiego.tidemark.data.UserMessageException
import io.github.pendiego.tidemark.data.WearSyncRepository
import io.github.pendiego.tidemark.data.accountUsages
import io.github.pendiego.tidemark.data.userMessage
import io.github.pendiego.tidemark.widget.UsageWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.Instant

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WearSyncRepository(this).publishLanguage(AppLanguage.current(this))
        UsageWidgetProvider.updateAll(this)

        val refreshManager = UsageRefreshManager(this)
        val refreshScheduler = UsageRefreshScheduler(this)
        if (!refreshManager.hasAnyAccount()) {
            refreshScheduler.cancel()
        } else {
            refreshScheduler.scheduleNext()
        }

        setContent {
            TidemarkApp(
                refreshManager = refreshManager,
                refreshScheduler = refreshScheduler,
                onRequestNotificationPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 90)
                    }
                },
            )
        }
    }
}

private enum class PhoneTab(@StringRes val labelRes: Int, val icon: ImageVector) {
    Usage(R.string.nav_usage, AppIcons.Usage),
    Accounts(R.string.nav_accounts, AppIcons.Accounts),
    Settings(R.string.nav_settings, AppIcons.Settings),
}

private val Provider.icon: Int
    get() = when (this) {
        Provider.Claude -> R.drawable.ic_brand_claude
        Provider.Codex -> R.drawable.ic_brand_codex
    }

private data class UsageWindow(
    val label: String,
    val caption: String,
    val percent: Int,
    val resetAt: Long,
    val accent: Boolean,
)

@Composable
private fun TidemarkApp(
    refreshManager: UsageRefreshManager,
    refreshScheduler: UsageRefreshScheduler,
    onRequestNotificationPermission: () -> Unit,
) {
    var token by remember { mutableStateOf("") }
    var saveState by remember { mutableStateOf("") }
    var isRefreshing by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(PhoneTab.Usage) }
    var provider by rememberSaveable { mutableStateOf(Provider.Claude) }
    var showClaudeSheet by remember { mutableStateOf(false) }
    var showCodexSheet by remember { mutableStateOf(false) }
    var claudeTarget by remember { mutableStateOf<Account?>(null) }
    var codexTarget by remember { mutableStateOf<Account?>(null) }
    var renaming by remember { mutableStateOf<Account?>(null) }
    var renameText by remember { mutableStateOf("") }
    var confirmRemove by remember { mutableStateOf<Account?>(null) }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val language = remember { AppLanguage.current(context) }
    val clipboard = LocalClipboardManager.current
    val registry = remember { AccountRegistry(context) }
    val settings = remember { UsageSettings(context) }
    var accounts by remember { mutableStateOf(accountUsages(context)) }
    var tileShowsSevenDay by remember { mutableStateOf(settings.tileShowsSevenDay) }
    var highUsageAlertsEnabled by remember { mutableStateOf(settings.highUsageAlertsEnabled) }
    var codexLogin by remember { mutableStateOf<CodexApi.DeviceCode?>(null) }
    var codexStatus by remember { mutableStateOf("") }
    var codexJob by remember { mutableStateOf<Job?>(null) }
    var claudeLogin by remember { mutableStateOf<ClaudeOAuth.Login?>(null) }
    var claudeCode by remember { mutableStateOf("") }
    var claudeStatus by remember { mutableStateOf("") }
    var claudeBusy by remember { mutableStateOf(false) }
    var claudeManual by remember { mutableStateOf(false) }
    val resetWatcher = remember { UsageResetWatcher(context) }
    var renewalAlertsEnabled by remember { mutableStateOf(resetWatcher.isEnabled()) }
    var renewalOnTime by remember { mutableStateOf(resetWatcher.canAlertOnTime()) }
    // The user grants "Alarmes e lembretes" in system settings; re-arm the renewal alarm as exact on return.
    LifecycleResumeEffect(Unit) {
        val onTime = resetWatcher.canAlertOnTime()
        if (onTime && !renewalOnTime) scope.launch(Dispatchers.IO) { resetWatcher.check() }
        renewalOnTime = onTime
        onPauseOrDispose { }
    }

    // Keystore and prefs reads stay off the main thread.
    suspend fun reloadAccounts() {
        accounts = withContext(Dispatchers.IO) { accountUsages(context) }
    }

    suspend fun refreshUsage(force: Boolean) {
        if (accounts.isEmpty()) return
        isRefreshing = true
        saveState = context.getString(R.string.status_updating_usage)
        try {
            withContext(Dispatchers.IO) { refreshManager.refreshIfStale(force) }
            reloadAccounts()
            saveState = context.getString(R.string.status_usage_refreshed)
        } catch (e: CancellationException) {
            // Lifecycle stop cancels the periodic loop mid-request; drop the stale status, keep cancelling.
            saveState = ""
            throw e
        } finally {
            isRefreshing = false
        }
    }

    suspend fun afterConnect(account: Account) {
        withContext(Dispatchers.IO) { refreshManager.setActive(account) }
        provider = account.provider
        refreshScheduler.scheduleNext()
        reloadAccounts()
        isRefreshing = true
        try {
            withContext(Dispatchers.IO) { refreshManager.refreshAccount(account) }
            reloadAccounts()
        } finally {
            isRefreshing = false
        }
    }

    // A new account is created only when reconnecting nothing; a failure rolls that half-made account back.
    suspend fun connectClaude(store: (ClaudeAccount) -> Unit) {
        val target = claudeTarget
        val account = withContext(Dispatchers.IO) {
            val created = target ?: registry.add(Provider.Claude)
            try {
                store(ClaudeAccount(context, created.id))
            } catch (e: Exception) {
                if (target == null) refreshManager.remove(created)
                throw e
            }
            created
        }
        afterConnect(account)
    }

    fun openClaudeLogin() {
        claudeLogin = ClaudeOAuth.startLogin()
        claudeCode = ""
        claudeStatus = ""
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(claudeLogin?.url))) }
    }

    fun submitClaudeCode() {
        val login = claudeLogin ?: return
        val pasted = claudeCode
        claudeBusy = true
        claudeStatus = context.getString(R.string.status_connecting)
        scope.launch {
            try {
                connectClaude { it.completeLogin(ClaudeOAuth.exchange(login, pasted)) }
                token = ""
                claudeStatus = ""
                showClaudeSheet = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                claudeStatus = e.userMessage(context, R.string.claude_login_failed)
            } finally {
                claudeBusy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (accounts.isNotEmpty()) {
            refreshScheduler.scheduleNext()
            refreshUsage(force = false)
        }
    }

    // repeatOnLifecycle: composition outlives onStop, so unbounded loops would keep polling from the background.
    LaunchedEffect(accounts.isNotEmpty(), lifecycleOwner) {
        if (accounts.isEmpty()) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(UsageRefreshManager.CACHE_TTL_MS)
                refreshUsage(force = false)
            }
        }
    }

    // The alarm receiver and the Wear listener write these prefs in the background; redraw on change
    // instead of polling. The effect holds the listener strongly (prefs keep listeners weakly).
    DisposableEffect(accounts.map { it.account.id }) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            scope.launch { reloadAccounts() }
            tileShowsSevenDay = settings.tileShowsSevenDay
            highUsageAlertsEnabled = settings.highUsageAlertsEnabled
        }
        val usageRepositories = accounts
            .filter { it.account.provider == Provider.Claude }
            .map { UsageRepository(context, it.account.id) }
        val codexRepositories = accounts
            .filter { it.account.provider == Provider.Codex }
            .map { CodexRepository(context, it.account.id) }
        registry.registerListener(listener)
        settings.registerListener(listener)
        usageRepositories.forEach { it.registerListener(listener) }
        codexRepositories.forEach { it.registerListener(listener) }
        onDispose {
            registry.unregisterListener(listener)
            settings.unregisterListener(listener)
            usageRepositories.forEach { it.unregisterListener(listener) }
            codexRepositories.forEach { it.unregisterListener(listener) }
        }
    }

    fun startCodexLogin() {
        codexJob?.cancel()
        codexJob = scope.launch {
            try {
                codexStatus = context.getString(R.string.codex_login_requesting)
                val code = withContext(Dispatchers.IO) { CodexApi.requestDeviceCode() }
                codexLogin = code
                clipboard.setText(AnnotatedString(code.userCode))
                codexStatus = context.getString(R.string.codex_login_code_copied)
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(CodexApi.VERIFICATION_URL)))
                }
                // Codes expire after 15 minutes on the OpenAI side.
                val deadline = System.currentTimeMillis() + 15 * 60_000L
                var approved: CodexApi.DeviceAuthorization? = null
                while (approved == null) {
                    if (System.currentTimeMillis() > deadline) throw UserMessageException(R.string.codex_login_code_expired)
                    delay(code.intervalSeconds * 1000)
                    approved = try {
                        withContext(Dispatchers.IO) { CodexApi.pollDeviceCode(code) }
                    } catch (e: IOException) {
                        // Android blocks network for backgrounded apps (the user is in the browser),
                        // which surfaces as DNS/connect failures; keep polling until they return.
                        if (e !is UnknownHostException && e !is SocketException && e !is SocketTimeoutException) throw e
                        null
                    }
                }
                val authorization = checkNotNull(approved)
                codexStatus = context.getString(R.string.status_connecting)
                val target = codexTarget
                val account = withContext(Dispatchers.IO) {
                    val created = target ?: registry.add(Provider.Codex)
                    try {
                        CodexAccount(context, created.id).completeLogin(authorization)
                    } catch (e: Exception) {
                        if (target == null) refreshManager.remove(created)
                        throw e
                    }
                    created
                }
                afterConnect(account)
                codexStatus = ""
                showCodexSheet = false
            } catch (e: CancellationException) {
                codexStatus = ""
                throw e
            } catch (e: Exception) {
                codexStatus = e.userMessage(context, R.string.codex_login_failed)
            } finally {
                codexLogin = null
            }
        }
    }

    fun selectAccount(account: Account) {
        scope.launch {
            withContext(Dispatchers.IO) { refreshManager.setActive(account) }
            reloadAccounts()
        }
        provider = account.provider
    }

    MaterialTheme(colorScheme = PhoneColorScheme) {
        Surface(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            color = Bg,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .padding(top = 12.dp, bottom = 16.dp),
                    ) {
                        Wordmark()
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        when (tab) {
                            PhoneTab.Usage -> UsageTab(
                                provider = provider,
                                accounts = accounts.filter { it.account.provider == provider },
                                isRefreshing = isRefreshing,
                                saveState = saveState,
                                onSelectProvider = { provider = it },
                                onSelectAccount = ::selectAccount,
                                onRefresh = { scope.launch { refreshUsage(force = true) } },
                                onOpenAccounts = { tab = PhoneTab.Accounts },
                                onOpenSettings = { tab = PhoneTab.Settings },
                            )

                            PhoneTab.Accounts -> AccountsTab(
                                accounts = accounts,
                                onAdd = { target ->
                                    if (target == Provider.Claude) {
                                        claudeTarget = null
                                        claudeManual = false
                                        openClaudeLogin()
                                        showClaudeSheet = true
                                    } else {
                                        codexTarget = null
                                        showCodexSheet = true
                                        startCodexLogin()
                                    }
                                },
                                onReconnect = { account ->
                                    if (account.provider == Provider.Claude) {
                                        claudeTarget = account
                                        claudeManual = false
                                        openClaudeLogin()
                                        showClaudeSheet = true
                                    } else {
                                        codexTarget = account
                                        showCodexSheet = true
                                        startCodexLogin()
                                    }
                                },
                                onRename = {
                                    renaming = it
                                    renameText = it.name
                                },
                                onRemove = { confirmRemove = it },
                                onShowUsage = {
                                    selectAccount(it)
                                    tab = PhoneTab.Usage
                                },
                            )

                            PhoneTab.Settings -> SettingsTab(
                                language = language,
                                twoAccounts = Provider.entries.all { p -> accounts.any { it.account.provider == p } },
                                tileShowsSevenDay = tileShowsSevenDay,
                                highUsageAlertsEnabled = highUsageAlertsEnabled,
                                renewalAlertsEnabled = renewalAlertsEnabled,
                                renewalOnTime = renewalOnTime,
                                onLanguageChange = { tag ->
                                    WearSyncRepository(context).publishLanguage(tag)
                                    AppLanguage.set(context, tag)
                                },
                                onAllowExactAlarms = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")),
                                        )
                                    }
                                },
                                onTileShowsSevenDayChange = { enabled ->
                                    tileShowsSevenDay = enabled
                                    scope.launch(Dispatchers.IO) { refreshManager.updateTileShowsSevenDay(enabled) }
                                    saveState = context.getString(R.string.status_tile_synced)
                                },
                                onHighUsageAlertsChange = { enabled ->
                                    if (enabled) onRequestNotificationPermission()
                                    highUsageAlertsEnabled = enabled
                                    scope.launch(Dispatchers.IO) { refreshManager.updateHighUsageAlerts(enabled) }
                                    saveState = context.getString(
                                        if (enabled) R.string.status_high_usage_on else R.string.status_high_usage_off,
                                    )
                                },
                                onRenewalAlertsChange = { enabled ->
                                    if (enabled) onRequestNotificationPermission()
                                    renewalAlertsEnabled = enabled
                                    scope.launch(Dispatchers.IO) { resetWatcher.setEnabled(enabled) }
                                    saveState = context.getString(
                                        if (enabled) R.string.status_renewal_on else R.string.status_renewal_off,
                                    )
                                },
                            )
                        }
                    }
                    BottomNav(selected = tab, onSelect = { tab = it })
                }

                if (showClaudeSheet) {
                    AppSheet(onDismiss = { showClaudeSheet = false }) {
                        SheetTitle(stringResource(R.string.claude_login_title))
                        Text(
                            text = stringResource(
                                if (claudeManual) R.string.claude_login_intro_manual else R.string.claude_login_intro,
                            ),
                            fontSize = 16.sp,
                            lineHeight = 26.sp,
                            color = MutedInk,
                        )
                        if (!claudeManual) {
                            SecondaryButton(stringResource(R.string.claude_login_open_page), { openClaudeLogin() })
                        }
                        OutlinedTextField(
                            value = if (claudeManual) token else claudeCode,
                            onValueChange = { if (claudeManual) token = it else claudeCode = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = {
                                Text(stringResource(if (claudeManual) R.string.claude_login_token_label else R.string.claude_login_code_label))
                            },
                            visualTransformation = if (claudeManual) {
                                PasswordVisualTransformation()
                            } else {
                                androidx.compose.ui.text.input.VisualTransformation.None
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = appFieldColors(),
                        )
                        PrimaryButton(
                            text = stringResource(if (claudeManual) R.string.claude_login_save else R.string.claude_login_connect),
                            enabled = !claudeBusy && (if (claudeManual) token else claudeCode).isNotBlank(),
                            onClick = {
                                if (claudeManual) {
                                    scope.launch {
                                        try {
                                            connectClaude { it.saveManualToken(token) }
                                            token = ""
                                            showClaudeSheet = false
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            claudeStatus = e.userMessage(context, R.string.claude_login_failed)
                                        }
                                    }
                                } else {
                                    submitClaudeCode()
                                }
                            },
                        )
                        if (claudeStatus.isNotBlank()) {
                            CenteredNote(claudeStatus)
                        }
                        TextAction(
                            text = stringResource(
                                if (claudeManual) R.string.claude_login_browser_mode else R.string.claude_login_manual_mode,
                            ),
                            onClick = {
                                claudeManual = !claudeManual
                                claudeStatus = ""
                            },
                        )
                    }
                }

                confirmRemove?.let { account ->
                    AppSheet(onDismiss = { confirmRemove = null }) {
                        SheetTitle(stringResource(R.string.accounts_disconnect_title, account.name))
                        Text(
                            text = stringResource(
                                if (account.provider == Provider.Claude) {
                                    R.string.accounts_disconnect_claude_body
                                } else {
                                    R.string.accounts_disconnect_codex_body
                                },
                            ),
                            fontSize = 16.sp,
                            lineHeight = 26.sp,
                            color = MutedInk,
                        )
                        SecondaryButton(stringResource(R.string.accounts_keep_connected), { confirmRemove = null })
                        DangerButton(
                            text = stringResource(R.string.accounts_disconnect),
                            onClick = {
                                confirmRemove = null
                                scope.launch {
                                    withContext(Dispatchers.IO) { refreshManager.remove(account) }
                                    reloadAccounts()
                                    if (!refreshManager.hasAnyAccount()) refreshScheduler.cancel()
                                    saveState = context.getString(R.string.status_account_disconnected, account.name)
                                }
                            },
                        )
                    }
                }

                renaming?.let { account ->
                    AppSheet(onDismiss = { renaming = null }) {
                        SheetTitle(stringResource(R.string.accounts_rename_title))
                        OutlinedTextField(
                            value = renameText,
                            onValueChange = { renameText = it.take(MAX_ACCOUNT_NAME) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(stringResource(R.string.accounts_rename_label)) },
                            shape = RoundedCornerShape(12.dp),
                            colors = appFieldColors(),
                        )
                        PrimaryButton(
                            text = stringResource(R.string.accounts_rename_save),
                            enabled = renameText.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { refreshManager.rename(account, renameText) }
                                    reloadAccounts()
                                }
                                renaming = null
                            },
                        )
                    }
                }

                if (showCodexSheet) {
                    AppSheet(
                        onDismiss = {
                            showCodexSheet = false
                            codexJob?.cancel()
                        },
                    ) {
                        SheetTitle(stringResource(R.string.codex_login_title))
                        Text(
                            text = stringResource(R.string.codex_login_intro),
                            fontSize = 16.sp,
                            lineHeight = 26.sp,
                            color = MutedInk,
                        )
                        val login = codexLogin
                        if (login == null) {
                            CenteredNote(codexStatus.ifBlank { stringResource(R.string.codex_login_requesting) })
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SurfaceWarm)
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(text = stringResource(R.string.codex_login_device_code), fontSize = 12.sp, color = MutedInk)
                                Text(
                                    text = login.userCode,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 25.sp,
                                    letterSpacing = 1.sp,
                                    color = Ink,
                                    style = NumberStyle,
                                )
                                Row {
                                    TextAction(
                                        text = stringResource(R.string.codex_login_copy_code),
                                        onClick = { clipboard.setText(AnnotatedString(login.userCode)) },
                                    )
                                    TextAction(
                                        text = stringResource(R.string.codex_login_open_page),
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(CodexApi.VERIFICATION_URL)),
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        }
                        if (codexStatus.isNotBlank()) {
                            CenteredNote(codexStatus)
                        }
                        SecondaryButton(
                            text = stringResource(R.string.codex_login_cancel),
                            onClick = {
                                codexJob?.cancel()
                                showCodexSheet = false
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageTab(
    provider: Provider,
    accounts: List<AccountUsage>,
    isRefreshing: Boolean,
    saveState: String,
    onSelectProvider: (Provider) -> Unit,
    onSelectAccount: (Account) -> Unit,
    onRefresh: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        val selected = accounts.firstOrNull { it.active }
        val windows = listOf(
            UsageWindow(
                label = stringResource(R.string.window_5h),
                caption = stringResource(R.string.usage_window_current),
                percent = selected?.fiveHourPercent ?: 0,
                resetAt = selected?.fiveHourResetAt ?: 0L,
                accent = true,
            ),
            UsageWindow(
                label = stringResource(R.string.window_7d),
                caption = stringResource(R.string.usage_window_weekly),
                percent = selected?.sevenDayPercent ?: 0,
                resetAt = selected?.sevenDayResetAt ?: 0L,
                accent = false,
            ),
        )
        val connected = selected?.hasUsage == true
        val signedIn = selected?.signedIn == true
        val failure = selected?.error.orEmpty()
        val peak = windows.maxOf { it.percent }
        val status = when {
            !signedIn -> stringResource(R.string.status_signed_out)
            !connected -> stringResource(R.string.status_no_usage)
            peak >= 100 -> stringResource(R.string.status_limit_reached)
            peak >= 90 -> stringResource(R.string.status_near_limit)
            peak >= 70 -> stringResource(R.string.status_watch_consumption)
            else -> stringResource(R.string.status_within_limits)
        }
        val refreshDescription = stringResource(
            R.string.usage_refresh_content_description,
            selected?.account?.name ?: provider.title,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.usage_title),
                    fontFamily = FontFamily.Serif,
                    fontSize = 28.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Medium,
                    color = Ink,
                )
                Text(
                    text = status,
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    color = if (connected && peak >= 90) DangerInk else MutedInk,
                )
            }
            if (connected) {
                IconButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    modifier = Modifier
                        .size(48.dp)
                        .background(SurfaceWarm, CircleShape)
                        .semantics { contentDescription = refreshDescription },
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Ink2,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(imageVector = AppIcons.Refresh, contentDescription = null, tint = Ink)
                    }
                }
            }
        }
        ProviderSwitch(provider = provider, onSelect = onSelectProvider)
        if (accounts.size > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountSwitch(accounts = accounts, onSelect = onSelectAccount)
                Text(
                    text = stringResource(R.string.usage_active_account_note),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = MutedInk,
                )
            }
        }

        when {
            connected -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                val refreshedAt = selected?.refreshedAt ?: 0L
                val note = when {
                    isRefreshing -> stringResource(R.string.usage_refreshing_data)
                    refreshedAt > 0L -> freshnessLabel(refreshedAt)
                    else -> ""
                }
                if (note.isNotBlank()) {
                    Text(text = note, fontSize = 14.sp, lineHeight = 20.sp, color = MutedInk)
                }
                RefreshMessages(saveState = if (isRefreshing) "" else saveState, failure = failure)
                PaperCard {
                    windows.forEachIndexed { index, window ->
                        if (index > 0) HorizontalRule()
                        WindowBlock(window)
                    }
                }
            }

            signedIn -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                EmptyCard(
                    title = stringResource(R.string.usage_empty_title),
                    body = stringResource(R.string.usage_empty_body),
                    action = stringResource(if (isRefreshing) R.string.usage_refreshing else R.string.usage_refresh_action),
                    actionEnabled = !isRefreshing,
                    onAction = onRefresh,
                )
                // A rejected token or failed first fetch must stay visible here, not only once data exists.
                RefreshMessages(saveState = if (isRefreshing) "" else saveState, failure = failure)
            }

            else -> EmptyCard(
                title = stringResource(R.string.usage_connect_title, provider.title),
                body = stringResource(R.string.usage_connect_body),
                action = stringResource(R.string.usage_connect_action, provider.title),
                onAction = onOpenAccounts,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = onOpenSettings)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = AppIcons.Watch,
                contentDescription = null,
                tint = MutedInk,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.usage_watch_title),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = Ink,
                )
                Text(text = stringResource(R.string.usage_watch_body), fontSize = 14.sp, lineHeight = 20.sp, color = MutedInk)
            }
            Icon(
                imageVector = AppIcons.Arrow,
                contentDescription = null,
                tint = MutedInk,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun RefreshMessages(saveState: String, failure: String) {
    if (saveState.isNotBlank() && failure.isBlank() && saveState != stringResource(R.string.status_usage_refreshed)) {
        Text(
            text = saveState,
            modifier = Modifier.fillMaxWidth(),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = MutedInk,
        )
    }
    if (failure.isNotBlank()) {
        Text(
            text = failure,
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            fontSize = 16.sp,
            lineHeight = 24.sp,
            color = DangerInk,
        )
    }
}

@Composable
private fun ProviderSwitch(provider: Provider, onSelect: (Provider) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceWarm)
            .selectableGroup()
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Provider.entries.forEach { item ->
            val selected = item == provider
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) SurfaceCream else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(item) })
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandIcon(item.icon)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = item.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (selected) Ink else MutedInk,
                )
            }
        }
    }
}

@Composable
private fun AccountSwitch(accounts: List<AccountUsage>, onSelect: (Account) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceWarm)
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        accounts.forEach { usage ->
            val selected = usage.active
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) SurfaceCream else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(usage.account) })
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = usage.account.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    color = if (selected) Ink else MutedInk,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WindowBlock(window: UsageWindow) {
    val usageDescription = stringResource(R.string.usage_window_content_description, window.label)
    val availableText = stringResource(R.string.usage_available, (100 - window.percent).coerceAtLeast(0))
    val renewalText = when (val renewal = renewal(window.resetAt)) {
        Renewal.Unknown -> stringResource(R.string.renewal_unknown)
        Renewal.Awaiting -> stringResource(R.string.renewal_awaiting)
        is Renewal.In -> stringResource(R.string.renewal_in, renewal.remaining)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (window.accent) SurfaceCream else Bg)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f).align(Alignment.CenterVertically)) {
                Text(
                    text = window.label,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = Ink,
                )
                Text(text = window.caption, fontSize = 14.sp, lineHeight = 20.sp, color = MutedInk)
            }
            Row {
                Text(
                    text = window.percent.toString(),
                    style = NumberStyle,
                    fontSize = if (window.accent) 44.sp else 32.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-1).sp,
                    color = Ink,
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    text = "%",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = Ink,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        UsageMeter(
            percent = window.percent,
            fill = when {
                window.percent >= 90 -> DangerInk
                window.accent -> Accent
                else -> Ink2
            },
            modifier = Modifier.semantics {
                contentDescription = usageDescription
                progressBarRangeInfo = ProgressBarRangeInfo(window.percent.coerceIn(0, 100) / 100f, 0f..1f)
            },
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = availableText,
                style = NumberStyle,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = MutedInk,
            )
            Text(
                text = renewalText,
                style = NumberStyle,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Medium,
                color = Ink2,
            )
        }
    }
}

@Composable
private fun EmptyCard(
    title: String,
    body: String,
    action: String? = null,
    actionEnabled: Boolean = true,
    onAction: () -> Unit = {},
) {
    PaperCard {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(
                text = title,
                fontFamily = FontFamily.Serif,
                fontSize = 25.sp,
                fontWeight = FontWeight.Medium,
                color = Ink,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = body, fontSize = 16.sp, lineHeight = 26.sp, color = MutedInk)
            if (action != null) {
                Spacer(modifier = Modifier.height(20.dp))
                PrimaryButton(text = action, onClick = onAction, enabled = actionEnabled)
            }
        }
    }
}

@Composable
private fun AccountsTab(
    accounts: List<AccountUsage>,
    onAdd: (Provider) -> Unit,
    onReconnect: (Account) -> Unit,
    onRename: (Account) -> Unit,
    onRemove: (Account) -> Unit,
    onShowUsage: (Account) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ViewHeading(stringResource(R.string.accounts_title), stringResource(R.string.accounts_subtitle))
        Spacer(modifier = Modifier.height(8.dp))
        Provider.entries.forEach { provider ->
            val providerAccounts = accounts.filter { it.account.provider == provider }
            if (providerAccounts.isEmpty()) {
                AccountCard(
                    provider = provider,
                    title = provider.title,
                    connected = false,
                    description = stringResource(
                        if (provider == Provider.Claude) {
                            R.string.accounts_claude_no_token
                        } else {
                            R.string.accounts_codex_disconnected
                        },
                    ),
                ) {
                    SecondaryButton(
                        text = stringResource(
                            if (provider == Provider.Claude) R.string.accounts_connect_claude else R.string.accounts_connect_codex,
                        ),
                        onClick = { onAdd(provider) },
                    )
                }
            } else {
                providerAccounts.forEach { usage ->
                    AccountCard(
                        provider = provider,
                        title = usage.account.name,
                        connected = usage.signedIn,
                        description = when (provider) {
                            Provider.Claude -> stringResource(
                                if (usage.signedIn) R.string.accounts_claude_token_saved else R.string.accounts_claude_no_token,
                            )
                            Provider.Codex -> if (usage.signedIn) {
                                stringResource(R.string.accounts_codex_plan, usage.planType).trim()
                            } else {
                                stringResource(R.string.accounts_codex_disconnected)
                            }
                        },
                    ) {
                        if (usage.signedIn) {
                            ConnectedActions(
                                onShowUsage = { onShowUsage(usage.account) },
                                onRename = { onRename(usage.account) },
                                onDisconnect = { onRemove(usage.account) },
                            )
                        } else {
                            SecondaryButton(
                                text = stringResource(R.string.accounts_reconnect),
                                onClick = { onReconnect(usage.account) },
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TextAction(stringResource(R.string.accounts_rename), onClick = { onRename(usage.account) })
                                TextAction(
                                    stringResource(R.string.accounts_disconnect),
                                    onClick = { onRemove(usage.account) },
                                    color = DangerInk,
                                )
                            }
                        }
                    }
                }
                SecondaryButton(
                    text = stringResource(R.string.accounts_add, provider.title),
                    onClick = { onAdd(provider) },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = AppIcons.Lock,
                contentDescription = null,
                tint = MutedInk,
                modifier = Modifier.padding(top = 2.dp).size(24.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.accounts_privacy_title),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = Ink,
                )
                Text(
                    text = stringResource(R.string.accounts_privacy_body),
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    color = MutedInk,
                )
            }
        }
    }
}

@Composable
private fun AccountCard(
    provider: Provider,
    title: String,
    connected: Boolean,
    description: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    PaperCard {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BrandIcon(provider.icon)
                    Text(
                        text = title,
                        fontFamily = FontFamily.Serif,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Medium,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = if (connected) AppIcons.Check else AppIcons.Link,
                    contentDescription = null,
                    tint = if (connected) StatusInk else MutedInk,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(if (connected) R.string.accounts_connected else R.string.accounts_disconnected),
                    fontSize = 12.sp,
                    color = if (connected) StatusInk else MutedInk,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = description, fontSize = 14.sp, lineHeight = 22.sp, color = MutedInk)
            Spacer(modifier = Modifier.height(16.dp))
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConnectedActions(onShowUsage: () -> Unit, onRename: () -> Unit, onDisconnect: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextAction(text = stringResource(R.string.accounts_view_usage), onClick = onShowUsage, trailingIcon = AppIcons.Arrow)
        TextAction(text = stringResource(R.string.accounts_rename), onClick = onRename)
        TextAction(text = stringResource(R.string.accounts_disconnect), onClick = onDisconnect, color = DangerInk)
    }
}

@Composable
private fun SettingsTab(
    language: String,
    onLanguageChange: (String) -> Unit,
    twoAccounts: Boolean,
    tileShowsSevenDay: Boolean,
    highUsageAlertsEnabled: Boolean,
    renewalAlertsEnabled: Boolean,
    onTileShowsSevenDayChange: (Boolean) -> Unit,
    onHighUsageAlertsChange: (Boolean) -> Unit,
    onRenewalAlertsChange: (Boolean) -> Unit,
    renewalOnTime: Boolean,
    onAllowExactAlarms: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(32.dp),
    ) {
        ViewHeading(stringResource(R.string.settings_title), stringResource(R.string.settings_subtitle))
        if (AppLanguage.isSelectable()) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SectionTitle(stringResource(R.string.settings_language_section))
                LanguageSwitch(selected = language, onSelect = onLanguageChange)
                Text(
                    text = stringResource(R.string.settings_language_helper),
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    color = MutedInk,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionTitle(stringResource(R.string.settings_watch_section))
            PaperCard {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SettingRow(
                        title = stringResource(R.string.settings_tile_title),
                        helper = stringResource(
                            if (twoAccounts) R.string.settings_tile_helper_two else R.string.settings_tile_helper_one,
                        ),
                        checked = tileShowsSevenDay,
                        onCheckedChange = onTileShowsSevenDayChange,
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionTitle(stringResource(R.string.settings_alerts_section))
            PaperCard {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SettingRow(
                        title = stringResource(R.string.settings_high_alerts_title),
                        helper = stringResource(R.string.settings_high_alerts_helper),
                        checked = highUsageAlertsEnabled,
                        onCheckedChange = onHighUsageAlertsChange,
                    )
                    HorizontalRule()
                    SettingRow(
                        title = stringResource(R.string.settings_renewal_title),
                        helper = stringResource(R.string.settings_renewal_helper),
                        checked = renewalAlertsEnabled,
                        onCheckedChange = onRenewalAlertsChange,
                    )
                }
            }
            if (renewalAlertsEnabled && !renewalOnTime) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.settings_exact_alarm_note),
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                        color = MutedInk,
                    )
                    TextAction(
                        text = stringResource(R.string.settings_allow_exact_alarms),
                        onClick = onAllowExactAlarms,
                        trailingIcon = AppIcons.Arrow,
                    )
                }
            }
            if (highUsageAlertsEnabled) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceWarm)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(text = stringResource(R.string.settings_alert_example_title), fontSize = 12.sp, color = MutedInk)
                    Text(
                        text = stringResource(R.string.settings_alert_example_headline),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Ink,
                    )
                    Text(
                        text = stringResource(R.string.settings_alert_example_body),
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                        color = MutedInk,
                    )
                }
            }
        }
        CenteredNote(stringResource(R.string.settings_applied_note))
    }
}

@Composable
private fun LanguageSwitch(selected: String, onSelect: (String) -> Unit) {
    val options = listOf(
        AppLanguage.SYSTEM to stringResource(R.string.language_system),
        AppLanguage.PORTUGUESE to "Português",
        AppLanguage.ENGLISH to "English",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceWarm)
            .selectableGroup()
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (tag, label) ->
            val isSelected = tag == selected
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) SurfaceCream else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(tag) })
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isSelected) Ink else MutedInk,
                )
            }
        }
    }
}

@Composable
private fun BottomNav(selected: PhoneTab, onSelect: (PhoneTab) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().background(Bg)) {
        HorizontalRule()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PhoneTab.entries.forEach { tab ->
                val active = tab == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = if (active) AccentActive else MutedInk,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(tab.labelRes),
                        fontSize = 14.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) Ink else MutedInk,
                    )
                    if (active) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .size(width = 24.dp, height = 3.dp)
                                .clip(CircleShape)
                                .background(Accent),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCream,
        contentColor = Ink,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(bottom = 8.dp),
        fontFamily = FontFamily.Serif,
        fontSize = 32.sp,
        fontWeight = FontWeight.Medium,
        color = Ink,
    )
}

@Composable
private fun appFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = SurfaceCream,
    unfocusedContainerColor = SurfaceCream,
    focusedBorderColor = Accent,
    unfocusedBorderColor = ControlBorder,
    focusedLabelColor = Accent,
    unfocusedLabelColor = MutedInk,
    cursorColor = Accent,
)

internal sealed interface Renewal {
    data object Unknown : Renewal
    data object Awaiting : Renewal
    data class In(val remaining: String) : Renewal
}

internal fun renewal(resetAt: Long, now: Long = Instant.now().epochSecond): Renewal {
    if (resetAt <= 0L) return Renewal.Unknown
    val seconds = resetAt - now
    if (seconds <= 0L) return Renewal.Awaiting
    val minutes = (seconds + 59) / 60
    val days = minutes / 1440
    val hours = (minutes % 1440) / 60
    val mins = minutes % 60
    val remaining = when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${mins.toString().padStart(2, '0')}min"
        else -> "${mins}min"
    }
    return Renewal.In(remaining)
}

@Composable
private fun freshnessLabel(timestamp: Long): String {
    val minutes = ((System.currentTimeMillis() - timestamp) / 60_000L).coerceAtLeast(0L)
    return if (minutes < 1) {
        stringResource(R.string.usage_updated_now)
    } else {
        stringResource(R.string.usage_updated_minutes, minutes)
    }
}
