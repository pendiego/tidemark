package io.github.pendiego.tidemark

import android.content.Context
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.pendiego.tidemark.data.Account
import io.github.pendiego.tidemark.data.AccountUsage
import io.github.pendiego.tidemark.data.DaySpend
import io.github.pendiego.tidemark.data.HIGH_USAGE_PERCENT
import io.github.pendiego.tidemark.data.Provider
import io.github.pendiego.tidemark.data.UsageHistory
import io.github.pendiego.tidemark.data.UsageSample
import io.github.pendiego.tidemark.data.dailySpend
import io.github.pendiego.tidemark.data.windowCurve
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

@Composable
internal fun UsageScreen(
    accounts: List<AccountUsage>,
    isRefreshing: Boolean,
    detailId: String?,
    onOpenDetail: (String?) -> Unit,
    onRefresh: () -> Unit,
    onReconnect: (Account) -> Unit,
    onConnect: (Provider) -> Unit,
) {
    val now by produceState(Instant.now().epochSecond) {
        while (true) {
            value = Instant.now().epochSecond
            delay(30_000)
        }
    }
    // Only an account with numbers has a detail; anything else falls back to the list.
    val detail = accounts.firstOrNull { it.account.id == detailId && it.signedIn && it.hasUsage }
    LaunchedEffect(detailId, detail == null) {
        if (detailId != null && detail == null) onOpenDetail(null)
    }
    BackHandler(enabled = detail != null) { onOpenDetail(null) }
    // Hoisted so the list keeps its position while a detail is open.
    val listScroll = rememberScrollState()

    Crossfade(targetState = detail?.account?.id, animationSpec = tween(200), label = "usage") { id ->
        val shown = accounts.firstOrNull { it.account.id == id }
        when {
            id == null -> OverviewList(accounts, isRefreshing, now, listScroll, onOpenDetail, onRefresh, onReconnect, onConnect)
            shown != null -> Detail(shown, isRefreshing, now, onBack = { onOpenDetail(null) })
        }
    }
}

@Composable
private fun ScreenColumn(scroll: ScrollState, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().verticalScroll(scroll),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OverviewList(
    accounts: List<AccountUsage>,
    isRefreshing: Boolean,
    now: Long,
    scroll: ScrollState,
    onOpenDetail: (String?) -> Unit,
    onRefresh: () -> Unit,
    onReconnect: (Account) -> Unit,
    onConnect: (Provider) -> Unit,
) {
    if (accounts.isEmpty()) {
        ScreenColumn(scroll) { FirstUse(onConnect) }
        return
    }
    PullToRefreshBox(isRefreshing = isRefreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        ScreenColumn(scroll) {
            val result = overview(accounts, now)
            val name = result.account?.label.orEmpty()
            Column(
                modifier = Modifier.padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = when {
                        accounts.none { it.hasUsage } -> stringResource(R.string.widget_waiting_data)
                        result.level == UsageLevel.Exhausted -> stringResource(R.string.overview_exhausted, name)
                        result.level == UsageLevel.RunsOut -> stringResource(R.string.overview_runs_out, name)
                        result.level == UsageLevel.High -> stringResource(R.string.overview_high, name)
                        else -> stringResource(R.string.status_within_limits)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (result.level == UsageLevel.Exhausted) DangerInk else Ink,
                )
                val refreshedAt = accounts.maxOf { it.refreshedAt }
                if (refreshedAt > 0L) {
                    Text(freshnessLabel(refreshedAt), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                }
            }
            accounts.forEach { usage ->
                AccountCard(usage, now, onOpen = { onOpenDetail(usage.account.id) }, onReconnect = { onReconnect(usage.account) })
            }
            if (accounts.any { it.signedIn && it.hasUsage }) {
                Text(stringResource(R.string.tank_legend), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
            }
            Provider.entries.filter { provider -> accounts.none { it.account.provider == provider } }.forEach { provider ->
                TextAction(
                    text = stringResource(
                        if (provider == Provider.Claude) R.string.accounts_connect_claude else R.string.accounts_connect_codex,
                    ),
                    onClick = { onConnect(provider) },
                )
            }
        }
    }
}

@Composable
private fun AccountCard(usage: AccountUsage, now: Long, onOpen: () -> Unit, onReconnect: () -> Unit) {
    val opens = usage.signedIn && usage.hasUsage
    val modifier = if (opens) {
        Modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onOpen)
    } else {
        Modifier
    }
    PaperCard(modifier) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandIcon(usage.account.provider.icon)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = usage.account.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink,
                )
                if (opens) Icon(AppIcons.Arrow, contentDescription = null, tint = MutedInk, modifier = Modifier.size(16.dp))
            }
            when {
                !usage.signedIn -> {
                    Text(stringResource(R.string.accounts_disconnected), style = MaterialTheme.typography.bodyLarge, color = MutedInk)
                    SecondaryButton(stringResource(R.string.accounts_reconnect), onReconnect)
                }

                !usage.hasUsage -> if (usage.error.isBlank()) {
                    Text(stringResource(R.string.widget_waiting_data), style = MaterialTheme.typography.bodyLarge, color = MutedInk)
                } else {
                    ErrorText(usage.error)
                }

                else -> {
                    Windows(usage, now)
                    usage.windows
                        .mapNotNull { window -> (window.pace(now) as? Pace.RunsOut)?.let { window to it.at } }
                        .minByOrNull { it.second }
                        ?.let { (window, at) ->
                            Text(
                                text = stringResource(
                                    R.string.pace_runs_out_window,
                                    stringResource(window.kind.label),
                                    atLabel(LocalContext.current, at, now),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = DangerInk,
                            )
                        }
                    if (usage.error.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ErrorText(usage.error)
                            if (usage.refreshedAt > 0L) {
                                Text(freshnessLabel(usage.refreshedAt), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorText(error: String) {
    Text(
        text = error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
        color = DangerInk,
    )
}

@Composable
private fun Windows(usage: AccountUsage, now: Long) {
    if (LocalDensity.current.fontScale >= 1.3f) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            usage.windows.forEach { WindowColumn(it, now, Modifier.fillMaxWidth()) }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            usage.windows.forEach { WindowColumn(it, now, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun WindowColumn(window: WindowUsage, now: Long, modifier: Modifier) {
    val context = LocalContext.current
    val label = stringResource(window.kind.label)
    val elapsed = window.elapsed(now)
    val renewal = renewal(window.resetAt, now)
    val resets = when (renewal) {
        Renewal.Unknown -> stringResource(R.string.renewal_unknown)
        Renewal.Awaiting -> stringResource(R.string.renewal_awaiting)
        is Renewal.In -> stringResource(
            if (isToday(window.resetAt, now)) R.string.resets_today else R.string.resets_later,
            clockLabel(context, window.resetAt, now),
        )
    }
    val summary = if (elapsed != null) {
        stringResource(R.string.window_description, label, window.percent, (elapsed * 100).toInt())
    } else {
        "$label: ${window.percent}% ${stringResource(R.string.usage_used)}"
    }
    val description = "$summary, $resets"
    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(modifier = Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TideTank(window, elapsed)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                Text("${window.percent}%", style = MaterialTheme.typography.headlineSmall, color = Ink)
                Text(stringResource(R.string.usage_used), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
            }
        }
        Text(resets, style = MaterialTheme.typography.labelLarge, color = Ink2)
        if (renewal is Renewal.In) {
            Text(
                stringResource(R.string.resets_in, renewal.remaining),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
            )
        }
    }
}

@Composable
private fun windowColor(window: WindowUsage): Color = when {
    window.percent >= HIGH_USAGE_PERCENT -> DangerInk
    window.kind == WindowKind.FiveHour -> Accent
    else -> Ink2
}

/** Water level = used; the straight line = how much of the window has passed. */
@Composable
private fun TideTank(window: WindowUsage, elapsed: Float?) {
    val level by animateFloatAsState(window.percent.coerceIn(0, 100) / 100f, tween(300), label = "level")
    val track = SurfaceWarm
    val water = windowColor(window)
    val mark = Ink
    val gap = SurfaceCream
    Canvas(Modifier.size(width = 40.dp, height = 72.dp)) {
        clipPath(roundedPath(8.dp.toPx())) {
            drawRect(track)
            if (level >= 1f) {
                drawRect(water)
            } else if (level > 0f) {
                val top = size.height - maxOf(level * size.height, 4.dp.toPx())
                val half = 10.dp.toPx()
                // A quadratic control point at twice the amplitude gives a 2 dp wave.
                val control = 4.dp.toPx()
                val wave = Path().apply {
                    moveTo(0f, top)
                    var x = 0f
                    var direction = -1f
                    while (x < size.width) {
                        relativeQuadraticTo(half / 2, control * direction, half, 0f)
                        x += half
                        direction = -direction
                    }
                    lineTo(x, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(wave, water)
            }
        }
        if (elapsed != null) {
            val y = size.height * (1f - elapsed)
            val from = Offset(-4.dp.toPx(), y)
            val to = Offset(size.width + 4.dp.toPx(), y)
            drawLine(gap, from, to, strokeWidth = 6.dp.toPx())
            drawLine(mark, from, to, strokeWidth = 2.dp.toPx())
        }
    }
}

private fun DrawScope.roundedPath(radius: Float) = Path().apply {
    addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
}

@Composable
private fun Detail(usage: AccountUsage, isRefreshing: Boolean, now: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val id = usage.account.id
    var kind by rememberSaveable(id) { mutableStateOf(WindowKind.FiveHour) }
    // Re-read when a refresh ends too: the sample is written after the usage prefs change.
    val samples by produceState(emptyList<UsageSample>(), usage, isRefreshing) {
        value = withContext(Dispatchers.IO) { UsageHistory(context, id).read() }
    }
    val window = usage.windows.first { it.kind == kind }
    val pace = window.pace(now)
    val prediction = when (pace) {
        is Pace.RunsOut -> stringResource(R.string.pace_runs_out, atLabel(context, pace.at, now))
        Pace.Lasts -> stringResource(R.string.pace_lasts)
        Pace.Unknown -> stringResource(R.string.pace_unknown)
        Pace.Exhausted -> stringResource(R.string.status_limit_reached)
    }
    val back = stringResource(R.string.action_back)

    ScreenColumn(rememberScrollState()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(AppIcons.Back, contentDescription = back, tint = Ink)
            }
            Spacer(Modifier.width(8.dp))
            Text(usage.account.name, style = MaterialTheme.typography.titleLarge, color = Ink)
        }
        SegmentedSwitch(
            options = WindowKind.entries.map { it to stringResource(it.label) },
            selected = kind,
            onSelect = { kind = it },
        )
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${window.percent}%",
                    modifier = Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.displayMedium,
                    color = Ink,
                )
                Text(
                    stringResource(R.string.usage_used),
                    modifier = Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MutedInk,
                )
            }
            Text(
                prediction,
                style = MaterialTheme.typography.bodyLarge,
                color = if (pace is Pace.RunsOut || pace == Pace.Exhausted) DangerInk else MutedInk,
            )
        }
        val elapsed = window.elapsed(now)
        if (elapsed != null) {
            TideChart(window, elapsed, pace, samples, now, prediction)
            Text(stringResource(R.string.chart_legend), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
        }
        when (val renewal = renewal(window.resetAt, now)) {
            Renewal.Unknown -> Text(stringResource(R.string.renewal_unknown), style = MaterialTheme.typography.bodyLarge, color = MutedInk)
            Renewal.Awaiting -> Text(stringResource(R.string.renewal_awaiting), style = MaterialTheme.typography.bodyLarge, color = MutedInk)
            is Renewal.In -> {
                HorizontalRule()
                Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Text(
                        stringResource(R.string.detail_resets),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                    )
                    Text(
                        "${atLabel(context, window.resetAt, now)} · ${stringResource(R.string.resets_in, renewal.remaining)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Ink2,
                    )
                }
                HorizontalRule()
            }
        }
        DailyHistory(samples, now)
    }
}

@Composable
private fun TideChart(
    window: WindowUsage,
    elapsed: Float,
    pace: Pace,
    samples: List<UsageSample>,
    now: Long,
    prediction: String,
) {
    val context = LocalContext.current
    val curve = windowCurve(window, samples, now)
    val start = window.resetAt - window.kind.seconds
    val runsOut = (pace as? Pace.RunsOut)?.let { (it.at - start).toFloat() / window.kind.seconds }
    val track = SurfaceWarm
    val water = windowColor(window)
    val even = Ink2
    val dot = Ink
    val danger = DangerInk
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(180.dp)
            .semantics { contentDescription = prediction },
    ) {
        fun point(time: Float, used: Float) = Offset(time * size.width, size.height * (1f - used))
        clipPath(roundedPath(8.dp.toPx())) {
            drawRect(track)
            if (curve.isNotEmpty()) {
                val surface = Path().apply {
                    curve.forEachIndexed { index, (time, used) ->
                        val p = point(time, used)
                        if (index == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                    }
                }
                val area = Path().apply {
                    addPath(surface)
                    lineTo(curve.last().first * size.width, size.height)
                    lineTo(curve.first().first * size.width, size.height)
                    close()
                }
                // Translucent so the even-pace line stays visible over the 7-day (Ink2) water.
                drawPath(area, water.copy(alpha = 0.55f))
                drawPath(surface, water, style = Stroke(2.dp.toPx()))
            }
            drawLine(even, point(0f, 0f), point(1f, 1f), strokeWidth = 2.dp.toPx())
        }
        val here = point(elapsed, window.percent.coerceIn(0, 100) / 100f)
        if (runsOut != null) {
            drawLine(
                danger,
                here,
                point(runsOut, 1f),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
            )
        }
        drawCircle(dot, radius = 4.dp.toPx(), center = here)
    }
    Column {
        // Its own line so it never collides with the two end labels.
        if (elapsed in 0.2f..0.8f) {
            Box(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.chart_now),
                    modifier = Modifier.align(BiasAlignment(elapsed * 2f - 1f, -1f)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink,
                )
            }
        }
        // A week starts and ends on the same weekday, so clock labels would read alike: show dates.
        fun endLabel(at: Long) = if (window.kind == WindowKind.SevenDay) dateLabel(context, at) else clockLabel(context, at, now)
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(endLabel(start), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
            Text(endLabel(window.resetAt), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
        }
    }
}

@Composable
private fun DailyHistory(samples: List<UsageSample>, now: Long) {
    val zone = ZoneId.systemDefault()
    val days: List<DaySpend> = dailySpend(samples, Instant.ofEpochSecond(now).atZone(zone).toLocalDate(), zone)
    Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.history_title))
        Text(stringResource(R.string.history_helper), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
        if (days.count { it.points != null } < 2) {
            Text(stringResource(R.string.history_empty), style = MaterialTheme.typography.bodyLarge, color = MutedInk)
            return@Column
        }
        val max = days.maxOf { it.points ?: 0 }
        val top = maxOf(20, max).toFloat()
        val description = stringResource(R.string.history_description, days.last().points ?: 0, max)
        val past = Ink2
        val today = Accent
        val quota = Ink
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(72.dp)
                .semantics { contentDescription = description },
        ) {
            val space = 4.dp.toPx()
            val width = (size.width - space * (days.size - 1)) / days.size
            days.forEachIndexed { index, day ->
                val height = (day.points ?: 0) / top * size.height
                drawRect(
                    color = if (index == days.lastIndex) today else past,
                    topLeft = Offset(index * (width + space), size.height - height),
                    size = Size(width, height),
                )
            }
            // An even week spends 1/7 of the limit per day.
            val y = size.height * (1f - 100f / 7f / top)
            drawLine(quota, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            val first = dateLabel(LocalContext.current, days.first().date.atStartOfDay(zone).toEpochSecond())
            Text(first, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
            Text(stringResource(R.string.history_today), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
        }
    }
}

private fun dateLabel(context: Context, epochSeconds: Long): String = DateUtils.formatDateTime(
    context,
    epochSeconds * 1000,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR,
)

@Composable
private fun freshnessLabel(timestamp: Long): String {
    val minutes = ((System.currentTimeMillis() - timestamp) / 60_000L).coerceAtLeast(0L)
    return if (minutes < 1) {
        stringResource(R.string.usage_updated_now)
    } else {
        stringResource(R.string.usage_updated_minutes, minutes)
    }
}
