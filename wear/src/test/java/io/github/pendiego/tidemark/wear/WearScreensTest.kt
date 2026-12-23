package io.github.pendiego.tidemark.wear

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.pendiego.tidemark.wear.design.TidemarkWearTheme
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SMALL = "pt-rBR-w192dp-h192dp-round-watch-xhdpi"
private const val LARGE = "pt-rBR-w227dp-h227dp-round-watch-xhdpi"
private const val EN_SMALL = "en-rUS-w192dp-h192dp-round-watch-xhdpi"
private const val EN_LARGE = "en-rUS-w227dp-h227dp-round-watch-xhdpi"
private const val NOW = 1_767_661_200_000L

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = SMALL)
class WearScreensTest {
    @get:Rule val compose = createComposeRule()

    private fun window(kind: String, percent: Int, inSeconds: Long) =
        WearWindow(kind, percent, NOW / 1000 + inSeconds)

    private fun account(
        windows: List<WearWindow>,
        provider: String = "claude",
        label: String = "Claude",
        signedIn: Boolean = true,
        updatedAt: Long = NOW,
    ) = WearAccount(
        id = provider,
        provider = provider,
        label = label,
        active = true,
        slotted = true,
        signedIn = signedIn,
        hasUsage = signedIn && windows.isNotEmpty(),
        windows = windows,
        updatedAt = updatedAt,
    )

    private val two = listOf(window("5h", 72, 5_040), window("7d", 40, 3 * 86_400))
    private val three = two + window("month", 55, 11 * 86_400)
    private val high = listOf(window("5h", 95, 5_040), window("7d", 91, 3 * 86_400))
    private val four = listOf(
        account(listOf(window("5h", 93, 5_040), window("7d", 40, 3 * 86_400)), "claude", "Claude"),
        account(listOf(window("5h", 34, 5_040), window("7d", 55, 3 * 86_400)), "codex", "Codex"),
        account(
            listOf(window("5h", 20, 5_040), window("7d", 48, 3 * 86_400), window("month", 91, 11 * 86_400)),
            "opencode",
            "OpenCode Go",
        ),
        account(listOf(window("month", 30, 11 * 86_400)), "copilot", "Copilot"),
    )
    private val threeProviders = four.dropLast(1)
    private val copilotOnly = listOf(four.last())

    private fun capture(name: String, fontScale: Float = 1f, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale), content = content)
        }
        compose.mainClock.advanceTimeBy(3_000)
        compose.onRoot().captureRoboImage(
            "src/test/screenshots/$name.png",
            RoborazziOptions(recordOptions = RoborazziOptions.RecordOptions(applyDeviceCrop = true)),
        )
    }

    private fun usage(name: String, accounts: List<WearAccount>, fontScale: Float = 1f) =
        capture(name, fontScale) {
            TidemarkWearTheme { WearMainScreen(accounts, NOW, onSettingsClick = {}, timeText = {}) }
        }

    private fun twoWindows(size: Int) = usage("two_$size", listOf(account(two)))
    private fun threeWindows(size: Int) =
        usage("three_$size", listOf(account(three, "opencode", "OpenCode Go")))

    private fun highUsage(size: Int) = usage("high_$size", listOf(account(high)))
    private fun stale(size: Int) = usage(
        "stale_$size",
        listOf(account(two, updatedAt = NOW - 3_600_000), account(two, "codex", "Codex")),
    )

    private fun disconnected(size: Int) =
        usage("disconnected_$size", listOf(account(emptyList(), "codex", "Codex", signedIn = false)))

    private fun settings(size: Int) = capture("settings_$size") {
        WearSettingsScreen(
            preferences = WearPreferences(tileShowsSevenDay = true, highUsageAlertsEnabled = false),
            syncStatus = "Sincronizado",
            onTileShowsSevenDayChange = {},
            onHighUsageAlertsChange = {},
            timeText = {},
        )
    }

    @Test fun two_192() = twoWindows(192)
    @Test fun three_192() = threeWindows(192)
    @Test fun high_192() = highUsage(192)
    @Test fun stale_192() = stale(192)
    @Test fun disconnected_192() = disconnected(192)
    @Test fun settings_192() = settings(192)
    @Test fun two_192_font124() = usage("two_192_font124", listOf(account(two)), 1.24f)
    @Test fun three_192_font124() =
        usage("three_192_font124", listOf(account(three, "opencode", "OpenCode Go")), 1.24f)

    @Test fun overview_four_192() = usage("overview_four_192", four)
    @Test fun overview_three_192() = usage("overview_three_192", threeProviders)
    @Test fun overview_four_192_font124() = usage("overview_four_192_font124", four, 1.24f)
    @Test fun copilot_192() = usage("copilot_192", copilotOnly)
    @Test fun empty_192() = usage("empty_192", emptyList())
    @Config(qualifiers = LARGE) @Test fun overview_four_227() = usage("overview_four_227", four)

    @Test fun initialAccountOpensThatPage() {
        compose.setContent {
            TidemarkWearTheme {
                WearMainScreen(four, NOW, onSettingsClick = {}, initialAccountId = "copilot", timeText = {})
            }
        }
        compose.onNodeWithText("Copilot").assertIsDisplayed()
    }

    @Config(qualifiers = LARGE) @Test fun two_227() = twoWindows(227)
    @Config(qualifiers = LARGE) @Test fun three_227() = threeWindows(227)
    @Config(qualifiers = LARGE) @Test fun high_227() = highUsage(227)
    @Config(qualifiers = LARGE) @Test fun stale_227() = stale(227)
    @Config(qualifiers = LARGE) @Test fun disconnected_227() = disconnected(227)
    @Config(qualifiers = LARGE) @Test fun settings_227() = settings(227)

    private val longest = account(
        listOf(window("5h", 20, 17_940), window("7d", 48, 6 * 86_400 + 82_800), window("month", 91, 10 * 86_400 + 82_800)),
        "opencode",
        "OpenCode Go",
    )

    private fun longest(name: String, fontScale: Float = 1f, highlights: Map<String, String> = emptyMap()) =
        capture(name, fontScale) {
            TidemarkWearTheme {
                WearMainScreen(listOf(longest) + copilotOnly, NOW, onSettingsClick = {}, highlights = highlights, timeText = {})
            }
        }

    @Test fun month_192() = longest("month_192")
    @Test fun month_192_font124() = longest("month_192_font124", 1.24f)
    @Test fun week_192_font124() = longest("week_192_font124", 1.24f, mapOf("opencode" to "7d"))
    @Config(qualifiers = EN_SMALL) @Test fun month_en_192_font124() = longest("month_en_192_font124", 1.24f)
    @Config(qualifiers = LARGE) @Test fun month_227() = longest("month_227")
    @Config(qualifiers = LARGE) @Test fun month_227_font124() = longest("month_227_font124", 1.24f)
    @Config(qualifiers = EN_LARGE) @Test fun month_en_227_font124() = longest("month_en_227_font124", 1.24f)

    private fun show(
        accounts: List<WearAccount>,
        fontScale: Float = 1f,
        highlights: Map<String, String> = emptyMap(),
        onHighlight: (String, String) -> Unit = { _, _ -> },
    ) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            TidemarkWearTheme {
                WearMainScreen(
                    accounts,
                    NOW,
                    onSettingsClick = {},
                    highlights = highlights,
                    onHighlight = onHighlight,
                    timeText = {},
                )
            }
        }
    }

    private fun assertText(tag: String, text: String) = compose.onNodeWithTag(tag).assertTextEquals(text)

    @Test fun windowAtTheLimitIsHighlightedByDefault() {
        show(listOf(longest))
        assertText("percent", "91%")
        assertText("caption", "Mês · 10d 23h")
        compose.onNodeWithTag("chip-month").assertIsSelected()
    }

    @Test fun choosingAWindowDrivesThePercentAndCountdown() {
        val saved = mutableListOf<Pair<String, String>>()
        show(listOf(longest), onHighlight = { id, kind -> saved += id to kind })
        compose.onNodeWithTag("chip-7d").performClick()
        assertText("percent", "48%")
        assertText("caption", "7 dias · 6d 23h")
        compose.onNodeWithTag("chip-7d").assertIsSelected()
        assertEquals(listOf("opencode" to "7d"), saved)
    }

    @Test fun savedChoiceIsApplied() {
        show(listOf(longest), highlights = mapOf("opencode" to "5h"))
        assertText("percent", "20%")
    }

    @Test fun savedChoiceForAMissingWindowFallsBack() {
        show(listOf(account(two)), highlights = mapOf("claude" to "month"))
        assertText("percent", "72%")
        compose.onNodeWithTag("chip-month").assertDoesNotExist()
    }

    @Test fun oneWindowHasNoSelector() {
        show(copilotOnly)
        compose.onNodeWithTag("chip-month").assertDoesNotExist()
    }

    private fun assertContentClearsRingsAndDots(fontScale: Float) {
        show(listOf(longest) + copilotOnly, fontScale)
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val dp = screen.width / RuntimeEnvironment.getApplication().resources.configuration.screenWidthDp
        val ringsDepthDp = 2 + 7 + 4 + 4 + 2 * 2
        val radius = screen.width / 2 - ringsDepthDp * dp
        val dotsTop = compose.onNodeWithTag("page-dots").fetchSemanticsNode().boundsInRoot.top
        listOf("name", "percent", "caption", "chip-5h", "chip-7d", "chip-month").forEach { tag ->
            val box = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertTrue("$tag reaches the dots: ${box.bottom} > $dotsTop", box.bottom <= dotsTop)
            val cornerRadius = if (tag.startsWith("chip")) box.height / 2 else 0f
            val x = maxOf(screen.center.x - (box.left + cornerRadius), (box.right - cornerRadius) - screen.center.x)
            val nameLineSlack = if (tag == "name") 3 * dp else 0f
            val y = maxOf(screen.center.y - (box.top + nameLineSlack + cornerRadius), (box.bottom - cornerRadius) - screen.center.y)
            val reach = hypot(x, y) + cornerRadius
            assertTrue("$tag touches the ring: $reach >= $radius", reach < radius)
        }
        listOf("name", "caption").forEach(::assertWhole)
    }

    private fun assertWhole(tag: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag(tag, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertFalse("$tag is cut", layouts.single().isLineEllipsized(0))
    }

    @Test fun nothingCollidesAt192() = assertContentClearsRingsAndDots(1f)
    @Test fun nothingCollidesAt192LargeFont() = assertContentClearsRingsAndDots(1.24f)
    @Config(qualifiers = EN_SMALL) @Test fun nothingCollidesAt192LargeFontEnglish() = assertContentClearsRingsAndDots(1.24f)
    @Config(qualifiers = LARGE) @Test fun nothingCollidesAt227() = assertContentClearsRingsAndDots(1f)
    @Config(qualifiers = LARGE) @Test fun nothingCollidesAt227LargeFont() = assertContentClearsRingsAndDots(1.24f)
    @Config(qualifiers = EN_LARGE) @Test fun nothingCollidesAt227LargeFontEnglish() = assertContentClearsRingsAndDots(1.24f)
}
