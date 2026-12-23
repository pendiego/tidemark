package io.github.pendiego.tidemark.wear

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import io.github.pendiego.tidemark.wear.design.ControlBorder
import io.github.pendiego.tidemark.wear.design.DangerInk
import io.github.pendiego.tidemark.wear.design.Ink
import io.github.pendiego.tidemark.wear.design.Ink2
import io.github.pendiego.tidemark.wear.design.NumberUnitCompactSpan
import io.github.pendiego.tidemark.wear.design.NumberUnitSpan
import io.github.pendiego.tidemark.wear.design.SurfaceWarm
import io.github.pendiego.tidemark.wear.design.TidemarkWearTheme
import io.github.pendiego.tidemark.wear.design.WearBg
import io.github.pendiego.tidemark.wear.design.WearType
import io.github.pendiego.tidemark.wear.design.windowColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class WearMainActivity : ComponentActivity() {
    private lateinit var store: WearSnapshotStore
    private var accounts by mutableStateOf<List<WearAccount>?>(null)
    private var now by mutableLongStateOf(System.currentTimeMillis())

    // Kept as a field: SharedPreferences holds change listeners weakly.
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> reload() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = WearSnapshotStore(this)
        reload()
        // Renewal alerts are posted by the watch app itself (see WearRenewalNotifier).
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 91)
        }
        // Countdowns and the stale hint are derived from `now`; advance it on each wall-clock minute
        // while visible. Local only: no network, no phone sync.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(MINUTE_MS - System.currentTimeMillis() % MINUTE_MS)
                    now = System.currentTimeMillis()
                }
            }
        }
        setContent {
            TidemarkWearTheme {
                val current = accounts
                if (current != null) {
                    WearMainScreen(
                        accounts = current,
                        nowMs = now,
                        onSettingsClick = {
                            startActivity(Intent(this, WearSettingsActivity::class.java))
                        },
                        initialAccountId = intent.getStringExtra(EXTRA_ACCOUNT),
                        highlights = store.highlights(),
                        onHighlight = store::saveHighlight,
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Event-driven while visible: new data from the phone redraws the screen without polling.
        store.registerListener(prefsListener)
        reload()
        // The Data Layer keeps the phone's last items on the watch; read them locally (no Bluetooth
        // round trip) so data that arrived before the listener could receive it still shows up.
        Wearable.getDataClient(this)
            .getDataItems(Uri.parse("wear://*${WearSnapshotStore.PATH_ACCOUNTS}"))
            .addOnSuccessListener { items ->
                UsageComplicationService.updateIfChanged(this, store) {
                    items.forEach { store.save(DataMapItem.fromDataItem(it).dataMap) }
                }
                items.release()
            }
        // The language choice may have landed while the app was closed; applying it recreates the activity.
        Wearable.getDataClient(this)
            .getDataItems(Uri.parse("wear://*${WearLanguage.PATH_APP_LANGUAGE}"))
            .addOnSuccessListener { items ->
                items.forEach { item ->
                    if (WearLanguage.apply(this, DataMapItem.fromDataItem(item).dataMap)) WearLanguage.refreshSurfaces(this)
                }
                items.release()
            }
        // Only bother the phone when there is nothing fresh to show.
        val current = accounts.orEmpty()
        if (current.isEmpty() || current.any { it.signedIn && it.isStale(now) }) WearSnapshotRequester(this).request()
    }

    override fun onStop() {
        store.unregisterListener(prefsListener)
        super.onStop()
    }

    private fun reload() {
        now = System.currentTimeMillis()
        accounts = store.readAccounts()
    }

    internal companion object {
        const val MINUTE_MS = 60_000L
        const val EXTRA_ACCOUNT = "account"

        fun openIntent(context: Context, accountId: String?): PendingIntent = PendingIntent.getActivity(
            context,
            accountId?.hashCode() ?: 0,
            Intent(context, WearMainActivity::class.java)
                .putExtra(EXTRA_ACCOUNT, accountId)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

@Composable
internal fun WearMainScreen(
    accounts: List<WearAccount>,
    nowMs: Long,
    onSettingsClick: () -> Unit,
    initialAccountId: String? = null,
    highlights: Map<String, String> = emptyMap(),
    onHighlight: (accountId: String, kind: String) -> Unit = { _, _ -> },
    timeText: @Composable () -> Unit = { TimeText() },
) {
    // Held here, not in the page: the pager drops pages that scroll away.
    val picks = remember { highlights.toList().toMutableStateMap() }
    val slots = accounts.slots()
    val overview = slots.size > 2
    val offset = if (overview) 1 else 0
    val pageCount = (accounts.size + offset).coerceAtLeast(1)
    val initialPage = initialAccountId
        ?.let { id -> accounts.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.plus(offset) }
        ?: 0
    val pagerState = rememberPagerState(initialPage = initialPage) { pageCount }
    val scope = rememberCoroutineScope()
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val small = screenWidthDp < 225
    val side = if (small) 32.dp else 40.dp
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WearBg),
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val isOverview = overview && page == 0
            val account = if (isOverview) null else accounts.getOrNull(page - offset)
            Box(modifier = Modifier.fillMaxSize()) {
                if (isOverview) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        UsageOverview(slots) { target ->
                            val targetPage = accounts.indexOf(target) + offset
                            scope.launch { pagerState.animateScrollToPage(targetPage) }
                        }
                    }
                } else {
                    val windows = account?.takeIf { it.hasUsage }?.windows.orEmpty()
                    val selected = windows.firstOrNull { it.kind == picks[account?.id] }
                        ?: windows.takeIf { it.isNotEmpty() }?.headline()
                    val compact = small && windows.size > 1
                    if (selected != null) {
                        UsageRings(windows = windows, selected = selected)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = side, top = if (compact) 51.dp else if (small) 56.dp else 60.dp, end = side),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        val brandDrawable = account?.let { brandRes(it.provider) }
                        val tintBrand = account != null && account.provider != "claude"
                        when {
                            account == null -> UnconnectedContent(
                                name = stringResource(R.string.app_name),
                                brandRes = null,
                                tintBrand = false,
                                title = stringResource(R.string.wear_connect_phone),
                                body = stringResource(R.string.wear_configure_account),
                            )
                            selected != null -> UsageContent(
                                name = account.label,
                                brandRes = brandDrawable!!,
                                tintBrand = tintBrand,
                                windows = windows,
                                selected = selected,
                                onSelect = { kind ->
                                    picks[account.id] = kind
                                    onHighlight(account.id, kind)
                                },
                                nowMs = nowMs,
                                stale = account.isStale(nowMs),
                                small = small,
                                compact = compact,
                            )
                            account.signedIn -> UnconnectedContent(
                                name = account.label,
                                brandRes = brandDrawable,
                                tintBrand = tintBrand,
                                title = stringResource(R.string.wear_waiting_data),
                                body = null,
                            )
                            else -> UnconnectedContent(
                                name = account.label,
                                brandRes = brandDrawable,
                                tintBrand = tintBrand,
                                title = stringResource(R.string.wear_connect_phone),
                                body = stringResource(R.string.wear_configure_account),
                            )
                        }
                    }
                    // Clears TimeText.
                    SettingsButton(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = if (compact) 12.dp else 16.dp),
                        onClick = onSettingsClick,
                    )
                }
                if (pageCount > 1) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (isOverview) 14.dp else 24.dp),
                    ) {
                        PageDots(count = pageCount, current = page)
                    }
                }
            }
        }
        timeText()
    }
}

@Composable
private fun UsageContent(
    name: String,
    brandRes: Int,
    tintBrand: Boolean,
    windows: List<WearWindow>,
    selected: WearWindow,
    onSelect: (kind: String) -> Unit,
    nowMs: Long,
    stale: Boolean,
    small: Boolean,
    compact: Boolean,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ProviderRow(name = name, brandRes = brandRes, tintBrand = tintBrand, compact = compact)
        Text(
            text = percentText(selected.percent, if (compact) NumberUnitCompactSpan else NumberUnitSpan),
            modifier = Modifier.testTag("percent"),
            color = windowColor(selected.kind, selected.percent),
            style = if (compact) WearType.NumberCompact else WearType.Number,
            maxLines = 1,
        )
        Text(
            text = context.windowCaption(selected, stale, nowMs),
            modifier = Modifier.padding(top = if (compact) 0.dp else 4.dp).testTag("caption"),
            color = Ink2,
            style = WearType.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (windows.size > 1) {
            Row(
                modifier = Modifier.padding(top = if (small) 0.dp else 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                windows.forEach { window ->
                    WindowChip(
                        window = window,
                        selected = window.kind == selected.kind,
                        height = if (small) 25.dp else 34.dp,
                        onClick = { onSelect(window.kind) },
                    )
                }
            }
        }
    }
}

@Composable
private fun WindowChip(window: WearWindow, selected: Boolean, height: Dp, onClick: () -> Unit) {
    val context = LocalContext.current
    val high = window.percent >= HIGH_USAGE_PERCENT
    val description = context.usageDescription(context.getString(windowLabel(window.kind)), window.percent)
    Box(
        modifier = Modifier
            .testTag("chip-${window.kind}")
            .height(height)
            .widthIn(min = 32.dp)
            .clip(CircleShape)
            .background(if (!selected) SurfaceWarm else if (high) DangerInk else Ink)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = context.windowShortLabel(window.kind),
            color = if (selected) WearBg else if (high) DangerInk else Ink,
            style = WearType.Caption,
            maxLines = 1,
        )
    }
}

@Composable
private fun UnconnectedContent(
    name: String,
    brandRes: Int?,
    tintBrand: Boolean,
    title: String,
    body: String?,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ProviderRow(name = name, brandRes = brandRes, tintBrand = tintBrand)
        Text(
            text = title,
            modifier = Modifier.padding(top = 6.dp),
            color = Ink,
            style = WearType.Body,
            textAlign = TextAlign.Center,
        )
        if (body != null) {
            Text(
                text = body,
                modifier = Modifier.padding(top = 4.dp),
                color = Ink2,
                style = WearType.Caption,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ProviderRow(name: String, brandRes: Int?, tintBrand: Boolean, compact: Boolean = false) {
    val ink = Ink
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (brandRes != null) {
            Image(
                painter = painterResource(brandRes),
                contentDescription = null,
                modifier = Modifier.size(if (compact) 16.dp else 20.dp),
                colorFilter = if (tintBrand) ColorFilter.tint(ink) else null,
            )
            Spacer(modifier = Modifier.width(if (compact) 4.dp else 6.dp))
        }
        Text(
            text = name,
            modifier = Modifier.weight(1f, fill = false).testTag("name"),
            color = ink,
            style = if (compact) WearType.TitleCompact else WearType.Title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun percentText(percent: Int, unit: SpanStyle): AnnotatedString = buildAnnotatedString {
    append(percent.toString())
    withStyle(unit) {
        append("%")
    }
}

@Composable
private fun UsageRings(windows: List<WearWindow>, selected: WearWindow) {
    val track = SurfaceWarm
    val colors = windows.map { windowColor(it.kind, it.percent) }
    Canvas(modifier = Modifier.fillMaxSize()) {
        var edge = 2.dp.toPx()
        windows.forEachIndexed { index, window ->
            val stroke = when {
                windows.size == 1 -> 8.dp
                window.kind == selected.kind -> 7.dp
                else -> 4.dp
            }.toPx()
            val inset = edge + stroke / 2
            drawUsageArc(track, 1f, inset, stroke)
            drawUsageArc(colors[index], window.percent / 100f, inset, stroke)
            edge += stroke + 2.dp.toPx()
        }
    }
}

private fun DrawScope.drawUsageArc(color: Color, fraction: Float, inset: Float, stroke: Float) {
    val sweep = ARC_SWEEP * fraction.coerceIn(0f, 1f)
    // A zero sweep would still paint the round cap.
    if (sweep <= 0f) return
    val diameter = size.minDimension - inset * 2
    drawArc(
        color = color,
        startAngle = ARC_START,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2),
        size = Size(diameter, diameter),
        style = Stroke(width = stroke, cap = StrokeCap.Round),
    )
}

// Rings leave a gap centred at 12 o'clock so TimeText stays readable.
private const val ARC_SWEEP = 290f
private const val ARC_START = 270f + (360f - ARC_SWEEP) / 2

@Composable
private fun SettingsButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ink = Ink
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClickLabel = stringResource(R.string.wear_settings_click_label), onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val stroke = 1.5.dp.toPx()
            val knob = 2.4.dp.toPx()
            val edge = 1.dp.toPx()
            // Two sliders: track plus knob, the usual settings glyph.
            listOf(0.32f to 0.38f, 0.68f to 0.62f).forEach { (row, knobX) ->
                val y = size.height * row
                drawLine(
                    color = ink,
                    start = Offset(edge, y),
                    end = Offset(size.width - edge, y),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawCircle(color = ink, radius = knob, center = Offset(size.width * knobX, y))
            }
        }
    }
}

@Composable
private fun PageDots(count: Int, current: Int) {
    if (count < 2) return
    val ink = Ink
    val border = ControlBorder
    Row(
        modifier = Modifier.testTag("page-dots"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val selected = index == current
            Box(modifier = Modifier.size(8.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(if (selected) 7.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (selected) ink else Color.Transparent)
                        .border(1.dp, if (selected) ink else border, CircleShape),
                )
            }
        }
    }
}
