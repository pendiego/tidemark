package io.github.pendiego.tidemark

import androidx.annotation.DrawableRes
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.res.stringResource
import io.github.pendiego.tidemark.data.Provider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.takeOrElse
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

// Colors live in res/values(-night)/colors.xml so the app and the widget share them.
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

@Composable
internal fun phoneColorScheme() =
    (if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()).copy(
        primary = Accent,
        onPrimary = SurfaceCream,
        secondary = Ink2,
        onSecondary = SurfaceCream,
        tertiary = StatusInk,
        error = DangerInk,
        onError = SurfaceCream,
        background = Bg,
        onBackground = Ink,
        surface = SurfaceCream,
        onSurface = Ink,
        surfaceVariant = SurfaceWarm,
        onSurfaceVariant = MutedInk,
        outline = ControlBorder,
        outlineVariant = PaperLine,
    )

private fun sans(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, features: String? = null) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, fontFeatureSettings = features)

private fun serif(size: Int, line: Int) = sans(size, line, FontWeight.Medium).copy(fontFamily = FontFamily.Serif)

/** The only place text sizes are set. */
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

/** Line icons traced from the prototype's SVG set. */
internal object AppIcons {
    val Back = strokeIcon("Back", "m15 5-7 7 7 7")
    val More = strokeIcon("More", circlePath(5f, 12f, 1f), circlePath(12f, 12f, 1f), circlePath(19f, 12f, 1f))
    val Usage = strokeIcon("Usage", "M5 20V13M12 20V4M19 20V9")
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
    val Watch = strokeIcon(
        "Watch",
        "M8 7 9 2h6l1 5M8 17l1 5h6l1-5",
        "M9 6h6a4 4 0 0 1 4 4v4a4 4 0 0 1-4 4H9a4 4 0 0 1-4-4v-4a4 4 0 0 1 4-4Z",
        "M9 14v-3m3 3V9m3 5v-2",
    )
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

/** Cream card with the paper-thin outline used across the app. */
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

@Composable
internal fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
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
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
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
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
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
    color: Color = Color.Unspecified,
    trailingIcon: ImageVector? = null,
) {
    val content = color.takeOrElse { Ink }
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = content)
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(imageVector = trailingIcon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
        }
    }
}

/** Styled switch: warm track when off, ink track when on. */
@Composable
internal fun AppToggle(checked: Boolean) {
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 28.dp)
            .clip(CircleShape)
            .background(if (checked) Ink2 else SurfaceWarm)
            .border(1.dp, if (checked) Ink2 else ControlBorder, CircleShape)
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (checked) SurfaceCream else MutedInk),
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

/** Equal-width exclusive options; the selected one is outlined, not only tinted. */
@Composable
internal fun <T> SegmentedSwitch(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceWarm)
            .selectableGroup()
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) SurfaceCream else Color.Transparent)
                    .border(1.dp, if (isSelected) MutedInk else Color.Transparent, RoundedCornerShape(8.dp))
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(value) })
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = label, style = MaterialTheme.typography.titleMedium, color = if (isSelected) Ink else MutedInk)
            }
        }
    }
}

internal val Provider.icon: Int
    get() = when (this) {
        Provider.Claude -> R.drawable.ic_brand_claude
        Provider.Codex -> R.drawable.ic_brand_codex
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

/** Shown while no account is connected; both providers open their sign-in directly. */
@Composable
internal fun FirstUse(onConnect: (Provider) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ViewHeading(stringResource(R.string.status_signed_out), stringResource(R.string.usage_connect_body))
        PrimaryButton(stringResource(R.string.accounts_connect_claude), { onConnect(Provider.Claude) })
        SecondaryButton(stringResource(R.string.accounts_connect_codex), { onConnect(Provider.Codex) })
    }
}
