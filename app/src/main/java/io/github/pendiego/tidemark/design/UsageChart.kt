package io.github.pendiego.tidemark.design

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.pendiego.tidemark.Pace
import io.github.pendiego.tidemark.R
import io.github.pendiego.tidemark.WindowKind
import io.github.pendiego.tidemark.WindowUsage
import io.github.pendiego.tidemark.clockLabel
import io.github.pendiego.tidemark.elapsed
import kotlin.math.roundToInt

@Composable
internal fun UsageChart(
    window: WindowUsage,
    elapsed: Float,
    pace: Pace,
    curve: List<Pair<Float, Float>>?,
    height: Dp,
    rise: () -> Float,
    modifier: Modifier = Modifier,
    tail: Dp = 0.dp,
    evenLine: Boolean = false,
) {
    val blockedFrom = when (pace) {
        is Pace.RunsOut -> (pace.at - window.startAt).toFloat() / window.length
        Pace.Exhausted -> elapsed
        else -> null
    }
    val end = when {
        blockedFrom != null -> blockedFrom to 1f
        pace == Pace.Lasts -> 1f to window.percent / 100f / elapsed
        else -> null
    }
    val water = windowColor(window)
    val wet = onWindowColor(window)
    val even = ControlBorder
    val line = PaperLine
    val renewal = Ink2
    val ink = Ink
    val ring = Bg
    val danger = DangerInk
    Canvas(modifier.fillMaxWidth().height(height)) {
        val after = tail.toPx()
        val plot = size.width - after
        val full = 8.dp.toPx()
        val thin = 1.dp.toPx()
        fun point(time: Float, used: Float) =
            Offset(time * plot, size.height - (size.height - full) * used.coerceAtMost(1f) * rise())
        fun evenPace(color: Color) {
            if (evenLine) drawLine(color, point(0f, 0f), point(1f, 1f), 1.5.dp.toPx())
        }

        drawLine(line, Offset(0f, full), Offset(size.width, full), thin)
        drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), thin)
        evenPace(even)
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
            clipPath(past) { evenPace(wet) }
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
        val renewalStroke = 2.dp.toPx()
        val renewalX = if (after == 0f) plot - renewalStroke / 2 else plot
        drawLine(renewal, Offset(renewalX, full), Offset(renewalX, size.height), renewalStroke)
        if (here != null) {
            if (pace is Pace.RunsOut && ahead != null) drawCircle(danger, 4.dp.toPx(), ahead)
            drawCircle(ink, 6.dp.toPx(), here)
            drawCircle(ring, 6.dp.toPx(), here, style = Stroke(2.5.dp.toPx()))
        }
    }
}

@Composable
internal fun ChartTimes(window: WindowUsage, elapsed: Float, now: Long, side: Dp = 0.dp, tail: Dp = 0.dp) {
    val context = LocalContext.current
    val start = window.startAt
    Column {
        Layout(
            content = {
                Text(stringResource(R.string.chart_now), style = MaterialTheme.typography.bodyMedium, color = Ink)
            },
            modifier = Modifier.fillMaxWidth(),
        ) { measurables, constraints ->
            val label = measurables.single().measure(constraints.copy(minWidth = 0))
            val edge = side.roundToPx()
            val centred = elapsed * (constraints.maxWidth - tail.roundToPx()) - label.width / 2f
            val x = centred.roundToInt().coerceIn(edge, maxOf(edge, constraints.maxWidth - edge - label.width))
            layout(constraints.maxWidth, label.height) { label.place(x, 0) }
        }
        fun endLabel(at: Long) =
            if (window.kind == WindowKind.FiveHour) clockLabel(context, at, now) else dateLabel(context, at)
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(start = side, end = maxOf(side, tail)),
        ) {
            Text(endLabel(start), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
            Text(endLabel(window.resetAt), style = MaterialTheme.typography.bodyMedium, color = MutedInk)
        }
    }
}

internal fun dateLabel(context: Context, epochSeconds: Long): String = DateUtils.formatDateTime(
    context,
    epochSeconds * 1000,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR,
)
