package io.github.pendiego.tidemark

import android.content.Context
import android.provider.Settings
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.pendiego.tidemark.data.Account
import io.github.pendiego.tidemark.data.AccountUsage
import io.github.pendiego.tidemark.data.Provider
import io.github.pendiego.tidemark.data.UsageSample
import io.github.pendiego.tidemark.data.usageSample
import io.github.pendiego.tidemark.design.Bg
import io.github.pendiego.tidemark.design.TideMotion
import io.github.pendiego.tidemark.design.TidemarkTheme
import io.github.pendiego.tidemark.design.rememberTideMotion
import io.github.pendiego.tidemark.widget.UsageWidgetProvider
import io.github.pendiego.tidemark.widget.WidgetSize
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// SDK 35 runs on the Java 17 used by CI; SDK 36 needs Java 21.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w411dp-h891dp-xhdpi")
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val now = ZonedDateTime.of(2026, 1, 5, 22, 0, 0, 0, zone).toEpochSecond()

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone(zone))
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "24")
    }

    private fun five(percent: Int, gone: Float = 0.6f) =
        WindowUsage(WindowKind.FiveHour, percent, now + (18_000 * (1f - gone)).toLong())

    private fun week(percent: Int) = WindowUsage(WindowKind.SevenDay, percent, now + 3 * 86_400)

    private fun month(percent: Int) = WindowUsage(WindowKind.Month, percent, now + 11 * 86_400)

    private fun usage(
        provider: Provider,
        windows: List<WindowUsage>,
        signedIn: Boolean = true,
        active: Boolean = true,
    ) = AccountUsage(
        account = Account(provider.id, provider, provider.title),
        slotted = true,
        active = active,
        signedIn = signedIn,
        hasUsage = signedIn,
        windows = if (signedIn) windows else emptyList(),
        planType = "Plus",
        error = "",
        refreshedAt = System.currentTimeMillis(),
    )

    private fun usual() = listOf(
        usage(Provider.Claude, listOf(five(72), week(40))),
        usage(Provider.Codex, listOf(five(34), week(55))),
    )

    private fun samples(windows: List<WindowUsage>): List<UsageSample> =
        (8 * 8 downTo 1).map { step ->
            val at = now - step * 3 * 3_600
            usageSample(
                at,
                windows.map { window ->
                    var reset = window.resetAt
                    while (reset - window.kind.seconds > at) reset -= window.kind.seconds
                    val gone = (at - (reset - window.kind.seconds)).toFloat() / window.kind.seconds
                    val done = if (reset == window.resetAt) {
                        window.percent * gone / ((now - window.startAt).toFloat() / window.length)
                    } else {
                        70f * gone
                    }
                    WindowUsage(window.kind, done.toInt().coerceIn(0, 100), reset)
                },
            )
        }

    @Composable
    private fun Themed(fontScale: Float = 1f, content: @Composable () -> Unit) {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            TidemarkTheme {
                Surface(color = Bg, content = content)
            }
        }
    }

    private fun capture(name: String, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent(content)
        compose.mainClock.advanceTimeBy(3_000)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Composable
    private fun Framed(tab: PhoneTab, content: @Composable (TideMotion) -> Unit) {
        val tide = rememberTideMotion(false, listOf(1))
        AppFrame(
            tab = tab,
            showRefresh = tab == PhoneTab.Usage,
            isRefreshing = false,
            onRefresh = {},
            worstPercent = 72,
            tide = tide,
            onSelect = {},
        ) { content(tide) }
    }

    private fun usageTab(name: String, accounts: List<AccountUsage>, fontScale: Float = 1f) {
        val critical = criticalWindow(accounts, now)
        val history = samples(accounts.first { it.account.id == critical?.account?.id }.windows)
        capture(name) {
            Themed(fontScale) {
                Framed(PhoneTab.Usage) { tide ->
                    OverviewList(
                        accounts = accounts,
                        critical = critical,
                        samples = history,
                        isRefreshing = false,
                        now = now,
                        tide = tide,
                        bounds = { Modifier },
                        scroll = rememberScrollState(),
                        onOpenDetail = {},
                        onRefresh = {},
                        onReconnect = {},
                        onConnect = {},
                    )
                }
            }
        }
    }

    @Test fun usage_light() = usageTab("usage_light", usual())

    @Config(qualifiers = "+night")
    @Test fun usage_dark() = usageTab("usage_dark", usual())

    @Config(qualifiers = "+night")
    @Test fun usage_limits_dark() = usageTab(
        "usage_limits_dark",
        listOf(
            usage(Provider.Claude, listOf(five(95), week(100))),
            usage(Provider.OpenCode, listOf(five(20), week(48), month(91))),
        ),
    )

    @Test fun usage_font130_light() = usageTab("usage_font130_light", usual(), fontScale = 1.3f)

    private fun detail(name: String) {
        val account = usual().first()
        val history = samples(account.windows)
        capture(name) { Themed { Framed(PhoneTab.Usage) { Detail(account, history, now, onBack = {}) } } }
    }

    @Test fun detail_light() = detail("detail_light")

    @Config(qualifiers = "+night")
    @Test fun detail_dark() = detail("detail_dark")

    private fun accountsTab(name: String) {
        val accounts = listOf(
            usage(Provider.Claude, listOf(five(72), week(40))),
            usage(Provider.Codex, emptyList(), signedIn = false),
        )
        capture(name) {
            Themed { Framed(PhoneTab.Accounts) { AccountsScreen(accounts, {}, {}, {}, {}, {}, {}, {}) } }
        }
    }

    @Test fun accounts_light() = accountsTab("accounts_light")

    @Config(qualifiers = "+night")
    @Test fun accounts_dark() = accountsTab("accounts_dark")

    private fun settingsTab(name: String) = capture(name) {
        Themed {
            Framed(PhoneTab.Settings) {
                SettingsScreen(
                    language = "pt-BR",
                    onLanguageChange = {},
                    currentVersion = "0.1.4",
                    updateVersion = null,
                    updateBusy = false,
                    updateStatus = "",
                    onCheckUpdate = {},
                    onInstallUpdate = {},
                    twoAccounts = false,
                    tileShowsSevenDay = true,
                    highUsageAlertsEnabled = true,
                    paceAlertsEnabled = false,
                    renewalAlertsEnabled = true,
                    onTileShowsSevenDayChange = {},
                    onHighUsageAlertsChange = {},
                    onPaceAlertsChange = {},
                    onRenewalAlertsChange = {},
                    renewalOnTime = false,
                    onAllowExactAlarms = {},
                )
            }
        }
    }

    @Test fun settings_light() = settingsTab("settings_light")

    @Config(qualifiers = "+night")
    @Test fun settings_dark() = settingsTab("settings_dark")

    @Test fun onboarding_light() = capture("onboarding_light") {
        Themed { Onboarding(null, false, now, false, {}, {}, {}) }
    }

    private fun widget(name: String, size: WidgetSize, accounts: List<AccountUsage>) = capture(name) {
        val views: RemoteViews = UsageWidgetProvider.buildViews(LocalContext.current, size, accounts, now)
        AndroidView(
            factory = { views.apply(it, FrameLayout(it)) },
            modifier = Modifier.size(size.width.dp, size.height.dp),
        )
    }

    private fun widgetAccounts() = listOf(
        usage(Provider.Claude, listOf(five(93), week(40))),
        usage(Provider.Codex, listOf(five(34), week(55))),
    )

    @Test fun widget_compact() = widget("widget_compact", WidgetSize.Compact, widgetAccounts())

    @Test fun widget_wide() = widget("widget_wide", WidgetSize.Wide, widgetAccounts())

    @Test fun widget_full() = widget("widget_full", WidgetSize.Full, widgetAccounts())

    @Config(qualifiers = "+night")
    @Test fun widget_full_dark() = widget("widget_full_dark", WidgetSize.Full, widgetAccounts())

    private fun fourAccounts() = widgetAccounts() + listOf(
        usage(Provider.OpenCode, listOf(five(20), week(48), month(91))),
        usage(Provider.Copilot, listOf(month(30))),
    )

    @Test fun widget_compact_four() = widget("widget_compact_four", WidgetSize.Compact, fourAccounts())

    @Test fun widget_wide_four() = widget("widget_wide_four", WidgetSize.Wide, fourAccounts())

    @Test fun widget_full_four() = widget("widget_full_four", WidgetSize.Full, fourAccounts())

    @Config(qualifiers = "+night")
    @Test fun widget_full_four_dark() = widget("widget_full_four_dark", WidgetSize.Full, fourAccounts())

    @Test fun widget_wide_three() = widget("widget_wide_three", WidgetSize.Wide, fourAccounts().dropLast(1))
}
