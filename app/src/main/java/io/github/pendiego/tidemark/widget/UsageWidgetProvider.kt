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
import io.github.pendiego.tidemark.clockLabel
import io.github.pendiego.tidemark.data.AccountUsage
import io.github.pendiego.tidemark.data.HIGH_USAGE_PERCENT
import io.github.pendiego.tidemark.data.UsageRefreshScheduler
import io.github.pendiego.tidemark.data.accountUsages
import io.github.pendiego.tidemark.icon
import io.github.pendiego.tidemark.isToday
import io.github.pendiego.tidemark.pace
import java.time.Instant

private class WindowViews(val label: Int, val percent: Int, val progress: Int, val reset: Int)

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

private enum class WidgetSize(val layout: Int, val width: Float, val height: Float) {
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

        private fun buildViews(context: Context, size: WidgetSize, usages: List<AccountUsage>, now: Long): RemoteViews {
            val slots = usages.filter { it.slotted }
            val shown = slots.filter { it.signedIn }.ifEmpty { slots.take(1) }
            val second = shown.getOrNull(1)
            return RemoteViews(context.packageName, size.layout).apply {
                bindBlock(context, size, firstBlock, shown.getOrNull(0), shown = true, now)
                bindBlock(context, size, secondBlock, second, shown = second != null, now)
                setViewVisibility(R.id.widget_second_divider, visibleIf(second != null))
                setOnClickPendingIntent(android.R.id.background, launchIntent(context))
            }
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

/** Fills one feature block, or replaces its meters with a single note when it has no data. */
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
    val data = windows.firstOrNull()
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

private fun RemoteViews.bindWindow(context: Context, size: WidgetSize, ids: WindowViews, window: WindowUsage, now: Long) {
    val pace = window.pace(now)
    val label = context.getString(window.kind.label)
    setTextViewText(ids.label, label)
    setTextViewText(ids.percent, "${window.percent}%")
    setProgressBar(ids.progress, 100, window.percent.coerceIn(0, 100), false)
    setContentDescription(ids.progress, label)
    setTextViewText(ids.reset, resetText(context, size, window, pace, now))
    setTextColorRes(context, ids.percent, if (window.percent >= HIGH_USAGE_PERCENT) R.color.danger_ink else R.color.ink)
    setTextColorRes(context, ids.reset, if (pace is Pace.RunsOut) R.color.danger_ink else R.color.muted_ink)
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
