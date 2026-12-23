package io.github.pendiego.tidemark

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.pendiego.tidemark.data.Account
import io.github.pendiego.tidemark.data.AccountRegistry
import io.github.pendiego.tidemark.data.AccountUsage
import io.github.pendiego.tidemark.data.AppLanguage
import io.github.pendiego.tidemark.data.AppUpdater
import io.github.pendiego.tidemark.data.ClaudeAccount
import io.github.pendiego.tidemark.data.ClaudeUsageClient
import io.github.pendiego.tidemark.data.CodexRepository
import io.github.pendiego.tidemark.data.DeviceLogin
import io.github.pendiego.tidemark.data.MAX_ACCOUNT_NAME
import io.github.pendiego.tidemark.data.OpenCodeApi
import io.github.pendiego.tidemark.data.Provider
import io.github.pendiego.tidemark.data.ProviderUsageRepository
import io.github.pendiego.tidemark.data.UsageRefreshManager
import io.github.pendiego.tidemark.data.UsageRefreshScheduler
import io.github.pendiego.tidemark.data.UsageRepository
import io.github.pendiego.tidemark.data.UsageResetWatcher
import io.github.pendiego.tidemark.data.UsageSettings
import io.github.pendiego.tidemark.data.UserMessageException
import io.github.pendiego.tidemark.data.WearSyncRepository
import io.github.pendiego.tidemark.data.accountUsages
import io.github.pendiego.tidemark.data.providerVault
import io.github.pendiego.tidemark.data.startDeviceLogin
import io.github.pendiego.tidemark.data.userMessage
import io.github.pendiego.tidemark.design.AppSheet
import io.github.pendiego.tidemark.design.AppTextField
import io.github.pendiego.tidemark.design.Bg
import io.github.pendiego.tidemark.design.DangerButton
import io.github.pendiego.tidemark.design.Motion
import io.github.pendiego.tidemark.design.MutedInk
import io.github.pendiego.tidemark.design.PrimaryButton
import io.github.pendiego.tidemark.design.SecondaryButton
import io.github.pendiego.tidemark.design.SheetTitle
import io.github.pendiego.tidemark.design.TidemarkTheme
import io.github.pendiego.tidemark.design.rememberTideMotion
import io.github.pendiego.tidemark.widget.UsageWidgetProvider
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_SETTINGS = "open_settings"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val appContext = applicationContext
        val refreshManager = UsageRefreshManager(appContext)
        val refreshScheduler = UsageRefreshScheduler(appContext)
        lifecycleScope.launch(Dispatchers.IO) {
            WearSyncRepository(appContext).publishLanguage(AppLanguage.current(appContext))
            UsageWidgetProvider.updateAll(appContext)
            if (!refreshManager.hasAnyAccount()) {
                refreshScheduler.cancel()
            } else {
                refreshScheduler.scheduleNext()
            }
        }

        enableEdgeToEdge()
        val openSettings = intent.getBooleanExtra(EXTRA_OPEN_SETTINGS, false)
        setContent {
            val initialAccounts by produceState<List<AccountUsage>?>(null) {
                value = withContext(Dispatchers.IO) { accountUsages(appContext) }
            }
            initialAccounts?.let { accounts ->
                TidemarkApp(
                    refreshManager = refreshManager,
                    refreshScheduler = refreshScheduler,
                    initialAccounts = accounts,
                    openSettings = openSettings,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 90)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun TidemarkApp(
    refreshManager: UsageRefreshManager,
    refreshScheduler: UsageRefreshScheduler,
    initialAccounts: List<AccountUsage>,
    openSettings: Boolean,
    onRequestNotificationPermission: () -> Unit,
) {
    var token by remember { mutableStateOf("") }
    var isRefreshing by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(if (openSettings) PhoneTab.Settings else PhoneTab.Usage) }
    var onboarding by rememberSaveable { mutableStateOf(initialAccounts.isEmpty() && !openSettings) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var tokenProvider by remember { mutableStateOf<Provider?>(null) }
    var deviceProvider by remember { mutableStateOf<Provider?>(null) }
    var tokenTarget by remember { mutableStateOf<Account?>(null) }
    var deviceTarget by remember { mutableStateOf<Account?>(null) }
    var renaming by remember { mutableStateOf<Account?>(null) }
    var renameText by remember { mutableStateOf("") }
    var confirmRemove by remember { mutableStateOf<Account?>(null) }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val language = remember { AppLanguage.current(context) }
    val updater = remember { AppUpdater(context) }
    var updateVersion by remember { mutableStateOf(updater.availableVersion()) }
    var updateBusy by remember { mutableStateOf(false) }
    var updateStatus by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    val registry = remember { AccountRegistry(context) }
    val settings = remember { UsageSettings(context) }
    var accounts by remember { mutableStateOf(initialAccounts) }
    var tileShowsSevenDay by remember { mutableStateOf(settings.tileShowsSevenDay) }
    var highUsageAlertsEnabled by remember { mutableStateOf(settings.highUsageAlertsEnabled) }
    var paceAlertsEnabled by remember { mutableStateOf(settings.paceAlertsEnabled) }
    var deviceLogin by remember { mutableStateOf<DeviceLogin?>(null) }
    var deviceStatus by remember { mutableStateOf("") }
    var deviceFailed by remember { mutableStateOf(false) }
    var deviceJob by remember { mutableStateOf<Job?>(null) }
    var tokenStatus by remember { mutableStateOf("") }
    var tokenBusy by remember { mutableStateOf(false) }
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
        try {
            withContext(Dispatchers.IO) { refreshManager.refreshIfStale(force) }
            reloadAccounts()
        } finally {
            isRefreshing = false
        }
    }

    suspend fun afterConnect(account: Account) {
        withContext(Dispatchers.IO) { refreshManager.setActive(account) }
        if (renewalAlertsEnabled && !onboarding) onRequestNotificationPermission()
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
    suspend fun connectToken(provider: Provider, pasted: String) {
        val target = tokenTarget
        val account = withContext(Dispatchers.IO) {
            if (target == null) {
                when (provider) {
                    Provider.Claude -> ClaudeUsageClient().fetch(pasted).getOrThrow()
                    Provider.OpenCode -> OpenCodeApi.fetchUsage(pasted)
                    else -> error("Unsupported provider ${provider.id}")
                }
            }
            val created = target ?: registry.add(provider)
            try {
                when (provider) {
                    Provider.Claude -> ClaudeAccount(context, created.id).saveToken(pasted)
                    Provider.OpenCode -> providerVault(context, created).saveToken(pasted)
                    else -> error("Unsupported provider ${provider.id}")
                }
            } catch (e: Exception) {
                if (target == null) refreshManager.remove(created)
                throw e
            }
            created
        }
        afterConnect(account)
    }

    fun submitToken() {
        val provider = tokenProvider ?: return
        val pasted = token
        tokenBusy = true
        tokenStatus = ""
        scope.launch {
            try {
                connectToken(provider, pasted)
                token = ""
                tokenStatus = ""
                tokenProvider = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                tokenStatus = e.userMessage(context, R.string.login_failed, provider.title)
            } finally {
                tokenBusy = false
            }
        }
    }

    fun checkUpdate() {
        if (updateBusy) return
        updateBusy = true
        updateStatus = context.getString(R.string.update_checking)
        scope.launch {
            try {
                val latest = withContext(Dispatchers.IO) {
                    updater.check()
                    updater.availableVersion()
                }
                updateVersion = latest
                updateStatus = if (latest == null) context.getString(R.string.update_current) else ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateStatus = e.userMessage(context, R.string.error_update_check)
            } finally {
                updateBusy = false
            }
        }
    }

    fun installUpdate() {
        if (updateBusy) return
        updateBusy = true
        updateStatus = context.getString(R.string.update_downloading)
        scope.launch {
            try {
                withContext(Dispatchers.IO) { updater.install() }
                updateVersion = updater.availableVersion()
                updateStatus = ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateStatus = e.userMessage(context, R.string.error_update_install)
            } finally {
                updateBusy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { runCatching { updater.checkIfDue() } }
        updateVersion = updater.availableVersion()
    }

    // repeatOnLifecycle: composition outlives onStop, so unbounded loops would keep polling from the background.
    LaunchedEffect(accounts.isNotEmpty(), lifecycleOwner) {
        if (accounts.isEmpty()) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            refreshScheduler.scheduleNext()
            while (true) {
                if (!isRefreshing) refreshUsage(force = false)
                delay(UsageRefreshManager.CACHE_TTL_MS)
            }
        }
    }

    // The alarm receiver and the Wear listener write these prefs in the background; redraw on change
    // instead of polling. The effect holds the listener strongly (prefs keep listeners weakly).
    DisposableEffect(accounts.map { it.account.id }) {
        var reload: Job? = null
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            reload?.cancel()
            reload = scope.launch {
                delay(50)
                reloadAccounts()
            }
            tileShowsSevenDay = settings.tileShowsSevenDay
            highUsageAlertsEnabled = settings.highUsageAlertsEnabled
            paceAlertsEnabled = settings.paceAlertsEnabled
        }
        val usageRepositories = accounts
            .filter { it.account.provider == Provider.Claude }
            .map { UsageRepository(context, it.account.id) }
        val codexRepositories = accounts
            .filter { it.account.provider == Provider.Codex }
            .map { CodexRepository(context, it.account.id) }
        val providerRepositories = accounts
            .filter { it.account.provider == Provider.OpenCode || it.account.provider == Provider.Copilot }
            .map { ProviderUsageRepository(context, it.account.id) }
        registry.registerListener(listener)
        settings.registerListener(listener)
        usageRepositories.forEach { it.registerListener(listener) }
        codexRepositories.forEach { it.registerListener(listener) }
        providerRepositories.forEach { it.registerListener(listener) }
        onDispose {
            registry.unregisterListener(listener)
            settings.unregisterListener(listener)
            usageRepositories.forEach { it.unregisterListener(listener) }
            codexRepositories.forEach { it.unregisterListener(listener) }
            providerRepositories.forEach { it.unregisterListener(listener) }
        }
    }

    fun beginDeviceLogin(provider: Provider) {
        deviceJob?.cancel()
        deviceFailed = false
        deviceStatus = ""
        deviceLogin = null
        deviceJob = scope.launch {
            try {
                val login = withContext(Dispatchers.IO) { startDeviceLogin(context, provider) }
                deviceLogin = login
                deviceStatus = ""
                // Codes expire after 15 minutes on the provider side.
                val deadline = System.currentTimeMillis() + 15 * 60_000L
                var approved: ((Account) -> Unit)? = null
                while (approved == null) {
                    if (System.currentTimeMillis() > deadline) throw UserMessageException(R.string.device_login_code_expired)
                    delay(login.intervalSeconds * 1000)
                    approved = try {
                        withContext(Dispatchers.IO) { login.poll() }
                    } catch (e: IOException) {
                        // Android blocks network for backgrounded apps (the user is in the browser),
                        // which surfaces as DNS/connect failures; keep polling until they return.
                        if (e !is UnknownHostException && e !is SocketException && e !is SocketTimeoutException) throw e
                        null
                    }
                }
                val store = checkNotNull(approved)
                deviceStatus = context.getString(R.string.status_connecting)
                val target = deviceTarget
                val account = withContext(Dispatchers.IO) {
                    val created = target ?: registry.add(provider)
                    try {
                        store(created)
                    } catch (e: Exception) {
                        if (target == null) refreshManager.remove(created)
                        throw e
                    }
                    created
                }
                afterConnect(account)
                deviceStatus = ""
                deviceProvider = null
            } catch (e: CancellationException) {
                deviceStatus = ""
                throw e
            } catch (e: Exception) {
                deviceFailed = true
                deviceStatus = e.userMessage(context, R.string.login_failed, provider.title)
            } finally {
                deviceLogin = null
            }
        }
    }

    fun openDevicePage() {
        val login = deviceLogin ?: return
        clipboard.setText(AnnotatedString(login.userCode))
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(login.pageUrl)))
        }
        deviceStatus = context.getString(R.string.device_login_waiting)
    }

    fun changeAccount(change: () -> Unit) {
        scope.launch {
            withContext(Dispatchers.IO) { change() }
            reloadAccounts()
        }
    }

    fun openSignIn(provider: Provider, target: Account?) {
        when (provider) {
            Provider.Claude, Provider.OpenCode -> {
                tokenTarget = target
                token = ""
                tokenStatus = ""
                tokenProvider = provider
            }
            Provider.Codex, Provider.Copilot -> {
                deviceTarget = target
                deviceProvider = provider
                beginDeviceLogin(provider)
            }
        }
    }

    val now by produceState(Instant.now().epochSecond) {
        while (true) {
            value = Instant.now().epochSecond
            delay(30_000)
        }
    }
    // Held here so the water does not rise from zero again on a tab change or on leaving a detail.
    val tide = rememberTideMotion(isRefreshing, accounts.flatMap { usage -> usage.windows.map { it.percent } })
    val view = LocalView.current
    // Only a refresh the user asked for buzzes, and only when every account it asked about answered.
    val refresh: () -> Unit = {
        scope.launch {
            // Taken before the refresh: an expired Codex login signs its account out during it.
            val asked = accounts.filter { it.signedIn }.map { it.account.id }
            refreshUsage(force = true)
            val answered = accounts.filter { it.account.id in asked }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && answered.isNotEmpty() &&
                answered.all { it.signedIn && it.error.isBlank() }
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            }
        }
    }
    val reconnect: (Account) -> Unit = { openSignIn(it.provider, it) }
    val connected = accounts.firstOrNull { it.signedIn }.takeIf { tokenProvider == null && deviceProvider == null }
    val askAlerts = renewalAlertsEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    TidemarkTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Bg,
        ) {
            AnimatedContent(
                targetState = onboarding,
                transitionSpec = { fadeIn(tween(Motion.Base)) togetherWith fadeOut(tween(Motion.Exit)) },
                label = "onboarding",
            ) { showOnboarding ->
                if (showOnboarding) {
                    Onboarding(
                        connected = connected,
                        isRefreshing = isRefreshing,
                        now = now,
                        askAlerts = askAlerts,
                        onConnect = { openSignIn(it, null) },
                        onAllowAlerts = {
                            onRequestNotificationPermission()
                            onboarding = false
                        },
                        onFinish = { onboarding = false },
                    )
                } else {
                    AppFrame(
                        tab = tab,
                        showRefresh = tab == PhoneTab.Usage && accounts.any { it.signedIn },
                        isRefreshing = isRefreshing,
                        onRefresh = refresh,
                        worstPercent = worstPercent(accounts, now),
                        tide = tide,
                        onSelect = {
                            if (it == PhoneTab.Usage) detailId = null
                            tab = it
                        },
                    ) { shownTab ->
                        when (shownTab) {
                            PhoneTab.Usage -> UsageScreen(
                                active = tab == PhoneTab.Usage,
                                accounts = accounts,
                                isRefreshing = isRefreshing,
                                detailId = detailId,
                                onOpenDetail = { detailId = it },
                                onRefresh = refresh,
                                onReconnect = reconnect,
                                onConnect = { openSignIn(it, null) },
                                now = now,
                                tide = tide,
                            )

                            PhoneTab.Accounts -> AccountsScreen(
                                accounts = accounts,
                                onAdd = { openSignIn(it, null) },
                                onReconnect = reconnect,
                                onFeature = { changeAccount { refreshManager.feature(it) } },
                                onHide = { changeAccount { refreshManager.hide(it) } },
                                onSetActive = { changeAccount { refreshManager.setActive(it) } },
                                onRename = {
                                    renaming = it
                                    renameText = it.name
                                },
                                onRemove = { confirmRemove = it },
                            )

                            PhoneTab.Settings -> SettingsScreen(
                                language = language,
                                onLanguageChange = { tag ->
                                    WearSyncRepository(context).publishLanguage(tag)
                                    AppLanguage.set(context, tag)
                                },
                                currentVersion = updater.currentVersion,
                                updateVersion = updateVersion,
                                updateBusy = updateBusy,
                                updateStatus = updateStatus,
                                onCheckUpdate = ::checkUpdate,
                                onInstallUpdate = ::installUpdate,
                                twoAccounts = accounts.count { it.slotted } > 1,
                                tileShowsSevenDay = tileShowsSevenDay,
                                highUsageAlertsEnabled = highUsageAlertsEnabled,
                                paceAlertsEnabled = paceAlertsEnabled,
                                renewalAlertsEnabled = renewalAlertsEnabled,
                                onTileShowsSevenDayChange = { enabled ->
                                    tileShowsSevenDay = enabled
                                    scope.launch(Dispatchers.IO) { refreshManager.updateTileShowsSevenDay(enabled) }
                                },
                                onHighUsageAlertsChange = { enabled ->
                                    if (enabled) onRequestNotificationPermission()
                                    highUsageAlertsEnabled = enabled
                                    scope.launch(Dispatchers.IO) { refreshManager.updateHighUsageAlerts(enabled) }
                                },
                                onPaceAlertsChange = { enabled ->
                                    if (enabled) onRequestNotificationPermission()
                                    paceAlertsEnabled = enabled
                                    scope.launch(Dispatchers.IO) { refreshManager.updatePaceAlerts(enabled) }
                                },
                                onRenewalAlertsChange = { enabled ->
                                    if (enabled) onRequestNotificationPermission()
                                    renewalAlertsEnabled = enabled
                                    scope.launch(Dispatchers.IO) { resetWatcher.setEnabled(enabled) }
                                },
                                renewalOnTime = renewalOnTime,
                                onAllowExactAlarms = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }

            tokenProvider?.let { provider ->
                    TokenSheet(
                        provider = provider,
                        token = token,
                        onTokenChange = { token = it.filterNot(Char::isWhitespace) },
                        busy = tokenBusy,
                        error = tokenStatus,
                        onSubmit = { submitToken() },
                        onDismiss = { tokenProvider = null },
                    )
                }

                confirmRemove?.let { account ->
                    AppSheet(onDismiss = { confirmRemove = null }) {
                        SheetTitle(stringResource(R.string.accounts_disconnect_title, account.name))
                        Text(
                            text = stringResource(account.provider.disconnectBody),
                            style = MaterialTheme.typography.bodyLarge,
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
                                }
                            },
                        )
                    }
                }

                renaming?.let { account ->
                    AppSheet(onDismiss = { renaming = null }) {
                        SheetTitle(stringResource(R.string.accounts_rename_title))
                        AppTextField(
                            value = renameText,
                            onValueChange = { renameText = it.take(MAX_ACCOUNT_NAME) },
                            label = stringResource(R.string.accounts_rename_label),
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

                deviceProvider?.let { provider ->
                    DeviceSheet(
                        provider = provider,
                        code = deviceLogin?.userCode,
                        status = deviceStatus,
                        failed = deviceFailed,
                        onOpen = { openDevicePage() },
                        onRetry = { beginDeviceLogin(provider) },
                        onDismiss = {
                            deviceProvider = null
                            deviceJob?.cancel()
                        },
                    )
                }
        }
    }
}
