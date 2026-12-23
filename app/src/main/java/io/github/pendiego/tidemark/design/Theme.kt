package io.github.pendiego.tidemark.design

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun sans(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, features: String? = null) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, fontFeatureSettings = features)

private fun serif(size: Int, line: Int) = sans(size, line, FontWeight.Medium).copy(fontFamily = FontFamily.Serif)

/**
 * Type roles:
 * - displayMedium: the big percentage of a window detail
 * - headlineMedium: screen title and hero verdict (serif)
 * - headlineSmall: percentage on a tank, device-login code
 * - titleLarge: account, sheet and section titles (serif)
 * - titleMedium: row titles and buttons
 * - bodyLarge: running text
 * - bodyMedium: helpers, captions, chart labels
 * - labelLarge: short values, text actions, tab labels
 */
internal val AppTypography = Typography(
    displayMedium = sans(44, 48, FontWeight.SemiBold, "tnum"),
    headlineMedium = serif(28, 36),
    headlineSmall = sans(28, 34, FontWeight.SemiBold, "tnum"),
    titleLarge = serif(20, 28),
    titleMedium = sans(16, 24, FontWeight.Medium),
    bodyLarge = sans(16, 24),
    bodyMedium = sans(14, 20, features = "tnum"),
    labelLarge = sans(14, 20, FontWeight.Medium, "tnum"),
)

internal fun TextStyle.code(): TextStyle = copy(fontFamily = FontFamily.Monospace)

internal val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
)

internal object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

internal object Motion {
    const val Exit = 90
    const val Fast = 150
    const val Base = 220
    const val Water = 900
    const val Settle = 1800
}

internal val TideEasing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
internal fun tideSpring() = spring<Float>(dampingRatio = 0.8f, stiffness = 380f)

@Composable
internal fun TidemarkTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = phoneColorScheme(), shapes = AppShapes, typography = AppTypography, content = content)
}
