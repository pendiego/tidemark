package io.github.pendiego.tidemark

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.res.stringResource
import io.github.pendiego.tidemark.data.Provider
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.colorResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

internal val Bg: Color @Composable @ReadOnlyComposable get() = colorResource(R.color.bg)
internal val SurfaceCream: Color @Composable @ReadOnlyComposable get() = colorResource(R.color.surface_cream)
internal val SurfaceWarm: Color @Composable @ReadOnlyComposable get() = colorResource(R.color.surface_warm)
internal val Ink: Color @Composable @ReadOnlyComposable get() = colorResource(R.color.ink)
internal val Ink2: Color @Composable @ReadOnlyComposable get() = colorResource(R.color.ink2)
internal val MutedInk: Color @Composable @ReadOnlyComposable get() = colorResource(R.color.muted_ink)
internal val PaperLine: Color @Composable @ReadOnlyComposable get() = colorResource(R.color.paper_line)
internal val ControlBorder: Color @Composable @ReadOnlyComposable get() = colorResource(R.color.control_border)
internal val Accent: Color @Composable @ReadOnlyComposable get() = colorResource(R.color.accent)
internal val AccentActive: Color @Composable @ReadOnlyComposable get() = colorResource(R.color.accent_active)
internal val DangerInk: Color @Composable @ReadOnlyComposable get() = colorResource(R.color.danger_ink)
internal val StatusInk: Color @Composable @ReadOnlyComposable get() = colorResource(R.color.status_ink)
internal val OnAccent: Color @Composable @ReadOnlyComposable get() = colorResource(R.color.on_accent)

@Composable
internal fun phoneColorScheme(): ColorScheme {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    return remember(dark, context) {
        fun color(@ColorRes id: Int) = Color(context.getColor(id))
        (if (dark) darkColorScheme() else lightColorScheme()).copy(
            primary = color(R.color.accent),
            onPrimary = color(R.color.surface_cream),
            secondary = color(R.color.ink2),
            onSecondary = color(R.color.surface_cream),
            tertiary = color(R.color.status_ink),
            error = color(R.color.danger_ink),
            onError = color(R.color.surface_cream),
            background = color(R.color.bg),
            onBackground = color(R.color.ink),
            surface = color(R.color.surface_cream),
            onSurface = color(R.color.ink),
            surfaceVariant = color(R.color.surface_warm),
            onSurfaceVariant = color(R.color.muted_ink),
            outline = color(R.color.control_border),
            outlineVariant = color(R.color.paper_line),
        )
    }
}

private fun sans(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, features: String? = null) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, fontFeatureSettings = features)

private fun serif(size: Int, line: Int) = sans(size, line, FontWeight.Medium).copy(fontFamily = FontFamily.Serif)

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

private fun circlePath(cx: Float, cy: Float, r: Float): String {
    val k = r * 0.5523f
    return "M${cx + r},$cy" +
        "C${cx + r},${cy + k} ${cx + k},${cy + r} $cx,${cy + r}" +
        "C${cx - k},${cy + r} ${cx - r},${cy + k} ${cx - r},$cy" +
        "C${cx - r},${cy - k} ${cx - k},${cy - r} $cx,${cy - r}" +
        "C${cx + k},${cy - r} ${cx + r},${cy - k} ${cx + r},$cy"
}

private fun strokeIcon(
    name: String,
    vararg paths: String,
    width: Int = 24,
    height: Int = 24,
    strokeWidth: Float = 1.7f,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = width.dp,
    defaultHeight = height.dp,
    viewportWidth = width.toFloat(),
    viewportHeight = height.toFloat(),
).apply {
    paths.forEach { data ->
        addPath(
            pathData = PathParser().parsePathString(data).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
}.build()

internal object AppIcons {
    val Back = strokeIcon("Back", "m15 5-7 7 7 7")
    val More = strokeIcon("More", circlePath(5f, 12f, 1f), circlePath(12f, 12f, 1f), circlePath(19f, 12f, 1f))
    val Accounts = strokeIcon("Accounts", circlePath(12f, 8f, 3.5f), "M5 21v-2a7 7 0 0 1 14 0v2")
    val Settings = strokeIcon(
        "Settings",
        "M4 7h7M15 7h5M4 17h3M11 17h9",
        circlePath(13f, 7f, 2f),
        circlePath(9f, 17f, 2f),
    )
    val Refresh = strokeIcon(
        "Refresh",
        "M20 8a8 8 0 0 0-14-2L3 9m0 0V3m0 6h6M4 16a8 8 0 0 0 14 2l3-3m0 0v6m0-6h-6",
    )
    val Check = strokeIcon("Check", "m5 12 4 4L19 6")
    val CircleCheck = strokeIcon("CircleCheck", circlePath(12f, 12f, 9f), "m8 12 3 3 5-6")
    val Arrow = strokeIcon("Arrow", "m9 5 7 7-7 7")
    val Lock = strokeIcon(
        "Lock",
        "M8 10h8a3 3 0 0 1 3 3v5a3 3 0 0 1-3 3H8a3 3 0 0 1-3-3v-5a3 3 0 0 1 3-3Z",
        "M8 10V7a4 4 0 0 1 8 0v3",
        "M12 14v3",
    )
    val Link = strokeIcon(
        "Link",
        "m9 15 6-6M10 6l2-2a5 5 0 0 1 7 7l-2 2M14 18l-2 2a5 5 0 0 1-7-7l2-2",
    )
}

internal val NavBarHeight = 64.dp
internal val NavBarMargin = 12.dp

/** Bottom padding that lets the last item of a screen scroll clear of the floating tab bar. */
@Composable
internal fun bottomBarSpace(): Dp =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + NavBarHeight + NavBarMargin + 24.dp

/** Draws one highlight behind a row of [count] equal slots and slides it to the [selected] one. */
@Composable
internal fun Modifier.slidingPill(selected: Int, count: Int, gap: Dp, corner: Dp): Modifier {
    val position by animateFloatAsState(selected.toFloat(), tideSpring(), label = "pill")
    val fill = SurfaceCream
    val line = MutedInk
    return drawBehind {
        val space = gap.toPx()
        val width = (size.width - space * (count - 1)) / count
        val slot = if (layoutDirection == LayoutDirection.Rtl) count - 1 - position else position
        val x = slot * (width + space)
        val radius = minOf(corner.toPx(), size.height / 2)
        val stroke = 1.dp.toPx()
        drawRoundRect(fill, Offset(x, 0f), Size(width, size.height), CornerRadius(radius))
        drawRoundRect(
            color = line,
            topLeft = Offset(x + stroke / 2, stroke / 2),
            size = Size(width - stroke, size.height - stroke),
            cornerRadius = CornerRadius(radius - stroke / 2),
            style = Stroke(stroke),
        )
    }
}

@Composable
internal fun Wordmark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painter = painterResource(R.drawable.ic_mark), contentDescription = null, modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = "tidemark", style = MaterialTheme.typography.titleLarge, color = Ink)
    }
}

@Composable
internal fun BrandIcon(@DrawableRes drawableRes: Int, size: Dp = 24.dp) {
    Image(
        painter = painterResource(drawableRes),
        contentDescription = null,
        modifier = Modifier.size(size),
    )
}

@Composable
internal fun ViewHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium, color = Ink)
        Text(text = subtitle, style = MaterialTheme.typography.bodyLarge, color = MutedInk)
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleLarge, color = Ink)
}

@Composable
internal fun PaperCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceCream)
            .border(1.dp, PaperLine, RoundedCornerShape(16.dp)),
        content = content,
    )
}

@Composable
internal fun HorizontalRule() {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SurfaceWarm))
}

/** Shrinks what is being pressed, so a touch answers before its action does. */
@Composable
internal fun Modifier.pressScale(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(if (pressed) 100 else 160, easing = TideEasing),
        label = "press",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** A percentage that rolls up when it grows and down when it falls; still on first appearance. */
@Composable
internal fun RollingPercent(percent: Int, style: TextStyle, color: Color = Ink) {
    AnimatedContent(
        targetState = percent,
        transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            (slideInVertically(tween(220, easing = TideEasing)) { direction * it / 2 } + fadeIn(tween(220))) togetherWith
                (slideOutVertically(tween(90)) { -direction * it / 2 } + fadeOut(tween(90))) using
                SizeTransform(clip = false)
        },
        label = "percent",
    ) { shown ->
        Text("$shown%", style = style, color = color)
    }
}

@Composable
internal fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val source = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = modifier.pressScale(source).fillMaxWidth().heightIn(min = 48.dp),
        interactionSource = source,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Ink,
            contentColor = SurfaceCream,
            disabledContainerColor = SurfaceWarm,
            disabledContentColor = MutedInk,
        ),
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.pressScale(source).fillMaxWidth().heightIn(min = 48.dp),
        interactionSource = source,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ControlBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SurfaceCream,
            contentColor = Ink,
        ),
    ) {
        Text(text = text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun DangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = modifier.pressScale(source).fillMaxWidth().heightIn(min = 48.dp),
        interactionSource = source,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = DangerInk,
            contentColor = SurfaceCream,
        ),
    ) {
        Text(text = text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun TextAction(
    text: String,
    onClick: () -> Unit,
    trailingIcon: ImageVector? = null,
) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = Ink)
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(imageVector = trailingIcon, contentDescription = null, tint = Ink, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun AppToggle(checked: Boolean) {
    val shift by animateFloatAsState(if (checked) 1f else 0f, tideSpring(), label = "toggleKnob")
    val track by animateColorAsState(if (checked) Ink2 else SurfaceWarm, tween(150), label = "toggleTrack")
    val edge by animateColorAsState(if (checked) Ink2 else ControlBorder, tween(150), label = "toggleEdge")
    val knob by animateColorAsState(if (checked) SurfaceCream else MutedInk, tween(150), label = "toggleDot")
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 28.dp)
            .clip(CircleShape)
            .background(track)
            .border(1.dp, edge, CircleShape)
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset((shift * 18.dp.toPx()).roundToInt(), 0) }
                .size(20.dp)
                .clip(CircleShape)
                .background(knob),
        )
    }
}

@Composable
internal fun SettingRow(
    title: String,
    helper: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = Ink)
            Text(text = helper, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
        }
        Spacer(modifier = Modifier.width(16.dp))
        AppToggle(checked = checked)
    }
}

@Composable
internal fun CenteredNote(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        color = MutedInk,
        textAlign = TextAlign.Center,
    )
}

@Composable
internal fun <T> SegmentedSwitch(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceWarm)
            .selectableGroup()
            .padding(4.dp)
            .slidingPill(options.indexOfFirst { it.first == selected }, options.size, gap = 8.dp, corner = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            val textColor by animateColorAsState(if (isSelected) Ink else MutedInk, tween(200), label = "segment")
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(value) })
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = label, style = MaterialTheme.typography.titleMedium, color = textColor)
            }
        }
    }
}

internal val Provider.icon: Int
    get() = when (this) {
        Provider.Claude -> R.drawable.ic_brand_claude
        Provider.Codex -> R.drawable.ic_brand_codex
        Provider.OpenCode -> R.drawable.ic_brand_opencode
        Provider.Copilot -> R.drawable.ic_brand_copilot
    }

internal val Provider.connectBody: Int
    @StringRes get() = when (this) {
        Provider.Claude -> R.string.connect_claude_body
        Provider.Codex -> R.string.connect_codex_body
        Provider.OpenCode -> R.string.connect_opencode_body
        Provider.Copilot -> R.string.connect_copilot_body
    }

internal val Provider.disconnectBody: Int
    @StringRes get() = when (this) {
        Provider.Claude -> R.string.accounts_disconnect_claude_body
        Provider.Codex -> R.string.accounts_disconnect_codex_body
        Provider.OpenCode -> R.string.accounts_disconnect_opencode_body
        Provider.Copilot -> R.string.accounts_disconnect_copilot_body
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceCream,
        contentColor = Ink,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
internal fun SheetTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(bottom = 8.dp),
        style = MaterialTheme.typography.titleLarge,
        color = Ink,
    )
}

@Composable
internal fun FirstUse(onConnect: (Provider) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ViewHeading(stringResource(R.string.status_signed_out), stringResource(R.string.usage_connect_body))
        Provider.entries.forEach { provider ->
            ConnectCard(provider, onClick = { onConnect(provider) })
        }
    }
}
