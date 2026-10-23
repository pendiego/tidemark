package io.github.pendiego.tidemark.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import io.github.pendiego.tidemark.MainActivity
import io.github.pendiego.tidemark.R
import io.github.pendiego.tidemark.data.Provider
import io.github.pendiego.tidemark.data.UsageRefreshScheduler
import io.github.pendiego.tidemark.data.accountUsages
import io.github.pendiego.tidemark.Renewal
import io.github.pendiego.tidemark.renewal

/** Views of one provider block in the widget layout; the Claude and Codex blocks share their shape. */
private class WidgetBlock(
    val metrics: Int,
    val note: Int,
    val fiveLabel: Int,
    val fivePercent: Int,
    val fiveProgress: Int,
    val fiveReset: Int,
    val sevenLabel: Int,
    val sevenPercent: Int,
    val sevenProgress: Int,
    val sevenReset: Int,
)

private val claudeBlock = WidgetBlock(
    metrics = R.id.widget_claude_metrics,
    note = R.id.widget_claude_note,
    fiveLabel = R.id.widget_claude_five_label,
    fivePercent = R.id.widget_claude_five_percent,
    fiveProgress = R.id.widget_claude_five_progress,
    fiveReset = R.id.widget_claude_five_reset,
    sevenLabel = R.id.widget_claude_seven_label,
    sevenPercent = R.id.widget_claude_seven_percent,
    sevenProgress = R.id.widget_claude_seven_progress,
    sevenReset = R.id.widget_claude_seven_reset,
)

private val codexBlock = WidgetBlock(
    metrics = R.id.widget_codex_metrics,
    note = R.id.widget_codex_note,
    fiveLabel = R.id.widget_codex_five_label,
    fivePercent = R.id.widget_codex_five_percent,
    fiveProgress = R.id.widget_codex_five_progress,
    fiveReset = R.id.widget_codex_five_reset,
    sevenLabel = R.id.widget_codex_seven_label,
    sevenPercent = R.id.widget_codex_seven_percent,
    sevenProgress = R.id.widget_codex_seven_progress,
    sevenReset = R.id.widget_codex_seven_reset,
)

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
            val claude = usages.firstOrNull { it.active && it.account.provider == Provider.Claude }
            val codex = usages.firstOrNull { it.active && it.account.provider == Provider.Codex }
            val views = RemoteViews(context.packageName, R.layout.usage_widget).apply {
                setTextViewText(R.id.widget_claude_title, claude?.account?.label ?: Provider.Claude.title)
                bindBlock(
                    context = context,
                    block = claudeBlock,
                    fivePercent = claude?.fiveHourPercent ?: 0,
                    sevenPercent = claude?.sevenDayPercent ?: 0,
                    fiveResetAt = claude?.fiveHourResetAt ?: 0L,
                    sevenResetAt = claude?.sevenDayResetAt ?: 0L,
                    note = if (claude?.hasUsage == true) null else context.getString(R.string.widget_set_up),
                )

                val codexVisible = if (codex?.signedIn == true) View.VISIBLE else View.GONE
                setViewVisibility(R.id.widget_codex_section, codexVisible)
                setViewVisibility(R.id.widget_codex_divider, codexVisible)
                setTextViewText(R.id.widget_codex_title, codex?.account?.label ?: Provider.Codex.title)
                bindBlock(
                    context = context,
                    block = codexBlock,
                    fivePercent = codex?.fiveHourPercent ?: 0,
                    sevenPercent = codex?.sevenDayPercent ?: 0,
                    fiveResetAt = codex?.fiveHourResetAt ?: 0L,
                    sevenResetAt = codex?.sevenDayResetAt ?: 0L,
                    note = if (codex?.signedIn == true && !codex.hasUsage) context.getString(R.string.widget_waiting_data) else null,
                )

                setOnClickPendingIntent(R.id.widget_root, launchIntent(context))
            }
            manager.updateAppWidget(appWidgetId, views)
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

/** Fills one provider block, or replaces its meters with a single note when it has no data. */
private fun RemoteViews.bindBlock(
    context: Context,
    block: WidgetBlock,
    fivePercent: Int,
    sevenPercent: Int,
    fiveResetAt: Long,
    sevenResetAt: Long,
    note: String?,
) {
    setViewVisibility(block.metrics, if (note == null) View.VISIBLE else View.GONE)
    setViewVisibility(block.note, if (note == null) View.GONE else View.VISIBLE)
    setTextViewText(block.note, note.orEmpty())
    if (note != null) return

    setTextViewText(block.fiveLabel, context.getString(R.string.window_5h))
    setTextViewText(block.fivePercent, "$fivePercent%")
    setProgressBar(block.fiveProgress, 100, fivePercent.coerceIn(0, 100), false)
    setTextViewText(block.fiveReset, resetText(context, fiveResetAt))

    setTextViewText(block.sevenLabel, context.getString(R.string.window_7d))
    setTextViewText(block.sevenPercent, "$sevenPercent%")
    setProgressBar(block.sevenProgress, 100, sevenPercent.coerceIn(0, 100), false)
    setTextViewText(block.sevenReset, resetText(context, sevenResetAt))
}

/** "Renova em\n2d 14h"; unknown or elapsed resets wait for fresh data. */
private fun resetText(context: Context, epochSeconds: Long): String =
    when (val renewal = renewal(epochSeconds)) {
        is Renewal.In -> context.getString(R.string.widget_renews_in, renewal.remaining)
        else -> context.getString(R.string.renewal_awaiting)
    }
