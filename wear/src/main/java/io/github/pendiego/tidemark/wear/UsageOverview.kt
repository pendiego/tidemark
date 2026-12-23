package io.github.pendiego.tidemark.wear

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Text
import io.github.pendiego.tidemark.wear.design.DangerInk
import io.github.pendiego.tidemark.wear.design.Ink
import io.github.pendiego.tidemark.wear.design.Ink2
import io.github.pendiego.tidemark.wear.design.SurfaceWarm
import io.github.pendiego.tidemark.wear.design.WearType
import io.github.pendiego.tidemark.wear.design.windowColor

internal class OverviewSize(val cell: Float, val ring: Float, val icon: Float, val gap: Float)

internal fun overviewSize(screenWidthDp: Int): OverviewSize =
    if (screenWidthDp >= 225) OverviewSize(84f, 50f, 22f, 6f) else OverviewSize(72f, 40f, 18f, 4f)

@Composable
internal fun UsageOverview(slots: List<WearAccount>, onOpen: (WearAccount) -> Unit) {
    val size = overviewSize(LocalConfiguration.current.screenWidthDp)
    val context = LocalContext.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(size.gap.dp),
    ) {
        slots.chunked(2).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(size.gap.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                row.forEach { account ->
                    OverviewCell(account, size, context, onOpen)
                }
            }
        }
    }
}

@Composable
private fun OverviewCell(
    account: WearAccount,
    size: OverviewSize,
    context: Context,
    onOpen: (WearAccount) -> Unit,
) {
    val window = account.windows.headline()
    val percent = window.percent
    val description = context.usageDescription(account.label, listOf(window))
    val label = context.windowShortLabel(window.kind)
    val arcColor = windowColor(window.kind, percent)
    val track = SurfaceWarm
    val ink = Ink
    Column(
        modifier = Modifier
            .width(size.cell.dp)
            .heightIn(min = 60.dp)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick {
                    onOpen(account)
                    true
                }
            }
            .clickable { onOpen(account) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.size(size.ring.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(size.ring.dp)) {
                val stroke = 5.dp.toPx()
                val diameter = this.size.minDimension - stroke
                val topLeft = Offset((this.size.width - diameter) / 2, (this.size.height - diameter) / 2)
                val ring = Size(diameter, diameter)
                drawArc(
                    color = track,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = ring,
                    style = Stroke(width = stroke),
                )
                if (percent > 0) {
                    drawArc(
                        color = arcColor,
                        startAngle = -90f,
                        sweepAngle = 360f * percent.coerceIn(0, 100) / 100f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = ring,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            }
            Image(
                painter = painterResource(brandRes(account.provider)),
                contentDescription = null,
                modifier = Modifier.size(size.icon.dp),
                colorFilter = if (account.provider != "claude") ColorFilter.tint(ink) else null,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                modifier = Modifier.weight(1f, fill = false),
                color = Ink2,
                style = WearType.Caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${percent}%",
                color = if (percent >= HIGH_USAGE_PERCENT) DangerInk else Ink,
                style = WearType.Label,
                maxLines = 1,
            )
        }
    }
}
