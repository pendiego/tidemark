package io.github.pendiego.tidemark.wear

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

// Same palette as the phone app, inverted: the watch is always dark.
val WearInk = Color(0xFF141413)
val WearSurface = Color(0xFFFAF9F5)
val WearSecondaryText = Color(0xFFE8E6DC)
val WearTrack = Color(0xFF3D3D3A)
val WearMeta = Color(0xFF87867F)
val WearAccent = Color(0xFFC96442)

private val TidemarkWearColorScheme = ColorScheme(
    primary = WearAccent,
    primaryDim = Color(0xFFA9502F),
    primaryContainer = WearTrack,
    onPrimary = WearInk,
    onPrimaryContainer = WearSurface,
    secondary = WearSurface,
    secondaryDim = WearSecondaryText,
    secondaryContainer = WearTrack,
    onSecondary = WearInk,
    onSecondaryContainer = WearSurface,
    tertiary = WearSurface,
    tertiaryDim = WearSecondaryText,
    tertiaryContainer = WearTrack,
    onTertiary = WearInk,
    onTertiaryContainer = WearSurface,
    surfaceContainerLow = Color(0xFF1B1B1A),
    surfaceContainer = WearTrack,
    surfaceContainerHigh = Color(0xFF4A4A46),
    onSurface = WearSurface,
    onSurfaceVariant = WearSecondaryText,
    outline = WearMeta,
    outlineVariant = WearTrack,
    background = WearInk,
    onBackground = WearSurface,
    error = Color(0xFFE58A82),
    errorDim = Color(0xFFB53333),
    errorContainer = Color(0xFF4A1A18),
    onError = WearInk,
    onErrorContainer = Color(0xFFF6D5D2),
)

@Composable
fun TidemarkWearTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TidemarkWearColorScheme,
        content = content,
    )
}
