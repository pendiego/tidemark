package io.github.pendiego.tidemark.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.pendiego.tidemark.WindowUsage
import io.github.pendiego.tidemark.data.HIGH_USAGE_PERCENT
import io.github.pendiego.tidemark.elapsed
import kotlinx.coroutines.launch

/** One body of water for every tank on screen: rises once, moves when usage refreshes or changes, then settles. */
@Stable
internal class TideMotion {
    val rise = Animatable(0f)   // 0..1, scales the level on first appearance
    val swell = Animatable(1f)  // 0..1, extra wave height
    val phase = Animatable(0f)  // wavelengths travelled
}

@Composable
internal fun rememberTideMotion(isRefreshing: Boolean, levels: List<Int>): TideMotion {
    val tide = remember { TideMotion() }
    LaunchedEffect(Unit) { tide.rise.animateTo(1f, tween(Motion.Water, easing = TideEasing)) }
    LaunchedEffect(isRefreshing, levels) {
        // With system animations off, tweens end at once: the loop would only burn frames and the settle would jump.
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
            tide.swell.snapTo(0f)
            return@LaunchedEffect
        }
        if (isRefreshing) {
            launch { tide.swell.animateTo(1f, tween(300)) }
            while (true) tide.phase.animateTo(tide.phase.value + 1f, tween(900, easing = LinearEasing))
        }
        launch {
            tide.swell.animateTo(1f, tween(300))
            tide.swell.animateTo(0f, tween(Motion.Settle))
        }
        // 0.67 with EaseOutCubic starts at the loop's speed, so the water brakes without a jolt.
        tide.phase.animateTo(tide.phase.value + 0.67f, tween(Motion.Settle, easing = EaseOutCubic))
    }
    return tide
}

internal fun DrawScope.roundedPath(radius: Float) = Path().apply {
    addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
}

internal fun DrawScope.waterPath(level: Float, tide: TideMotion, least: Dp, rest: Dp, swell: Dp, wavelength: Dp): Path? {
    val shown = level * tide.rise.value
    if (shown <= 0f) return null
    if (shown >= 1f) return Path().apply { addRect(size.toRect()) }
    val top = size.height - maxOf(shown * size.height, least.toPx())
    val amplitude = rest.toPx() + swell.toPx() * tide.swell.value
    val length = wavelength.toPx()
    val start = (tide.phase.value.mod(1f) - 1f) * length
    val half = length / 2
    return Path().apply {
        moveTo(start, top)
        var x = start
        var direction = -1f
        while (x < size.width) {
            relativeQuadraticTo(half / 2, amplitude * 2 * direction, half, 0f)
            x += half
            direction = -direction
        }
        lineTo(x, size.height)
        lineTo(start, size.height)
        close()
    }
}

/** Usage tab icon: a small tank holding the fullest window. */
@Composable
internal fun TideIcon(percent: Int?, tint: Color, tide: TideMotion) {
    val level by animateFloatAsState((percent ?: 0) / 100f, tween(Motion.Water, easing = TideEasing), label = "iconLevel")
    val water = if (percent != null && percent >= HIGH_USAGE_PERCENT) DangerInk else tint
    val description = if (percent != null) Modifier.semantics { contentDescription = "$percent%" } else Modifier
    Canvas(Modifier.size(24.dp).then(description)) {
        inset(horizontal = 4.dp.toPx(), vertical = 1.dp.toPx()) {
            val outline = roundedPath(5.dp.toPx())
            clipPath(outline) {
                waterPath(level, tide, least = 2.dp, rest = 1.dp, swell = 1.dp, wavelength = 10.dp)?.let { drawPath(it, water) }
            }
            drawPath(outline, tint, style = Stroke(1.7.dp.toPx()))
        }
    }
}

/** A percentage that rolls up when it grows and down when it falls; still on first appearance. */
@Composable
internal fun RollingPercent(percent: Int, style: TextStyle, color: Color = Ink) {
    AnimatedContent(
        targetState = percent,
        transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            (slideInVertically(tween(Motion.Base, easing = TideEasing)) { direction * it / 2 } + fadeIn(tween(Motion.Base))) togetherWith
                (slideOutVertically(tween(Motion.Exit)) { -direction * it / 2 } + fadeOut(tween(Motion.Exit))) using
                SizeTransform(clip = false)
        },
        label = "percent",
    ) { shown ->
        Text("$shown%", style = style, color = color)
    }
}

@Composable
internal fun Tank(window: WindowUsage, elapsed: Float?, tide: TideMotion) {
    val level by animateFloatAsState(window.percent / 100f, tween(Motion.Water, easing = TideEasing), label = "level")
    val water = windowColor(window)
    val wet = onWindowColor(window)
    val dry = Ink
    Canvas(Modifier.fillMaxWidth().height(40.dp).clip(MaterialTheme.shapes.medium).background(SurfaceWarm)) {
        fun mark(color: Color) {
            if (elapsed == null) return
            val thickness = 2.5.dp.toPx()
            val y = (size.height * (1f - elapsed)).coerceIn(thickness / 2, size.height - thickness / 2)
            drawLine(color, Offset(size.width - 28.dp.toPx(), y), Offset(size.width, y), thickness)
        }
        mark(dry)
        val path = waterPath(level, tide, least = 4.dp, rest = 1.5.dp, swell = 2.5.dp, wavelength = 20.dp) ?: return@Canvas
        drawPath(path, water)
        clipPath(path) { mark(wet) }
    }
}
