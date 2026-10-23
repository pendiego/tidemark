package io.github.pendiego.tidemark.wear

import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.degrees
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.DimensionBuilders.wrap
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture

/** One reading of the Tile: a provider window and the ring it owns. */
private data class TileReading(
    val name: String,
    val icon: String,
    val percent: Int,
    val window: String,
    val reset: String,
    val stale: Boolean,
)

class UsageTileService : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        return CallbackToFutureAdapter.getFuture { completer ->
            val store = WearSnapshotStore(this)
            completer.set(buildTile(store.read(), store.readCodex()))
            "usage-tile"
        }
    }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> {
        return CallbackToFutureAdapter.getFuture { completer ->
            completer.set(
                ResourceBuilders.Resources.Builder()
                    .setVersion(RESOURCES_VERSION)
                    .addIdToImageMapping(ICON_CLAUDE, drawableImage(R.drawable.ic_brand_claude))
                    .addIdToImageMapping(ICON_CODEX, drawableImage(R.drawable.ic_brand_codex))
                    .build(),
            )
            "usage-tile-resources"
        }
    }

    private fun drawableImage(resId: Int): ResourceBuilders.ImageResource =
        ResourceBuilders.ImageResource.Builder()
            .setAndroidResourceByResId(
                ResourceBuilders.AndroidImageResourceByResId.Builder().setResourceId(resId).build(),
            )
            .build()

    private fun buildTile(snapshot: WearSnapshot, codex: CodexWear): TileBuilders.Tile =
        TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(tileContent(snapshot, codex)))
            // Data pushes call requestUpdate; this only keeps the locally computed countdown current.
            .setFreshnessIntervalMillis(5 * 60_000L)
            .build()

    private fun tileContent(snapshot: WearSnapshot, codex: CodexWear): LayoutElement {
        val now = System.currentTimeMillis()
        val showClaude = snapshot.hasUsage
        val showCodex = codex.signedIn && codex.hasUsage
        // Codex owns the inner ring once connected; otherwise Claude's week takes it (the Tile setting).
        val readings = buildList {
            if (showClaude) {
                add(
                    TileReading(
                        "Claude", ICON_CLAUDE, snapshot.fiveHourPercent,
                        getString(R.string.window_5h), snapshot.fiveHourReset(now), snapshot.isStale(now),
                    ),
                )
            }
            if (showCodex) {
                add(
                    TileReading(
                        "Codex", ICON_CODEX, codex.fiveHourPercent, getString(R.string.window_5h),
                        countdownLabel(codex.fiveHourResetAt, "--", now), codex.isStale(now),
                    ),
                )
            } else if (showClaude && snapshot.tileShowsSevenDay) {
                add(
                    TileReading(
                        "Claude", ICON_CLAUDE, snapshot.sevenDayPercent, getString(R.string.window_7d),
                        snapshot.sevenDayReset(now), stale = false,
                    ),
                )
            }
        }

        val root = LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(tileModifiers())
        readings.getOrNull(0)?.let {
            root.addContent(ring(COLOR_TRACK, 100, OUTER_PADDING, OUTER_THICKNESS))
            root.addContent(ring(COLOR_ACCENT, it.percent, OUTER_PADDING, OUTER_THICKNESS))
        }
        readings.getOrNull(1)?.let {
            root.addContent(ring(COLOR_TRACK, 100, INNER_PADDING, INNER_THICKNESS))
            root.addContent(ring(COLOR_SURFACE, it.percent, INNER_PADDING, INNER_THICKNESS))
        }
        val content = when (readings.size) {
            0 -> column(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER) {
                addContent(text(getString(R.string.tile_setup_phone), 15f, COLOR_SURFACE, LayoutElementBuilders.FONT_WEIGHT_MEDIUM))
                addContent(text(getString(R.string.tile_open_phone), 12f, COLOR_SECONDARY_TEXT))
            }
            1 -> singleReading(readings[0], claudeMissing = !showClaude)
            else -> column(LayoutElementBuilders.HORIZONTAL_ALIGN_START, width = CONTENT_WIDTH) {
                readings.forEachIndexed { index, reading ->
                    if (index > 0) addContent(divider())
                    addContent(readingRow(reading))
                }
            }
        }
        return root.addContent(content).build()
    }

    /** Two readings: name left, percent right, window and countdown underneath. */
    private fun readingRow(reading: TileReading): LayoutElement =
        column(LayoutElementBuilders.HORIZONTAL_ALIGN_START, width = CONTENT_WIDTH) {
            addContent(
                LayoutElementBuilders.Row.Builder()
                    .setWidth(expand())
                    .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                    .addContent(
                        LayoutElementBuilders.Box.Builder()
                            .setWidth(expand())
                            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_START)
                            .addContent(brand(reading, 14f))
                            .build(),
                    )
                    .addContent(percent(reading.percent, 26f))
                    .build(),
            )
            addContent(text(caption(reading), 11f, COLOR_SECONDARY_TEXT, align = LayoutElementBuilders.TEXT_ALIGN_START))
            if (reading.stale) addContent(text(getString(R.string.wear_stale), 10f, COLOR_META, align = LayoutElementBuilders.TEXT_ALIGN_START))
        }

    /** One reading: everything centred with a large number. */
    private fun singleReading(reading: TileReading, claudeMissing: Boolean): LayoutElement =
        column(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER) {
            addContent(brand(reading, 15f))
            addContent(percent(reading.percent, 40f))
            addContent(text(caption(reading), 12f, COLOR_SECONDARY_TEXT))
            if (reading.stale) addContent(text(getString(R.string.wear_stale), 10f, COLOR_META))
            // Codex works without a Claude token; say Claude is not set up.
            if (claudeMissing) addContent(text(getString(R.string.tile_claude_missing), 10f, COLOR_META))
        }

    private fun caption(reading: TileReading): String =
        if (reading.reset == "--") {
            reading.window
        } else {
            val reset = if (reading.reset == RESET_AWAITING) getString(R.string.renewal_awaiting) else reading.reset
            "${reading.window} · $reset"
        }

    private fun brand(reading: TileReading, size: Float): LayoutElement {
        val icon = LayoutElementBuilders.Image.Builder()
            .setResourceId(reading.icon)
            .setWidth(dp(size + 2f))
            .setHeight(dp(size + 2f))
            .apply {
                // The Codex mark is dark ink; it needs to read on the dark face.
                if (reading.icon == ICON_CODEX) {
                    setColorFilter(LayoutElementBuilders.ColorFilter.Builder().setTint(argb(COLOR_SURFACE)).build())
                }
            }
            .build()
        return LayoutElementBuilders.Row.Builder()
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(icon)
            .addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(5f)).build())
            .addContent(text(reading.name, size, COLOR_SURFACE, LayoutElementBuilders.FONT_WEIGHT_MEDIUM))
            .build()
    }

    /** "36%" with a smaller percent sign, like the app. */
    private fun percent(value: Int, size: Float): LayoutElement =
        LayoutElementBuilders.Spannable.Builder()
            .addSpan(span(value.toString(), size, LayoutElementBuilders.FONT_WEIGHT_BOLD))
            .addSpan(span("%", size / 2, LayoutElementBuilders.FONT_WEIGHT_MEDIUM))
            .setMaxLines(1)
            .build()

    private fun span(value: String, size: Float, weight: Int): LayoutElementBuilders.SpanText =
        LayoutElementBuilders.SpanText.Builder()
            .setText(value)
            .setFontStyle(fontStyle(size, COLOR_SURFACE, weight))
            .build()

    private fun divider(): LayoutElement =
        LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(dp(17f))
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(
                LayoutElementBuilders.Box.Builder()
                    .setWidth(expand())
                    .setHeight(dp(1f))
                    .setModifiers(
                        ModifiersBuilders.Modifiers.Builder()
                            .setBackground(ModifiersBuilders.Background.Builder().setColor(argb(COLOR_DIVIDER)).build())
                            .build(),
                    )
                    .build(),
            )
            .build()

    private fun ring(color: Int, percent: Int, paddingDp: Float, thicknessDp: Float): LayoutElement {
        val sweep = 360f * percent.coerceIn(0, 100) / 100f
        return LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setPadding(ModifiersBuilders.Padding.Builder().setAll(dp(paddingDp)).build())
                    .build(),
            )
            .addContent(
                LayoutElementBuilders.Arc.Builder()
                    .setAnchorAngle(degrees(0f))
                    .setAnchorType(LayoutElementBuilders.ARC_ANCHOR_START)
                    .addContent(
                        LayoutElementBuilders.ArcLine.Builder()
                            .setLength(degrees(sweep))
                            .setThickness(dp(thicknessDp))
                            .setColor(argb(color))
                            // Round caps on a 0% sweep would still paint a dot; full tracks need no caps.
                            .setStrokeCap(
                                if (sweep in 1f..359f) LayoutElementBuilders.STROKE_CAP_ROUND else LayoutElementBuilders.STROKE_CAP_BUTT,
                            )
                            .build(),
                    )
                    .build(),
            )
            .build()
    }

    private fun tileModifiers(): ModifiersBuilders.Modifiers =
        ModifiersBuilders.Modifiers.Builder()
            .setBackground(ModifiersBuilders.Background.Builder().setColor(argb(COLOR_BACKGROUND)).build())
            // Tapping the Tile opens the full app (swipe there for Codex details).
            .setClickable(
                ModifiersBuilders.Clickable.Builder()
                    .setId("open_app")
                    .setOnClick(
                        ActionBuilders.LaunchAction.Builder()
                            .setAndroidActivity(
                                ActionBuilders.AndroidActivity.Builder()
                                    .setPackageName(packageName)
                                    .setClassName(WearMainActivity::class.java.name)
                                    .build(),
                            )
                            .build(),
                    )
                    .build(),
            )
            .build()

    private fun column(
        alignment: Int,
        width: Float? = null,
        content: LayoutElementBuilders.Column.Builder.() -> Unit,
    ): LayoutElement =
        LayoutElementBuilders.Column.Builder()
            .setWidth(width?.let { dp(it) } ?: wrap())
            .setHorizontalAlignment(alignment)
            .apply(content)
            .build()

    private fun text(
        value: String,
        size: Float,
        color: Int,
        weight: Int = LayoutElementBuilders.FONT_WEIGHT_NORMAL,
        align: Int = LayoutElementBuilders.TEXT_ALIGN_CENTER,
    ): LayoutElement =
        LayoutElementBuilders.Text.Builder()
            .setText(value)
            .setFontStyle(fontStyle(size, color, weight))
            .setMaxLines(1)
            .setMultilineAlignment(align)
            .setOverflow(LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE)
            .build()

    private fun fontStyle(size: Float, color: Int, weight: Int): LayoutElementBuilders.FontStyle =
        LayoutElementBuilders.FontStyle.Builder()
            .setSize(sp(size))
            .setColor(argb(color))
            .setWeight(weight)
            .build()

    companion object {
        private const val RESOURCES_VERSION = "8"
        private const val ICON_CLAUDE = "brand_claude"
        private const val ICON_CODEX = "brand_codex"
        private const val COLOR_BACKGROUND = 0xFF141413.toInt()
        private const val COLOR_ACCENT = 0xFFC96442.toInt()
        private const val COLOR_SURFACE = 0xFFFAF9F5.toInt()
        private const val COLOR_TRACK = 0xFF3D3D3A.toInt()
        private const val COLOR_SECONDARY_TEXT = 0xFFE8E6DC.toInt()
        private const val COLOR_META = 0xFF87867F.toInt()
        private const val COLOR_DIVIDER = 0xFF5E5D59.toInt()
        // Full rings from 12 o'clock, outer = first reading, inner = second (prototype .wear-tile).
        private const val OUTER_PADDING = 6f
        private const val OUTER_THICKNESS = 7f
        private const val INNER_PADDING = 18f
        private const val INNER_THICKNESS = 4f
        private const val CONTENT_WIDTH = 146f
    }
}
