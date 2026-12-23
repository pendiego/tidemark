package io.github.pendiego.tidemark.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import io.github.pendiego.tidemark.MainActivity
import io.github.pendiego.tidemark.Pace
import io.github.pendiego.tidemark.R
import io.github.pendiego.tidemark.WindowKind
import io.github.pendiego.tidemark.WindowUsage
import io.github.pendiego.tidemark.brand.R as BrandR
import io.github.pendiego.tidemark.clockLabel
import io.github.pendiego.tidemark.data.AccountUsage
import io.github.pendiego.tidemark.data.HIGH_USAGE_PERCENT
import io.github.pendiego.tidemark.data.UsageRefreshScheduler
import io.github.pendiego.tidemark.data.accountUsages
import io.github.pendiego.tidemark.design.colorRes
import io.github.pendiego.tidemark.design.icon
import io.github.pendiego.tidemark.headline
import io.github.pendiego.tidemark.isToday
import io.github.pendiego.tidemark.pace
import io.github.pendiego.tidemark.shortLabel
import java.time.Instant

private class WindowViews(val label: Int?, val percent: Int, val progress: Int, val reset: Int)

private class WidgetBlock(
    val section: Int,
    val title: Int,
    val icon: Int,
    val metrics: Int,
    val note: Int,
    val otherColumn: Int,
    val otherSeparator: Int,
    val windowViews: List<WindowViews>,
)

private val firstBlock = WidgetBlock(
    section = R.id.widget_first_section,
    title = R.id.widget_first_title,
    icon = R.id.widget_first_icon,
    metrics = R.id.widget_first_metrics,
    note = R.id.widget_first_note,
    otherColumn = R.id.widget_first_other_column,
    otherSeparator = R.id.widget_first_other_separator,
    windowViews = listOf(
        WindowViews(
            label = R.id.widget_first_main_label,
            percent = R.id.widget_first_main_percent,
            progress = R.id.widget_first_main_progress,
            reset = R.id.widget_first_main_reset,
        ),
        WindowViews(
            label = R.id.widget_first_other_label,
            percent = R.id.widget_first_other_percent,
            progress = R.id.widget_first_other_progress,
            reset = R.id.widget_first_other_reset,
        ),
    ),
)

private val secondBlock = WidgetBlock(
    section = R.id.widget_second_section,
    title = R.id.widget_second_title,
    icon = R.id.widget_second_icon,
    metrics = R.id.widget_second_metrics,
    note = R.id.widget_second_note,
    otherColumn = R.id.widget_second_other_column,
    otherSeparator = R.id.widget_second_other_separator,
    windowViews = listOf(
        WindowViews(
            label = R.id.widget_second_main_label,
            percent = R.id.widget_second_main_percent,
            progress = R.id.widget_second_main_progress,
            reset = R.id.widget_second_main_reset,
        ),
        WindowViews(
            label = R.id.widget_second_other_label,
            percent = R.id.widget_second_other_percent,
            progress = R.id.widget_second_other_progress,
            reset = R.id.widget_second_other_reset,
        ),
    ),
)

internal enum class WidgetSize(val layout: Int, val width: Float, val height: Float) {
    Compact(R.layout.usage_widget_compact, 110f, 100f),
    Wide(R.layout.usage_widget_wide, 270f, 100f),
    Full(R.layout.usage_widget, 270f, 230f),
}

class UsageWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        UsageRefreshScheduler(context).scheduleNext()
        draw(context, manager, appWidgetIds)
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, UsageWidgetProvider::class.java)
            draw(context, manager, manager.getAppWidgetIds(component))
        }

        private fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
            if (ids.isEmpty()) return
            val usages = accountUsages(context)
            val now = Instant.now().epochSecond
            val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                RemoteViews(WidgetSize.entries.associate { SizeF(it.width, it.height) to buildViews(context, it, usages, now) })
            } else {
                buildViews(context, WidgetSize.Wide, usages, now)
            }
            manager.updateAppWidget(ids, views)
        }

        internal fun buildViews(context: Context, size: WidgetSize, usages: List<AccountUsage>, now: Long): RemoteViews {
            val slots = usages.filter { it.slotted }
            val shown = slots.filter { it.signedIn }.ifEmpty { slots.take(1) }
            if (shown.size > 2) return buildList(context, size, shown, now)
            val second = shown.getOrNull(1)
            return RemoteViews(context.packageName, size.layout).apply {
                bindBlock(context, size, firstBlock, shown.getOrNull(0), shown = true, now)
                bindBlock(context, size, secondBlock, second, shown = second != null, now)
                setViewVisibility(R.id.widget_second_divider, visibleIf(second != null))
                setOnClickPendingIntent(android.R.id.background, launchIntent(context))
            }
        }

        private fun buildList(context: Context, size: WidgetSize, shown: List<AccountUsage>, now: Long) =
            RemoteViews(context.packageName, R.layout.usage_widget_list).apply {
                // The launcher reapplies onto the existing view: without this the rows pile up on every update.
                removeAllViews(android.R.id.background)
                shown.forEach { addView(android.R.id.background, buildRow(context, size, it, now)) }
                setOnClickPendingIntent(android.R.id.background, launchIntent(context))
            }

        private fun launchIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
            return PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}

private fun visibleIf(visible: Boolean): Int = if (visible) View.VISIBLE else View.GONE

private fun RemoteViews.bindBlock(
    context: Context,
    size: WidgetSize,
    block: WidgetBlock,
    usage: AccountUsage?,
    shown: Boolean,
    now: Long,
) {
    setViewVisibility(block.section, visibleIf(shown))
    val title = usage?.account?.label ?: context.getString(R.string.app_name)
    setImageViewResource(block.icon, usage?.account?.provider?.icon ?: R.drawable.ic_mark)
    setContentDescription(block.icon, title)
    setTextViewText(block.title, title)
    val windows = usage?.takeIf { it.hasUsage }?.windows.orEmpty()
    val data = if (size == WidgetSize.Compact && windows.isNotEmpty()) windows.headline() else windows.firstOrNull()
    setViewVisibility(block.metrics, visibleIf(data != null))
    setViewVisibility(block.note, visibleIf(data == null))
    if (data == null) {
        val note = if (usage?.signedIn == true) R.string.widget_waiting_data else R.string.widget_set_up
        setTextViewText(block.note, context.getString(note))
        return
    }
    bindWindow(context, size, block.windowViews.first(), data, now)
    val other = windows.drop(1).maxByOrNull { it.percent }
    setViewVisibility(block.otherColumn, visibleIf(other != null))
    setViewVisibility(block.otherSeparator, visibleIf(other != null))
    if (other != null) bindWindow(context, size, block.windowViews[1], other, now)
}

private val rowWindow = WindowViews(
    label = null,
    percent = R.id.widget_row_percent,
    progress = R.id.widget_row_progress,
    reset = R.id.widget_row_reset,
)

private fun buildRow(context: Context, size: WidgetSize, usage: AccountUsage, now: Long): RemoteViews {
    val full = size == WidgetSize.Full
    val layout = if (full) R.layout.usage_widget_row_full else R.layout.usage_widget_row
    return RemoteViews(context.packageName, layout).apply {
        setImageViewResource(R.id.widget_row_icon, usage.account.provider.icon)
        setContentDescription(R.id.widget_row_icon, usage.account.label)
        setTextViewText(R.id.widget_row_name, usage.account.name)
        if (size == WidgetSize.Compact) {
            setViewVisibility(R.id.widget_row_name, View.GONE)
            setViewVisibility(R.id.widget_row_reset, View.GONE)
        }
        val windows = usage.windows.takeIf { usage.hasUsage }.orEmpty()
        val data = if (windows.isEmpty()) null else windows.headline()
        if (data == null) {
            setTextViewText(R.id.widget_row_percent, "--")
            setProgressBar(R.id.widget_row_progress, 100, 0, false)
            setTextViewText(R.id.widget_row_reset, context.getString(R.string.widget_waiting_data))
        } else {
            bindWindow(context, if (full) WidgetSize.Wide else WidgetSize.Compact, rowWindow, data, now)
        }
        if (full) {
            val other = windows.filter { it != data }.maxByOrNull { it.percent }
            setViewVisibility(R.id.widget_row_other, visibleIf(other != null))
            if (other != null) {
                setTextViewText(R.id.widget_row_other, "${other.kind.shortLabel(context)} ${other.percent}%")
                val color = if (other.percent >= HIGH_USAGE_PERCENT) BrandR.color.danger_ink else BrandR.color.ink
                setTextColorRes(context, R.id.widget_row_other, color)
            }
        }
    }
}

private fun RemoteViews.bindWindow(context: Context, size: WidgetSize, ids: WindowViews, window: WindowUsage, now: Long) {
    val pace = window.pace(now)
    val label = context.getString(window.kind.label)
    ids.label?.let { setTextViewText(it, label) }
    setTextViewText(ids.percent, "${window.percent}%")
    setProgressBar(ids.progress, 100, window.percent.coerceIn(0, 100), false)
    setContentDescription(ids.progress, label)
    // Below API 31 the bar keeps the colour of its position (widget_meter_five / widget_meter_week).
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        setColorStateList(ids.progress, "setProgressTintList", window.colorRes)
    }
    setTextViewText(ids.reset, resetText(context, size, window, pace, now))
    setTextColorRes(context, ids.percent, if (window.percent >= HIGH_USAGE_PERCENT) BrandR.color.danger_ink else BrandR.color.ink)
    setTextColorRes(context, ids.reset, if (pace is Pace.RunsOut) BrandR.color.danger_ink else BrandR.color.muted_ink)
}

private fun resetText(context: Context, size: WidgetSize, window: WindowUsage, pace: Pace, now: Long): String {
    val time = when {
        pace is Pace.RunsOut -> context.getString(R.string.widget_runs_out, clockLabel(context, pace.at, now))
        window.resetAt <= now -> if (size == WidgetSize.Full && window.resetAt > 0) context.getString(R.string.renewal_awaiting) else "--"
        size == WidgetSize.Full -> context.getString(
            if (isToday(window.resetAt, now)) R.string.resets_today else R.string.resets_later,
            clockLabel(context, window.resetAt, now),
        )
        else -> clockLabel(context, window.resetAt, now)
    }
    if (size != WidgetSize.Wide) return time
    val format = when (window.kind) {
        WindowKind.FiveHour -> R.string.widget_window_5h
        WindowKind.SevenDay -> R.string.widget_window_7d
        WindowKind.Month -> R.string.widget_window_month
    }
    return context.getString(format, time)
}

private fun RemoteViews.setTextColorRes(context: Context, viewId: Int, @ColorRes color: Int) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        setColor(viewId, "setTextColor", color)
    } else {
        setTextColor(viewId, context.getColor(color))
    }
}
