package io.github.pendiego.tidemark

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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

// Palette from the design prototype. Keep these values in sync with the wear module.
internal val Bg = Color(0xFFF5F4ED)
internal val SurfaceCream = Color(0xFFFAF9F5)
internal val SurfaceWarm = Color(0xFFE8E6DC)
internal val Ink = Color(0xFF141413)
internal val Ink2 = Color(0xFF3D3D3A)
internal val MutedInk = Color(0xFF5E5D59)
internal val PaperLine = Color(0xFFDEDCD2)
internal val ControlBorder = Color(0xFFB0AEA5)
internal val Accent = Color(0xFFC96442)
internal val AccentActive = Color(0xFFA9502F)
internal val DangerInk = Color(0xFFB53333)
internal val StatusInk = Color(0xFF476044)

internal val PhoneColorScheme = lightColorScheme(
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

internal val NumberStyle = TextStyle(fontFeatureSettings = "tnum")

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
    val Sign = strokeIcon(
        "Sign",
        circlePath(12f, 14f, 10f),
        "M7 10.5h10",
        "M5.5 16.5q1.625-1.6 3.25 0t3.25 0t3.25 0t3.25 0",
        width = 24,
        height = 28,
        strokeWidth = 2.2f,
    )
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
        Icon(
            imageVector = AppIcons.Sign,
            contentDescription = null,
            tint = Accent,
            modifier = Modifier.size(width = 24.dp, height = 28.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "tidemark",
            fontFamily = FontFamily.Serif,
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.5).sp,
            color = Ink,
        )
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
        Text(
            text = title,
            fontFamily = FontFamily.Serif,
            fontSize = 32.sp,
            fontWeight = FontWeight.Medium,
            color = Ink,
        )
        Text(text = subtitle, fontSize = 16.sp, lineHeight = 26.sp, color = MutedInk)
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text = text,
        fontFamily = FontFamily.Serif,
        fontSize = 25.sp,
        fontWeight = FontWeight.Medium,
        color = Ink,
    )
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
internal fun UsageMeter(percent: Int, fill: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape)
            .background(SurfaceWarm),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(percent.coerceIn(0, 100) / 100f)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(fill),
        )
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
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(48.dp),
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Ink,
            contentColor = SurfaceCream,
            disabledContainerColor = Ink2,
            disabledContentColor = SurfaceCream,
        ),
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ControlBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SurfaceCream,
            contentColor = Ink,
        ),
    ) {
        Text(text = text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun DangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = DangerInk,
            contentColor = SurfaceCream,
        ),
    ) {
        Text(text = text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun TextAction(
    text: String,
    onClick: () -> Unit,
    color: Color = Ink,
    trailingIcon: ImageVector? = null,
) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Text(text = text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = color)
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(imageVector = trailingIcon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        }
    }
}

/** Styled switch: warm track when off, ink track when on. */
@Composable
internal fun AppToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 28.dp)
            .clip(CircleShape)
            .background(if (checked) Ink2 else SurfaceWarm)
            .border(1.dp, if (checked) Ink2 else ControlBorder, CircleShape)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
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
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Ink)
            Text(text = helper, fontSize = 14.sp, lineHeight = 21.sp, color = MutedInk)
        }
        Spacer(modifier = Modifier.width(16.dp))
        AppToggle(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun CenteredNote(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth(),
        fontSize = 12.sp,
        lineHeight = 18.sp,
        color = MutedInk,
        textAlign = TextAlign.Center,
    )
}
