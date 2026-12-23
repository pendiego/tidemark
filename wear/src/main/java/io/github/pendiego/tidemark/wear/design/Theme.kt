package io.github.pendiego.tidemark.wear.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import io.github.pendiego.tidemark.brand.R as BrandR
import io.github.pendiego.tidemark.wear.windowColorRes
import io.github.pendiego.tidemark.wear.R

internal val Ink: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.dark_ink)
internal val Ink2: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.dark_ink2)
internal val MutedInk: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.dark_muted_ink)
internal val SurfaceWarm: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.dark_surface_warm)
internal val PaperLine: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.dark_paper_line)
internal val ControlBorder: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.dark_control_border)
internal val Accent: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.dark_accent)
internal val DangerInk: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.dark_danger_ink)
internal val WearBg: Color @Composable @ReadOnlyComposable get() = colorResource(R.color.wear_bg)
private val OnAccent: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.dark_on_accent)

@Composable
internal fun windowColor(kind: String, percent: Int): Color = colorResource(windowColorRes(kind, percent))

internal object WearType {
    val Number = TextStyle(
        fontSize = 36.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )
    val NumberCompact = TextStyle(
        fontSize = 30.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )
    val NumberUnit = TextStyle(
        fontSize = 20.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum",
    )
    val TitleCompact = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
    )
    val Title = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 15.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
    )
    val Body = TextStyle(fontSize = 14.sp, lineHeight = 18.sp)
    val Label = TextStyle(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
    )
    val Caption = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
}

internal val WearCardShape = RoundedCornerShape(16.dp)

internal val NumberUnitSpan = WearType.NumberUnit.toSpanStyle()
internal val NumberUnitCompactSpan = NumberUnitSpan.copy(fontSize = 16.sp)

@Composable
private fun wearColorScheme(): ColorScheme = ColorScheme(
    primary = Accent,
    primaryDim = Accent,
    primaryContainer = SurfaceWarm,
    onPrimary = OnAccent,
    onPrimaryContainer = Ink,
    secondary = Ink,
    secondaryDim = Ink2,
    secondaryContainer = SurfaceWarm,
    onSecondary = OnAccent,
    onSecondaryContainer = Ink,
    tertiary = Ink,
    tertiaryDim = Ink2,
    tertiaryContainer = SurfaceWarm,
    onTertiary = OnAccent,
    onTertiaryContainer = Ink,
    surfaceContainerLow = WearBg,
    surfaceContainer = SurfaceWarm,
    surfaceContainerHigh = SurfaceWarm,
    onSurface = Ink,
    onSurfaceVariant = Ink2,
    outline = ControlBorder,
    outlineVariant = PaperLine,
    background = WearBg,
    onBackground = Ink,
    error = DangerInk,
    errorDim = DangerInk,
    errorContainer = SurfaceWarm,
    onError = OnAccent,
    onErrorContainer = DangerInk,
)

@Composable
fun TidemarkWearTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = wearColorScheme(), content = content)
}
