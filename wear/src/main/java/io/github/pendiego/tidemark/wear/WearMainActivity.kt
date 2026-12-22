package io.github.pendiego.tidemark.wear

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.SharedPreferences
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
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

    private companion object {
        const val MINUTE_MS = 60_000L
    }
}

@Composable
private fun WearMainScreen(
    accounts: List<WearAccount>,
    nowMs: Long,
    onSettingsClick: () -> Unit,
) {
    // One page per account; an empty list keeps the "connect the phone" page.
    val pageCount = accounts.size.coerceAtLeast(1)
    val pagerState = rememberPagerState { pageCount }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WearInk),
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val account = accounts.getOrNull(page)
            Box(modifier = Modifier.fillMaxSize()) {
                if (account != null && account.hasUsage) {
                    UsageRings(percentages = account.windows.map { it.percent })
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 40.dp, top = 62.dp, end = 40.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val provider = account?.provider
                    val brandDrawable = brandRes(provider.orEmpty())
                    val tintBrand = provider != null && provider != "claude"
                    when {
                        account == null -> UnconnectedContent(
                            name = "Claude",
                            brandRes = brandDrawable,
                            tintBrand = false,
                            title = stringResource(R.string.wear_connect_phone),
                            body = stringResource(R.string.wear_configure_account),
                        )
                        account.hasUsage -> UsageContent(
                            name = account.label,
                            brandRes = brandDrawable,
                            tintBrand = tintBrand,
                            windows = account.windows,
                            nowMs = nowMs,
                            stale = account.isStale(nowMs),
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
                        .padding(top = 22.dp),
                    onClick = onSettingsClick,
                )
                if (pageCount > 1) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp),
                    ) {
                        PageDots(count = pageCount, current = page)
                    }
                }
            }
        }
        TimeText()
    }
}

@Composable
private fun UsageContent(
    name: String,
    brandRes: Int,
    tintBrand: Boolean,
    windows: List<WearWindow>,
    nowMs: Long,
    stale: Boolean,
) {
    val first = windows.firstOrNull()
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ProviderRow(name = name, brandRes = brandRes, tintBrand = tintBrand)
        if (first != null) {
            Text(
                text = percentText(first.percent),
                modifier = Modifier.padding(top = 1.dp),
                color = WearAccent,
                style = NumberStyle.copy(fontSize = 36.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
            )
            resetLine(countdownLabel(first.resetAt, "--", nowMs))?.let {
                Text(
                    text = "${windowShortLabel(first.kind)} · $it",
                    color = WearSecondaryText,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
            windows.drop(1).forEach { window ->
                Row(
                    modifier = Modifier.padding(top = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(windowLabel(window.kind)),
                        color = WearSecondaryText,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                    Text(
                        text = "${window.percent}%",
                        color = WearSurface,
                        style = NumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                        maxLines = 1,
                    )
                }
                if (windows.size == 2) {
                    resetLine(countdownLabel(window.resetAt, "--", nowMs))?.let {
                        Text(
                            text = it,
                            color = WearSecondaryText,
                            fontSize = 10.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (stale) {
            Text(
                text = stringResource(R.string.wear_stale),
                modifier = Modifier.padding(top = 2.dp),
                color = WearSurface,
                fontSize = 9.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun UnconnectedContent(
    name: String,
    brandRes: Int,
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
            color = WearSurface,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
        if (body != null) {
            Text(
                text = body,
                color = WearSecondaryText,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ProviderRow(name: String, brandRes: Int, tintBrand: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(brandRes),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            colorFilter = if (tintBrand) ColorFilter.tint(WearSurface) else null,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = name,
            color = WearSurface,
            fontFamily = FontFamily.Serif,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun percentText(percent: Int): AnnotatedString = buildAnnotatedString {
    append(percent.toString())
    withStyle(SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.Normal)) { append("%") }
}

@Composable
private fun windowShortLabel(kind: String): String = when (kind) {
    "month" -> stringResource(R.string.window_month)
    "7d" -> "7d"
    else -> "5h"
}

/** "Renova em 2h 18min"; null while the phone has not reported a reset time. */
@Composable
private fun resetLine(countdown: String): String? = when (countdown) {
    "--" -> null
    RESET_AWAITING -> stringResource(R.string.renewal_awaiting)
    else -> stringResource(R.string.renewal_in, countdown)
}

// The big number must not jitter while the countdown ticks.
private val NumberStyle = TextStyle(fontFeatureSettings = "tnum")

@Composable
private fun UsageRings(percentages: List<Int>) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val edge = 3.dp.toPx()
        val outerStroke = 8.dp.toPx()
        val innerStroke = 5.dp.toPx()
        val outerInset = edge + outerStroke / 2
        val innerInset = edge + outerStroke + 4.dp.toPx() + innerStroke / 2
        percentages.getOrNull(0)?.let { percent ->
            drawUsageArc(WearTrack, 1f, outerInset, outerStroke)
            drawUsageArc(WearAccent, percent / 100f, outerInset, outerStroke)
        }
        percentages.getOrNull(1)?.let { percent ->
            drawUsageArc(WearTrack, 1f, innerInset, innerStroke)
            drawUsageArc(WearSurface, percent / 100f, innerInset, innerStroke)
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
    Box(
        modifier = modifier
            .size(36.dp)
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
                    color = WearSurface,
                    start = Offset(edge, y),
                    end = Offset(size.width - edge, y),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawCircle(color = WearSurface, radius = knob, center = Offset(size.width * knobX, y))
            }
        }
    }
}

@Composable
private fun PageDots(count: Int, current: Int) {
    if (count < 2) return
    Row(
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
                        .background(if (selected) WearSurface else Color.Transparent)
                        .border(1.dp, if (selected) WearSurface else WearMeta, CircleShape),
                )
            }
        }
    }
}
