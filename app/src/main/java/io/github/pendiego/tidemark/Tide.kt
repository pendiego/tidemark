package io.github.pendiego.tidemark

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.pendiego.tidemark.data.HIGH_USAGE_PERCENT
import kotlinx.coroutines.launch

internal val TideEasing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
internal fun tideSpring() = spring<Float>(dampingRatio = 0.8f, stiffness = 380f)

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
    LaunchedEffect(Unit) { tide.rise.animateTo(1f, tween(900, easing = TideEasing)) }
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
            tide.swell.animateTo(0f, tween(1800))
        }
        // 0.67 with EaseOutCubic starts at the loop's speed, so the water brakes without a jolt.
        tide.phase.animateTo(tide.phase.value + 0.67f, tween(1800, easing = EaseOutCubic))
    }
    return tide
}

internal fun DrawScope.roundedPath(radius: Float) = Path().apply {
    addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
}

/** The water of a tank filled to [level] (0..1), or null when it is empty. */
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
    val level by animateFloatAsState((percent ?: 0) / 100f, tween(900, easing = TideEasing), label = "iconLevel")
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
