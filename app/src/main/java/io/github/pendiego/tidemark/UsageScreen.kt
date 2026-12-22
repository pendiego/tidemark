package io.github.pendiego.tidemark

import android.content.Context
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun UsageScreen(
    active: Boolean,
    accounts: List<AccountUsage>,
    isRefreshing: Boolean,
    detailId: String?,
    onOpenDetail: (String?) -> Unit,
    onRefresh: () -> Unit,
    onReconnect: (Account) -> Unit,
    onConnect: (Provider) -> Unit,
    now: Long,
    tide: TideMotion,
) {
    val detail = accounts.firstOrNull { it.account.id == detailId && it.signedIn && it.hasUsage }
    LaunchedEffect(detailId, detail == null) {
        if (detailId != null && detail == null) onOpenDetail(null)
    }
    // Not while the tab is sliding away: it is still composed, and Back belongs to the app by then.
    BackHandler(enabled = active && detail != null) { onOpenDetail(null) }
    val listScroll = rememberScrollState()
    // Read here, not in the list, so coming back from a detail does not reload the curve and blink.
    val critical = criticalWindow(accounts, now)
    val samples = key(critical?.account?.id) {
        rememberSamples(accounts.firstOrNull { it.account.id == critical?.account?.id }, isRefreshing)
    }

    // The clip keeps the transition overlay off the header.
    SharedTransitionLayout(Modifier.clipToBounds()) {
        AnimatedContent(
            targetState = detail?.account?.id,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(200)) },
            label = "usage",
        ) { id ->
            val bounds: @Composable (String) -> Modifier = { key ->
                Modifier.sharedBounds(
                    rememberSharedContentState(key),
                    this@AnimatedContent,
                    resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
                    clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(16.dp)),
                )
            }
            val shown = accounts.firstOrNull { it.account.id == id }
            when {
                id == null -> OverviewList(accounts, critical, samples, isRefreshing, now, tide, bounds, listScroll, onOpenDetail, onRefresh, onReconnect, onConnect)
                shown != null -> Box(bounds(shown.account.id).fillMaxSize().background(Bg)) {
                    Detail(shown, isRefreshing, now, onBack = { onOpenDetail(null) })
                }
            }
        }
    }
}

@Composable
private fun ScreenColumn(scroll: ScrollState, side: Dp = 24.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = side)
            .padding(top = 8.dp, bottom = bottomBarSpace()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OverviewList(
    accounts: List<AccountUsage>,
    critical: CriticalWindow?,
    samples: List<UsageSample>?,
    isRefreshing: Boolean,
    now: Long,
    tide: TideMotion,
    bounds: @Composable (String) -> Modifier,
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
        ScreenColumn(scroll, side = 0.dp) {
            TideHero(critical, accounts, samples, now, tide, onOpen = { critical?.let { onOpenDetail(it.account.id) } })
            accounts.forEach { usage ->
                AccountBlock(
                    usage,
                    now,
                    tide,
                    bounds(usage.account.id),
                    criticalKind = critical?.takeIf { it.account.id == usage.account.id }?.window?.kind,
                    onOpen = { onOpenDetail(usage.account.id) },
                    onReconnect = { onReconnect(usage.account) },
                )
            }
            if (accounts.any { it.signedIn && it.hasUsage }) {
                Text(
                    stringResource(R.string.tank_legend),
                    Modifier.padding(horizontal = 24.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedInk,
                )
            }
            Provider.entries.filter { provider -> accounts.none { it.account.provider == provider } }.forEach { provider ->
                ConnectCard(provider, onClick = { onConnect(provider) }, modifier = Modifier.padding(horizontal = 24.dp))
            }
        }
    }
}

@Composable
internal fun ConnectCard(provider: Provider, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    PaperCard(
        modifier
            .pressScale(source)
            .clip(RoundedCornerShape(16.dp))
            .clickable(source, LocalIndication.current, role = Role.Button, onClick = onClick),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandIcon(provider.icon)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(if (provider == Provider.Claude) R.string.accounts_connect_claude else R.string.accounts_connect_codex),
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                )
                Text(
                    stringResource(if (provider == Provider.Claude) R.string.connect_claude_body else R.string.connect_codex_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedInk,
                )
            }
            Icon(AppIcons.Arrow, contentDescription = null, tint = MutedInk, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun AccountBlock(
    usage: AccountUsage,
    now: Long,
    tide: TideMotion,
    bounds: Modifier,
    criticalKind: WindowKind?,
    onOpen: () -> Unit,
    onReconnect: () -> Unit,
) {
    val opens = usage.signedIn && usage.hasUsage
    val source = remember { MutableInteractionSource() }
    val press = if (opens) {
        Modifier
            .pressScale(source)
            .clip(RoundedCornerShape(16.dp))
            .clickable(source, LocalIndication.current, role = Role.Button, onClick = onOpen)
    } else {
        Modifier
    }
    Column(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .then(bounds)
            .then(press)
            .fillMaxWidth()
            .background(Bg)
            .animateContentSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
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
                Windows(usage, now, tide)
                usage.windows
                    .filter { it.kind != criticalKind }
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

@Composable
internal fun ErrorText(error: String) {
    Text(
        text = error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
        color = DangerInk,
    )
}

@Composable
private fun Windows(usage: AccountUsage, now: Long, tide: TideMotion) {
    if (LocalDensity.current.fontScale >= 1.3f) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            usage.windows.forEach { WindowTank(it, now, tide, Modifier.fillMaxWidth()) }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            usage.windows.forEach { WindowTank(it, now, tide, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun WindowTank(window: WindowUsage, now: Long, tide: TideMotion, modifier: Modifier) {
    val label = stringResource(window.kind.label)
    val elapsed = window.elapsed(now)
    val resets = resetsLabel(window, now)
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
        Tank(window, elapsed, tide)
        Text(resets, Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyMedium, color = Ink2)
    }
}

@Composable
internal fun resetsLabel(window: WindowUsage, now: Long): String = when (renewal(window.resetAt, now)) {
    Renewal.Unknown -> stringResource(R.string.renewal_unknown)
    Renewal.Awaiting -> stringResource(R.string.renewal_awaiting)
    is Renewal.In -> stringResource(
        if (isToday(window.resetAt, now)) R.string.resets_today else R.string.resets_later,
        clockLabel(LocalContext.current, window.resetAt, now),
    )
}

@Composable
internal fun windowColor(window: WindowUsage): Color = when {
    window.percent >= HIGH_USAGE_PERCENT -> DangerInk
    window.kind == WindowKind.FiveHour -> Accent
    else -> Ink2
}

@Composable
private fun Tank(window: WindowUsage, elapsed: Float?, tide: TideMotion) {
    val level by animateFloatAsState(window.percent / 100f, tween(900, easing = TideEasing), label = "level")
    val water = windowColor(window)
    val wet = if (water == Accent) OnAccent else SurfaceCream
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SurfaceWarm)) {
        TankFace(window, elapsed, Ink)
        TankFace(
            window,
            elapsed,
            wet,
            Modifier.matchParentSize().drawWithContent {
                val path = waterPath(level, tide, least = 4.dp, rest = 1.5.dp, swell = 2.5.dp, wavelength = 20.dp)
                    ?: return@drawWithContent
                drawPath(path, water)
                clipPath(path) { this@drawWithContent.drawContent() }
            },
        )
    }
}

@Composable
private fun TankFace(window: WindowUsage, elapsed: Float?, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 80.dp)
            .drawBehind {
                if (elapsed != null) {
                    val thickness = 2.5.dp.toPx()
                    val y = (size.height * (1f - elapsed)).coerceIn(thickness / 2, size.height - thickness / 2)
                    drawLine(color, Offset(size.width - 28.dp.toPx(), y), Offset(size.width, y), thickness)
                }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(window.kind.label), style = MaterialTheme.typography.bodyMedium, color = color)
        RollingPercent(window.percent, MaterialTheme.typography.headlineSmall, color)
    }
}

@Composable
private fun rememberSamples(usage: AccountUsage?, isRefreshing: Boolean): List<UsageSample>? {
    val context = LocalContext.current
    val samples by produceState<List<UsageSample>?>(null, usage, isRefreshing) {
        value = usage?.let { withContext(Dispatchers.IO) { UsageHistory(context, it.account.id).read() } }
    }
    return samples
}

@Composable
private fun Detail(usage: AccountUsage, isRefreshing: Boolean, now: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val id = usage.account.id
    var kind by rememberSaveable(id) {
        mutableStateOf(criticalWindow(listOf(usage), now)?.window?.kind ?: usage.windows.first().kind)
    }
    val samples = rememberSamples(usage, isRefreshing).orEmpty()
    val window = usage.windows.firstOrNull { it.kind == kind } ?: usage.windows.first()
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
        if (usage.windows.size > 1) {
            SegmentedSwitch(
                options = usage.windows.map { it.kind to stringResource(it.kind.label) },
                selected = window.kind,
                onSelect = { kind = it },
            )
        }
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                RollingPercent(window.percent, MaterialTheme.typography.displayMedium)
                // Not alignByBaseline: the baseline would wobble while the number rolls.
                Text(
                    stringResource(R.string.usage_used),
                    modifier = Modifier.padding(bottom = with(LocalDensity.current) { 5.sp.toDp() }),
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
        val historyKind = if (usage.windows.any { it.kind == WindowKind.SevenDay }) {
            WindowKind.SevenDay
        } else {
            WindowKind.Month
        }
        DailyHistory(samples, now, historyKind)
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
    val curve = windowCurve(window, samples, now)
    val start = window.startAt
    val runsOut = (pace as? Pace.RunsOut)?.let { (it.at - start).toFloat() / window.length }
    val track = SurfaceWarm
    val water = windowColor(window)
    val even = Ink2
    val dot = Ink
    val danger = DangerInk
    val reveal = remember(window.kind) { Animatable(0f) }
    LaunchedEffect(reveal) { reveal.animateTo(1f, tween(450, delayMillis = 100, easing = TideEasing)) }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(180.dp)
            .semantics { contentDescription = prediction },
    ) {
        fun point(time: Float, used: Float) = Offset(time * size.width, size.height * (1f - used))
        clipPath(roundedPath(8.dp.toPx())) {
            drawRect(track)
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
            clipRect(right = size.width * reveal.value) {
                drawPath(area, water.copy(alpha = 0.55f))
                drawPath(surface, water, style = Stroke(2.dp.toPx()))
                drawLine(even, point(0f, 0f), point(1f, 1f), strokeWidth = 2.dp.toPx())
            }
        }
        // Room around the edges so the dot is not cut when it sits on one.
        val spill = 4.dp.toPx()
        val shownTo = reveal.value * (size.width + 2 * spill) - spill
        clipRect(left = -spill, top = -spill, right = shownTo, bottom = size.height + spill) {
            val here = point(elapsed, window.percent / 100f)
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
    }
    ChartTimes(window, elapsed, now)
}

@Composable
internal fun ChartTimes(window: WindowUsage, elapsed: Float, now: Long, side: Dp = 0.dp, after: Dp = 0.dp) {
    val context = LocalContext.current
    val start = window.startAt
    Column {
        if (elapsed in 0.2f..0.8f) {
            Box(Modifier.fillMaxWidth().padding(end = after)) {
                Text(
                    stringResource(R.string.chart_now),
                    modifier = Modifier.align(BiasAlignment(elapsed * 2f - 1f, -1f)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink,
                )
            }
        }
        fun endLabel(at: Long) =
            if (window.kind == WindowKind.FiveHour) clockLabel(context, at, now) else dateLabel(context, at)
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(horizontal = side)) {
            Text(endLabel(start), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
            Text(endLabel(window.resetAt), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
        }
    }
}

@Composable
private fun DailyHistory(samples: List<UsageSample>, now: Long, kind: WindowKind) {
    val zone = ZoneId.systemDefault()
    val days: List<DaySpend> = dailySpend(samples, Instant.ofEpochSecond(now).atZone(zone).toLocalDate(), zone, kind)
    Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.history_title))
        Text(
            stringResource(if (kind == WindowKind.Month) R.string.history_helper_month else R.string.history_helper),
            style = MaterialTheme.typography.bodyMedium,
            color = MutedInk,
        )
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
            val y = size.height * (1f - 100f / (kind.seconds / 86_400f) / top)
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
internal fun freshnessLabel(timestamp: Long): String {
    val minutes = ((System.currentTimeMillis() - timestamp) / 60_000L).coerceAtLeast(0L)
    return if (minutes < 1) {
        stringResource(R.string.usage_updated_now)
    } else {
        stringResource(R.string.usage_updated_minutes, minutes)
    }
}
