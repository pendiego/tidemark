package io.github.pendiego.tidemark.design

import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.pendiego.tidemark.R
import io.github.pendiego.tidemark.brand.R as BrandR
import io.github.pendiego.tidemark.data.Provider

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

@Composable
internal fun BrandIcon(@DrawableRes drawableRes: Int, size: Dp = 24.dp) {
    Image(
        painter = painterResource(drawableRes),
        contentDescription = null,
        modifier = Modifier.size(size),
    )
}

internal val Provider.icon: Int
    get() = when (this) {
        Provider.Claude -> BrandR.drawable.ic_brand_claude
        Provider.Codex -> BrandR.drawable.ic_brand_codex
        Provider.OpenCode -> BrandR.drawable.ic_brand_opencode
        Provider.Copilot -> BrandR.drawable.ic_brand_copilot
    }

@Composable
internal fun Wordmark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painter = painterResource(R.drawable.ic_mark), contentDescription = null, modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = "tidemark", style = MaterialTheme.typography.titleLarge, color = Ink)
    }
}
