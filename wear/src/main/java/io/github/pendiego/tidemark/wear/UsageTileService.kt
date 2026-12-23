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
import io.github.pendiego.tidemark.brand.R as BrandR

private data class TileReading(
    val name: String,
    val provider: String,
    val window: WearWindow,
    val caption: String,
) {
    val percent: Int get() = window.percent
}

internal fun tileReadings(slots: List<WearAccount>, showSecondWindow: Boolean): List<Pair<WearAccount, WearWindow>> {
    if (slots.size == 1 && showSecondWindow && slots[0].windows.size > 1) {
        val account = slots[0]
        return listOf(account to account.windows.first(), account to account.windows.drop(1).maxBy { it.percent })
    }
    return slots.map { it to it.windows.headline() }
}

class UsageTileService : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        return CallbackToFutureAdapter.getFuture { completer ->
            val store = WearSnapshotStore(this)
            completer.set(
                buildTile(
                    store.readAccounts().slots(),
                    store.preferences(),
                    requestParams.deviceConfiguration.screenWidthDp,
                ),
            )
            "usage-tile"
        }
    }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> {
        return CallbackToFutureAdapter.getFuture { completer ->
            completer.set(
                ResourceBuilders.Resources.Builder()
                    .setVersion(RESOURCES_VERSION)
                    .addIdToImageMapping(ICON_CLAUDE, drawableImage(BrandR.drawable.ic_brand_claude))
                    .addIdToImageMapping(ICON_CODEX, drawableImage(BrandR.drawable.ic_brand_codex))
                    .addIdToImageMapping(ICON_OPENCODE, drawableImage(BrandR.drawable.ic_brand_opencode))
                    .addIdToImageMapping(ICON_COPILOT, drawableImage(BrandR.drawable.ic_brand_copilot))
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

    private fun buildTile(
        accounts: List<WearAccount>,
        preferences: WearPreferences,
        screenWidthDp: Int,
    ): TileBuilders.Tile =
        TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(tileContent(accounts, preferences, screenWidthDp)))
            // Data pushes call requestUpdate; this only keeps the locally computed countdown current.
            .setFreshnessIntervalMillis(5 * 60_000L)
            .build()

    private fun tileContent(
        accounts: List<WearAccount>,
        preferences: WearPreferences,
        screenWidthDp: Int,
    ): LayoutElement {
        val now = System.currentTimeMillis()
        val readings = tileReadings(accounts, preferences.tileShowsSevenDay).map { (account, window) ->
            tileReading(account, window, now)
        }

        val wide = screenWidthDp >= 225
        val contentWidth = if (wide) 146f else 116f
        val percentSize = if (wide) 26f else 22f
        val dividerHeight = if (wide) 17f else 9f

        val root = LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(tileModifiers())
        if (readings.size <= 2) {
            readings.getOrNull(0)?.let {
                root.addContent(ring(getColor(BrandR.color.dark_surface_warm), 100, OUTER_PADDING, OUTER_THICKNESS))
                root.addContent(ring(ringColor(it.percent, outer = true), it.percent, OUTER_PADDING, OUTER_THICKNESS))
            }
            readings.getOrNull(1)?.let {
                root.addContent(ring(getColor(BrandR.color.dark_surface_warm), 100, INNER_PADDING, INNER_THICKNESS))
                root.addContent(ring(ringColor(it.percent, outer = false), it.percent, INNER_PADDING, INNER_THICKNESS))
            }
        }
        val content = when (readings.size) {
            0 -> column(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER) {
                addContent(text(getString(R.string.tile_setup_phone), 15f, getColor(BrandR.color.dark_ink), LayoutElementBuilders.FONT_WEIGHT_MEDIUM))
                addContent(text(getString(R.string.tile_open_phone), 12f, getColor(BrandR.color.dark_ink2)))
            }
            1 -> singleReading(readings[0])
            2 -> column(LayoutElementBuilders.HORIZONTAL_ALIGN_START, width = contentWidth) {
                readings.forEachIndexed { index, reading ->
                    if (index > 0) addContent(divider(dividerHeight))
                    addContent(readingRow(reading, index, contentWidth, percentSize))
                }
            }
            else -> overviewGrid(readings, overviewSize(screenWidthDp))
        }
        return root.addContent(content).build()
    }

    private fun tileReading(account: WearAccount, window: WearWindow, now: Long): TileReading = TileReading(
        name = account.label,
        provider = account.provider,
        window = window,
        caption = windowCaption(window, account.isStale(now), now),
    )

    private fun overviewGrid(readings: List<TileReading>, size: OverviewSize): LayoutElement =
        column(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER) {
            readings.chunked(2).forEachIndexed { rowIndex, row ->
                if (rowIndex > 0) {
                    addContent(LayoutElementBuilders.Spacer.Builder().setHeight(dp(size.gap)).build())
                }
                addContent(
                    LayoutElementBuilders.Row.Builder()
                        .setWidth(wrap())
                        .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                        .apply {
                            row.forEachIndexed { index, reading ->
                                if (index > 0) {
                                    addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(size.gap)).build())
                                }
                                addContent(overviewCell(reading, size))
                            }
                        }
                        .build(),
                )
            }
        }

    private fun overviewCell(reading: TileReading, size: OverviewSize): LayoutElement {
        val window = reading.window
        val arcColor = getColor(windowColorRes(window.kind, reading.percent))
        val track = getColor(BrandR.color.dark_surface_warm)
        val percentColor = getColor(if (reading.percent >= HIGH_USAGE_PERCENT) BrandR.color.dark_danger_ink else BrandR.color.dark_ink)
        val labelColor = getColor(BrandR.color.dark_ink2)
        val ringBox = LayoutElementBuilders.Box.Builder()
            .setWidth(dp(size.ring))
            .setHeight(dp(size.ring))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(ring(track, 100, 0f, 5f))
            .addContent(ring(arcColor, reading.percent, 0f, 5f))
            .addContent(providerIcon(reading.provider, size.icon))
            .build()
        return LayoutElementBuilders.Column.Builder()
            .setWidth(dp(size.cell))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setSemantics(
                        ModifiersBuilders.Semantics.Builder()
                            .setContentDescription(usageDescription(reading.name, listOf(window)))
                            .build(),
                    )
                    .build(),
            )
            .addContent(ringBox)
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(dp(2f)).build())
            .addContent(
                LayoutElementBuilders.Row.Builder()
                    .setWidth(wrap())
                    .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                    .addContent(text(windowShortLabel(window.kind), 12f, labelColor))
                    .addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(3f)).build())
                    .addContent(text("${reading.percent}%", 14f, percentColor, LayoutElementBuilders.FONT_WEIGHT_MEDIUM))
                    .build(),
            )
            .build()
    }

    private fun ringColor(percent: Int, outer: Boolean): Int = when {
        percent >= HIGH_USAGE_PERCENT -> getColor(BrandR.color.dark_danger_ink)
        outer -> getColor(BrandR.color.dark_accent)
        else -> getColor(BrandR.color.dark_ink2)
    }

    private fun percentColor(percent: Int, outer: Boolean): Int = when {
        percent >= HIGH_USAGE_PERCENT -> getColor(BrandR.color.dark_danger_ink)
        outer -> getColor(BrandR.color.dark_accent)
        else -> getColor(BrandR.color.dark_ink)
    }

    private fun readingRow(
        reading: TileReading,
        index: Int,
        contentWidth: Float,
        percentSize: Float,
    ): LayoutElement =
        column(LayoutElementBuilders.HORIZONTAL_ALIGN_START, width = contentWidth) {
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
                    .addContent(percent(reading.percent, percentSize, percentColor(reading.percent, outer = index == 0)))
                    .build(),
            )
            addContent(text(reading.caption, 12f, getColor(BrandR.color.dark_ink2), align = LayoutElementBuilders.TEXT_ALIGN_START))
        }

    /** One reading: everything centred with a large number. */
    private fun singleReading(reading: TileReading): LayoutElement =
        column(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER) {
            addContent(brand(reading, 15f))
            addContent(percent(reading.percent, 40f, percentColor(reading.percent, outer = true)))
            addContent(text(reading.caption, 12f, getColor(BrandR.color.dark_ink2)))
        }

    private fun brand(reading: TileReading, size: Float): LayoutElement {
        val ink = getColor(BrandR.color.dark_ink)
        return LayoutElementBuilders.Row.Builder()
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(providerIcon(reading.provider, size + 2f))
            .addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(5f)).build())
            .addContent(text(reading.name, size, ink, LayoutElementBuilders.FONT_WEIGHT_MEDIUM))
            .build()
    }

    private fun providerIcon(provider: String, size: Float): LayoutElementBuilders.Image {
        val ink = getColor(BrandR.color.dark_ink)
        return LayoutElementBuilders.Image.Builder()
            .setResourceId(provider)
            .setWidth(dp(size))
            .setHeight(dp(size))
            .apply {
                if (provider != ICON_CLAUDE) {
                    setColorFilter(LayoutElementBuilders.ColorFilter.Builder().setTint(argb(ink)).build())
                }
            }
            .build()
    }

    /** "36%" with a smaller percent sign, like the app. */
    private fun percent(value: Int, size: Float, color: Int): LayoutElement =
        LayoutElementBuilders.Spannable.Builder()
            .addSpan(span(value.toString(), size, LayoutElementBuilders.FONT_WEIGHT_BOLD, color))
            .addSpan(span("%", size / 2, LayoutElementBuilders.FONT_WEIGHT_MEDIUM, color))
            .setMaxLines(1)
            .build()

    private fun span(value: String, size: Float, weight: Int, color: Int): LayoutElementBuilders.SpanText =
        LayoutElementBuilders.SpanText.Builder()
            .setText(value)
            .setFontStyle(fontStyle(size, color, weight))
            .build()

    private fun divider(heightDp: Float): LayoutElement =
        LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(dp(heightDp))
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(
                LayoutElementBuilders.Box.Builder()
                    .setWidth(expand())
                    .setHeight(dp(1f))
                    .setModifiers(
                        ModifiersBuilders.Modifiers.Builder()
                            .setBackground(
                                ModifiersBuilders.Background.Builder()
                                    .setColor(argb(getColor(BrandR.color.dark_paper_line)))
                                    .build(),
                            )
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
            .setBackground(
                ModifiersBuilders.Background.Builder()
                    .setColor(argb(getColor(R.color.wear_bg)))
                    .build(),
            )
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
        private const val RESOURCES_VERSION = "10"
        private const val ICON_CLAUDE = "claude"
        private const val ICON_CODEX = "codex"
        private const val ICON_OPENCODE = "opencode"
        private const val ICON_COPILOT = "copilot"
        // Full rings from 12 o'clock, outer = first reading, inner = second (prototype .wear-tile).
        private const val OUTER_PADDING = 6f
        private const val OUTER_THICKNESS = 7f
        private const val INNER_PADDING = 18f
        private const val INNER_THICKNESS = 4f
    }
}
