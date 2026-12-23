package io.github.pendiego.tidemark

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import io.github.pendiego.tidemark.design.AppIcons
import io.github.pendiego.tidemark.design.Bg
import io.github.pendiego.tidemark.design.BrandIcon
import io.github.pendiego.tidemark.design.ChartTimes
import io.github.pendiego.tidemark.design.ControlBorder
import io.github.pendiego.tidemark.design.DangerInk
import io.github.pendiego.tidemark.design.ErrorText
import io.github.pendiego.tidemark.design.HorizontalRule
import io.github.pendiego.tidemark.design.IconButtonInset
import io.github.pendiego.tidemark.design.Ink
import io.github.pendiego.tidemark.design.Ink2
import io.github.pendiego.tidemark.design.Motion
import io.github.pendiego.tidemark.design.MutedInk
import io.github.pendiego.tidemark.design.PaperCard
import io.github.pendiego.tidemark.design.RollingPercent
import io.github.pendiego.tidemark.design.ScreenColumn
import io.github.pendiego.tidemark.design.SecondaryButton
import io.github.pendiego.tidemark.design.SectionTitle
import io.github.pendiego.tidemark.design.SegmentedSwitch
import io.github.pendiego.tidemark.design.Space
import io.github.pendiego.tidemark.design.Tank
import io.github.pendiego.tidemark.design.TideEasing
import io.github.pendiego.tidemark.design.TideMotion
import io.github.pendiego.tidemark.design.UsageChart
import io.github.pendiego.tidemark.design.dateLabel
import io.github.pendiego.tidemark.design.icon
import io.github.pendiego.tidemark.design.pressScale
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
            transitionSpec = { fadeIn(tween(Motion.Base)) togetherWith fadeOut(tween(Motion.Base)) },
            label = "usage",
        ) { id ->
            val bounds: @Composable (String) -> Modifier = { key ->
                Modifier.sharedBounds(
                    rememberSharedContentState(key),
                    this@AnimatedContent,
                    resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
                    clipInOverlayDuringTransition = OverlayClip(MaterialTheme.shapes.large),
                )
            }
            val shown = accounts.firstOrNull { it.account.id == id }
            when {
                id == null -> OverviewList(accounts, critical, samples, isRefreshing, now, tide, bounds, listScroll, onOpenDetail, onRefresh, onReconnect, onConnect)
                shown != null -> Box(bounds(shown.account.id).fillMaxSize().background(Bg)) {
                    Detail(shown, rememberSamples(shown, isRefreshing).orEmpty(), now, onBack = { onOpenDetail(null) })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OverviewList(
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
                    Modifier.padding(horizontal = Space.xl),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedInk,
                )
            }
            if (accounts.size == 1) {
                Provider.entries.filter { provider -> accounts.none { it.account.provider == provider } }.forEach { provider ->
                    ConnectCard(provider, onClick = { onConnect(provider) }, modifier = Modifier.padding(horizontal = Space.xl))
                }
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
            .clip(MaterialTheme.shapes.large)
            .clickable(source, LocalIndication.current, role = Role.Button, onClick = onClick),
    ) {
        Row(Modifier.padding(Space.l), verticalAlignment = Alignment.CenterVertically) {
            BrandIcon(provider.icon)
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.accounts_connect, provider.title),
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                )
                Text(
                    stringResource(provider.connectBody),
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
            .clip(MaterialTheme.shapes.large)
            .clickable(source, LocalIndication.current, role = Role.Button, onClick = onOpen)
    } else {
        Modifier
    }
    Column(
        modifier = Modifier
            .padding(horizontal = Space.m)
            .then(bounds)
            .then(press)
            .fillMaxWidth()
            .background(Bg)
            .animateContentSize()
            .padding(horizontal = Space.m, vertical = Space.s),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandIcon(usage.account.provider.icon)
            Spacer(Modifier.width(Space.s))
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
                    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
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
private fun Windows(usage: AccountUsage, now: Long, tide: TideMotion) {
    if (LocalDensity.current.fontScale >= 1.3f) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
            usage.windows.forEach { WindowTank(it, now, tide, Modifier.fillMaxWidth()) }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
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
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Ink2)
            RollingPercent(
                window.percent,
                MaterialTheme.typography.headlineSmall,
                if (window.percent >= HIGH_USAGE_PERCENT) DangerInk else Ink,
            )
        }
        Tank(window, elapsed, tide)
        Text(resets, style = MaterialTheme.typography.bodyMedium, color = Ink2)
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
private fun rememberSamples(usage: AccountUsage?, isRefreshing: Boolean): List<UsageSample>? {
    val context = LocalContext.current
    val samples by produceState<List<UsageSample>?>(null, usage, isRefreshing) {
        value = usage?.let { withContext(Dispatchers.IO) { UsageHistory(context, it.account.id).read() } }
    }
    return samples
}

@Composable
internal fun Detail(usage: AccountUsage, samples: List<UsageSample>, now: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val id = usage.account.id
    var kind by rememberSaveable(id) {
        mutableStateOf(criticalWindow(listOf(usage), now)?.window?.kind ?: usage.windows.first().kind)
    }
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
            IconButton(onClick = onBack, modifier = Modifier.offset(x = -IconButtonInset).size(48.dp)) {
                Icon(AppIcons.Back, contentDescription = back, tint = Ink)
            }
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
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.Bottom) {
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
            val rise = remember(window.kind) { Animatable(0f) }
            LaunchedEffect(rise) { rise.animateTo(1f, tween(Motion.Water, easing = TideEasing)) }
            Column {
                Text("100%", style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                UsageChart(
                    window,
                    elapsed,
                    pace,
                    curve = windowCurve(window, samples, now),
                    height = 180.dp,
                    rise = { rise.value },
                    modifier = Modifier.semantics { contentDescription = prediction },
                    evenLine = true,
                )
                ChartTimes(window, elapsed, now)
            }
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
private fun DailyHistory(samples: List<UsageSample>, now: Long, kind: WindowKind) {
    val zone = ZoneId.systemDefault()
    val days: List<DaySpend> = dailySpend(samples, Instant.ofEpochSecond(now).atZone(zone).toLocalDate(), zone, kind)
    Column(modifier = Modifier.padding(top = Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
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
        val past = ControlBorder
        val today = Ink2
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
                drawRoundRect(
                    color = if (index == days.lastIndex) today else past,
                    topLeft = Offset(index * (width + space), size.height - height),
                    size = Size(width, height),
                    cornerRadius = CornerRadius(2.dp.toPx()),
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
        Text(stringResource(R.string.history_legend), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
    }
}

@Composable
internal fun freshnessLabel(timestamp: Long): String {
    val minutes = ((System.currentTimeMillis() - timestamp) / 60_000L).coerceAtLeast(0L)
    return if (minutes < 1) {
        stringResource(R.string.usage_updated_now)
    } else {
        stringResource(R.string.usage_updated_minutes, minutes)
    }
}

@Composable
internal fun TideHero(
    critical: CriticalWindow?,
    accounts: List<AccountUsage>,
    samples: List<UsageSample>?,
    now: Long,
    tide: TideMotion,
    onOpen: () -> Unit,
) {
    val context = LocalContext.current
    val window = critical?.window
    val pace = window?.pace(now)
    val margin = Modifier.padding(horizontal = Space.xl)
    val title = when {
        critical == null ->
            stringResource(if (accounts.none { it.hasUsage }) R.string.widget_waiting_data else R.string.renewal_awaiting)
        pace is Pace.RunsOut -> stringResource(R.string.hero_runs_out, atLabel(context, pace.at, now))
        critical.level == UsageLevel.Exhausted -> stringResource(R.string.status_limit_reached)
        critical.level == UsageLevel.High -> stringResource(R.string.hero_high)
        else -> stringResource(R.string.status_within_limits)
    }
    val subtitle = when {
        window == null -> null
        pace is Pace.RunsOut -> stringResource(R.string.hero_early, duration(window.resetAt - pace.at))
        else -> {
            val renewal = renewal(window.resetAt, now)
            val countdown = if (renewal is Renewal.In) " · " + stringResource(R.string.resets_in, renewal.remaining) else ""
            resetsLabel(window, now) + countdown
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .then(if (critical != null) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier),
    ) {
        val source = critical?.let { "${it.account.label} · ${stringResource(it.window.kind.label)}" }
        val refreshedAt = accounts.maxOf { it.refreshedAt }
        val freshness = if (refreshedAt > 0L) freshnessLabel(refreshedAt) else null
        if (LocalDensity.current.fontScale >= 1.3f) {
            Column(margin) {
                source?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MutedInk) }
                freshness?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MutedInk) }
            }
        } else {
            Row(margin.fillMaxWidth()) {
                Text(source.orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                freshness?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MutedInk) }
            }
        }
        Text(
            text = title,
            modifier = margin.padding(top = Space.xs),
            style = MaterialTheme.typography.headlineMedium,
            color = if (critical?.level == UsageLevel.Exhausted) DangerInk else Ink,
        )
        subtitle?.let { Text(it, margin, style = MaterialTheme.typography.bodyLarge, color = Ink2) }

        val elapsed = window?.elapsed(now)
        if (window != null && pace != null && elapsed != null) {
            val wide = LocalConfiguration.current.screenWidthDp > 600
            Column(
                Modifier
                    .padding(top = Space.m)
                    .then(if (wide) margin else Modifier)
                    .clearAndSetSemantics {},
            ) {
                Text("100%", margin, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                UsageChart(
                    window,
                    elapsed,
                    pace,
                    curve = samples?.let { windowCurve(window, it, now) },
                    height = 120.dp,
                    rise = { tide.rise.value },
                    modifier = if (wide) Modifier.clip(MaterialTheme.shapes.large) else Modifier,
                    tail = AfterReset,
                )
                ChartTimes(window, elapsed, now, side = Space.xl, tail = AfterReset)
            }
        }
    }
}

private val AfterReset = 42.dp

