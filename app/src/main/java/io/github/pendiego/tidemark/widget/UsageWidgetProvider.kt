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
import io.github.pendiego.tidemark.data.Provider
import io.github.pendiego.tidemark.data.UsageRefreshScheduler
import io.github.pendiego.tidemark.data.accountUsages
import io.github.pendiego.tidemark.isToday
import io.github.pendiego.tidemark.pace
import io.github.pendiego.tidemark.windows
import java.time.Instant

private class WindowViews(val label: Int, val percent: Int, val progress: Int, val reset: Int)

/** Views of one provider block; all layouts use the same ids and omit what does not fit. */
private class WidgetBlock(
    val provider: Provider,
    val section: Int,
    val title: Int,
    val metrics: Int,
    val note: Int,
    /** Same order as [windows]: 5 hours, then 7 days. */
    val windowViews: List<WindowViews>,
)

private val claudeBlock = WidgetBlock(
    provider = Provider.Claude,
    section = R.id.widget_claude_section,
    title = R.id.widget_claude_title,
    metrics = R.id.widget_claude_metrics,
    note = R.id.widget_claude_note,
    windowViews = listOf(
        WindowViews(
            label = R.id.widget_claude_five_label,
            percent = R.id.widget_claude_five_percent,
            progress = R.id.widget_claude_five_progress,
            reset = R.id.widget_claude_five_reset,
        ),
        WindowViews(
            label = R.id.widget_claude_seven_label,
            percent = R.id.widget_claude_seven_percent,
            progress = R.id.widget_claude_seven_progress,
            reset = R.id.widget_claude_seven_reset,
        ),
    ),
)

private val codexBlock = WidgetBlock(
    provider = Provider.Codex,
    section = R.id.widget_codex_section,
    title = R.id.widget_codex_title,
    metrics = R.id.widget_codex_metrics,
    note = R.id.widget_codex_note,
    windowViews = listOf(
        WindowViews(
            label = R.id.widget_codex_five_label,
            percent = R.id.widget_codex_five_percent,
            progress = R.id.widget_codex_five_progress,
            reset = R.id.widget_codex_five_reset,
        ),
        WindowViews(
            label = R.id.widget_codex_seven_label,
            percent = R.id.widget_codex_seven_percent,
            progress = R.id.widget_codex_seven_progress,
            reset = R.id.widget_codex_seven_reset,
        ),
    ),
)

/** One layout per size band, in dp; [Wide] is also the only one before API 31. */
private enum class WidgetSize(val layout: Int, val width: Float, val height: Float) {
    Compact(R.layout.usage_widget_compact, 110f, 100f),
    Wide(R.layout.usage_widget_wide, 270f, 100f),
    Full(R.layout.usage_widget, 270f, 230f),
}

class UsageWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        UsageRefreshScheduler(context).scheduleNext()
        appWidgetIds.forEach { appWidgetId ->
            updateWidget(context, manager, appWidgetId)
        }
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, UsageWidgetProvider::class.java)
            manager.getAppWidgetIds(component).forEach { appWidgetId ->
                updateWidget(context, manager, appWidgetId)
            }
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
            val usages = accountUsages(context)
            val now = Instant.now().epochSecond
            val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                RemoteViews(WidgetSize.entries.associate { SizeF(it.width, it.height) to buildViews(context, it, usages, now) })
            } else {
                buildViews(context, WidgetSize.Wide, usages, now)
            }
            manager.updateAppWidget(appWidgetId, views)
        }

        private fun buildViews(context: Context, size: WidgetSize, usages: List<AccountUsage>, now: Long): RemoteViews {
            val claude = usages.firstOrNull { it.active && it.account.provider == Provider.Claude }
            val codex = usages.firstOrNull { it.active && it.account.provider == Provider.Codex }
            val codexShown = codex?.signedIn == true
            // With no account at all, the Claude block stays to carry the set-up note.
            val claudeShown = !codexShown || claude?.signedIn == true
            return RemoteViews(context.packageName, size.layout).apply {
                bindBlock(context, size, claudeBlock, claude, claudeShown, now)
                bindBlock(context, size, codexBlock, codex, codexShown, now)
                setViewVisibility(R.id.widget_codex_divider, visibleIf(claudeShown && codexShown))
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

/** Fills one provider block, or replaces its meters with a single note when it has no data. */
private fun RemoteViews.bindBlock(
    context: Context,
    size: WidgetSize,
    block: WidgetBlock,
    usage: AccountUsage?,
    shown: Boolean,
    now: Long,
) {
    setViewVisibility(block.section, visibleIf(shown))
    setTextViewText(block.title, usage?.account?.label ?: block.provider.title)
    val data = usage?.takeIf { it.hasUsage }
    setViewVisibility(block.metrics, visibleIf(data != null))
    setViewVisibility(block.note, visibleIf(data == null))
    if (data == null) {
        val note = if (usage?.signedIn == true) R.string.widget_waiting_data else R.string.widget_set_up
        setTextViewText(block.note, context.getString(note))
        return
    }
    data.windows.zip(block.windowViews).forEach { (window, ids) -> bindWindow(context, size, ids, window, now) }
}

private fun RemoteViews.bindWindow(context: Context, size: WidgetSize, ids: WindowViews, window: WindowUsage, now: Long) {
    val pace = window.pace(now)
    setTextViewText(ids.label, context.getString(window.kind.label))
    setTextViewText(ids.percent, "${window.percent}%")
    setProgressBar(ids.progress, 100, window.percent.coerceIn(0, 100), false)
    setTextViewText(ids.reset, resetText(context, size, window, pace, now))
    setTextColorRes(context, ids.percent, if (window.percent >= HIGH_USAGE_PERCENT) R.color.danger_ink else R.color.ink)
    setTextColorRes(context, ids.reset, if (pace is Pace.RunsOut) R.color.danger_ink else R.color.muted_ink)
}

/** A clock time rather than a countdown, which would go stale between updates. */
private fun resetText(context: Context, size: WidgetSize, window: WindowUsage, pace: Pace, now: Long): String {
    val time = when {
        pace is Pace.RunsOut -> context.getString(R.string.widget_runs_out, clockLabel(context, pace.at, now))
        // Unknown or elapsed resets wait for fresh data.
        window.resetAt <= now -> if (size == WidgetSize.Full) context.getString(R.string.renewal_awaiting) else "--"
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
