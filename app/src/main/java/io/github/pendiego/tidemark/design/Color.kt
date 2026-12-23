package io.github.pendiego.tidemark.design

import androidx.annotation.ColorRes
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import io.github.pendiego.tidemark.WindowKind
import io.github.pendiego.tidemark.WindowUsage
import io.github.pendiego.tidemark.brand.R as BrandR
import io.github.pendiego.tidemark.data.HIGH_USAGE_PERCENT

internal val Bg: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.bg)
internal val SurfaceCream: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.surface_cream)
internal val SurfaceWarm: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.surface_warm)
internal val Ink: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.ink)
internal val Ink2: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.ink2)
internal val MutedInk: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.muted_ink)
internal val PaperLine: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.paper_line)
internal val ControlBorder: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.control_border)
internal val Accent: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.accent)
internal val AccentActive: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.accent_active)
internal val DangerInk: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.danger_ink)
internal val StatusInk: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.status_ink)
internal val OnAccent: Color @Composable @ReadOnlyComposable get() = colorResource(BrandR.color.on_accent)

@Composable
internal fun phoneColorScheme(): ColorScheme {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    return remember(dark, context) {
        fun color(@ColorRes id: Int) = Color(context.getColor(id))
        (if (dark) darkColorScheme() else lightColorScheme()).copy(
            primary = color(BrandR.color.accent),
            onPrimary = color(BrandR.color.on_accent),
            primaryContainer = color(BrandR.color.surface_warm),
            onPrimaryContainer = color(BrandR.color.ink),
            inversePrimary = color(BrandR.color.accent),
            secondaryContainer = color(BrandR.color.surface_warm),
            onSecondaryContainer = color(BrandR.color.ink),
            secondary = color(BrandR.color.ink2),
            onSecondary = color(BrandR.color.surface_cream),
            tertiary = color(BrandR.color.status_ink),
            onTertiary = color(BrandR.color.surface_cream),
            tertiaryContainer = color(BrandR.color.surface_warm),
            onTertiaryContainer = color(BrandR.color.ink),
            error = color(BrandR.color.danger_ink),
            onError = color(BrandR.color.surface_cream),
            errorContainer = color(BrandR.color.surface_warm),
            onErrorContainer = color(BrandR.color.danger_ink),
            background = color(BrandR.color.bg),
            onBackground = color(BrandR.color.ink),
            surface = color(BrandR.color.surface_cream),
            onSurface = color(BrandR.color.ink),
            surfaceVariant = color(BrandR.color.surface_warm),
            onSurfaceVariant = color(BrandR.color.muted_ink),
            outline = color(BrandR.color.control_border),
            outlineVariant = color(BrandR.color.paper_line),
            surfaceContainerLowest = color(BrandR.color.surface_cream),
            surfaceContainerLow = color(BrandR.color.surface_cream),
            surfaceContainer = color(BrandR.color.surface_cream),
            surfaceContainerHigh = color(BrandR.color.surface_warm),
            surfaceContainerHighest = color(BrandR.color.surface_warm),
            surfaceBright = color(BrandR.color.surface_cream),
            surfaceDim = color(BrandR.color.surface_warm),
            surfaceTint = color(BrandR.color.surface_cream),
            inverseSurface = color(BrandR.color.ink),
            inverseOnSurface = color(BrandR.color.bg),
        )
    }
}

@get:ColorRes
internal val WindowUsage.colorRes: Int
    get() = when {
        percent >= HIGH_USAGE_PERCENT -> BrandR.color.danger_ink
        kind == WindowKind.FiveHour -> BrandR.color.accent
        else -> BrandR.color.ink2
    }

@Composable
internal fun windowColor(window: WindowUsage): Color = colorResource(window.colorRes)

@Composable
internal fun onWindowColor(window: WindowUsage): Color = if (windowColor(window) == Accent) OnAccent else SurfaceCream
