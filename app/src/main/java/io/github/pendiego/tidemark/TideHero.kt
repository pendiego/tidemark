package io.github.pendiego.tidemark

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.github.pendiego.tidemark.data.AccountUsage
import io.github.pendiego.tidemark.data.UsageSample
import io.github.pendiego.tidemark.data.windowCurve

/** The window that stops the user first, as time: when it ends, when it renews, and the water edge to edge. */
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
    val margin = Modifier.padding(horizontal = 24.dp)
    val renews = window?.let {
        val renewal = renewal(it.resetAt, now)
        val countdown = if (renewal is Renewal.In) " · " + stringResource(R.string.resets_in, renewal.remaining) else ""
        resetsLabel(it, now) + countdown
    }
    val title = when {
        critical == null ->
            stringResource(if (accounts.none { it.hasUsage }) R.string.widget_waiting_data else R.string.renewal_awaiting)
        pace is Pace.RunsOut -> stringResource(R.string.hero_runs_out, atLabel(context, pace.at, now))
        critical.level == UsageLevel.Exhausted -> stringResource(R.string.status_limit_reached)
        critical.level == UsageLevel.High -> stringResource(R.string.hero_high)
        else -> stringResource(R.string.status_within_limits)
    }
    val subtitle = if (window != null && pace is Pace.RunsOut) {
        stringResource(R.string.hero_early, duration(window.resetAt - pace.at))
    } else {
        renews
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
            modifier = margin.padding(top = 4.dp),
            style = MaterialTheme.typography.headlineMedium,
            color = if (critical?.level == UsageLevel.Exhausted) DangerInk else Ink,
        )
        subtitle?.let { Text(it, margin, style = MaterialTheme.typography.bodyLarge, color = Ink2) }

        val elapsed = window?.elapsed(now)
        if (window != null && pace != null && elapsed != null) {
            // The 600 dp column stops short of the edges on wide screens, so the water gets rounded sides there.
            val wide = LocalConfiguration.current.screenWidthDp > 600
            Column(
                Modifier
                    .padding(top = 12.dp)
                    .then(if (wide) margin else Modifier)
                    .clearAndSetSemantics {},
            ) {
                Text("100%", margin, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                HeroChart(
                    window,
                    pace,
                    elapsed,
                    samples,
                    now,
                    tide,
                    if (wide) Modifier.clip(RoundedCornerShape(16.dp)) else Modifier,
                )
                ChartTimes(window, elapsed, now, side = 24.dp, after = AfterReset)
            }
        }
    }
}

/** Room past the renewal line, so the reader sees the window end. */
private val AfterReset = 42.dp

@Composable
private fun HeroChart(
    window: WindowUsage,
    pace: Pace,
    elapsed: Float,
    samples: List<UsageSample>?,
    now: Long,
    tide: TideMotion,
    modifier: Modifier,
) {
    // Nothing recorded is drawn until the history is read, or the first frames would show a false straight line.
    val curve = samples?.let { windowCurve(window, it, now) }
    val blockedFrom = when (pace) {
        is Pace.RunsOut -> (pace.at - (window.resetAt - window.kind.seconds)).toFloat() / window.kind.seconds
        Pace.Exhausted -> elapsed
        else -> null
    }
    val end = when {
        blockedFrom != null -> blockedFrom to 1f
        pace == Pace.Lasts -> 1f to window.percent / 100f / elapsed
        else -> null
    }
    val water = windowColor(window)
    val line = PaperLine
    val renewal = Ink2
    val ink = Ink
    val ring = Bg
    val danger = DangerInk
    Canvas(modifier.fillMaxWidth().height(120.dp)) {
        val plot = size.width - AfterReset.toPx()
        val full = 8.dp.toPx()
        val thin = 1.dp.toPx()
        fun point(time: Float, used: Float) =
            Offset(time * plot, size.height - (size.height - full) * used.coerceAtMost(1f) * tide.rise.value)

        drawLine(line, Offset(0f, full), Offset(size.width, full), thin)
        drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), thin)
        val here = curve?.last()?.let { point(it.first, it.second) }
        val ahead = end?.let { point(it.first, it.second) }
        if (curve != null && here != null) {
            val past = Path().apply {
                moveTo(curve.first().first * plot, size.height)
                curve.forEach { (time, used) -> point(time, used).let { lineTo(it.x, it.y) } }
                lineTo(here.x, size.height)
                close()
            }
            drawPath(past, water)
            if (ahead != null) {
                val projection = Path().apply {
                    moveTo(here.x, size.height)
                    lineTo(here.x, here.y)
                    lineTo(ahead.x, ahead.y)
                    lineTo(ahead.x, size.height)
                    close()
                }
                drawPath(projection, water, alpha = 0.35f)
            }
            if (blockedFrom != null) {
                val from = blockedFrom * plot
                drawRect(danger, Offset(from, full), Size(plot - from, size.height - full), alpha = 0.16f)
                drawLine(danger, Offset(from, full), Offset(plot, full), 3.dp.toPx())
            }
            if (ahead != null) {
                drawLine(
                    ink,
                    here,
                    ahead,
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                )
            }
        }
        drawLine(renewal, Offset(plot, full), Offset(plot, size.height), 2.dp.toPx())
        if (here != null) {
            if (pace is Pace.RunsOut && ahead != null) drawCircle(danger, 4.dp.toPx(), ahead)
            drawCircle(ink, 6.dp.toPx(), here)
            drawCircle(ring, 6.dp.toPx(), here, style = Stroke(2.5.dp.toPx()))
        }
    }
}
