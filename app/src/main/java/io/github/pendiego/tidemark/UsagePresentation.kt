package io.github.pendiego.tidemark

import android.content.Context
import android.text.format.DateUtils
import androidx.annotation.StringRes
import io.github.pendiego.tidemark.data.Account
import io.github.pendiego.tidemark.data.AccountUsage
import io.github.pendiego.tidemark.data.HIGH_USAGE_PERCENT
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

internal sealed interface Renewal {
    data object Unknown : Renewal
    data object Awaiting : Renewal
    data class In(val remaining: String) : Renewal
}

internal fun renewal(resetAt: Long, now: Long = Instant.now().epochSecond): Renewal {
    if (resetAt <= 0L) return Renewal.Unknown
    val seconds = resetAt - now
    if (seconds <= 0L) return Renewal.Awaiting
    return Renewal.In(duration(seconds))
}

internal fun duration(seconds: Long): String {
    val minutes = (seconds + 59) / 60
    val days = minutes / 1440
    val hours = (minutes % 1440) / 60
    val mins = minutes % 60
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${mins.toString().padStart(2, '0')}min"
        else -> "${mins}min"
    }
}

internal enum class WindowKind(val key: String, val seconds: Long, @StringRes val label: Int) {
    FiveHour("5h", 18_000, R.string.window_5h),
    SevenDay("7d", 604_800, R.string.window_7d),
    Month("month", 2_592_000, R.string.window_month),
}

internal fun WindowKind.shortLabel(context: Context): String =
    if (this == WindowKind.Month) context.getString(label) else key

internal data class WindowUsage(val kind: WindowKind, val percent: Int, val resetAt: Long) {
    val startAt: Long
        get() = if (kind == WindowKind.Month) {
            Instant.ofEpochSecond(resetAt).atZone(ZoneOffset.UTC).minusMonths(1).toEpochSecond()
        } else {
            resetAt - kind.seconds
        }
    val length: Long get() = resetAt - startAt
}

internal sealed interface Pace {
    data object Unknown : Pace
    data object Lasts : Pace
    data object Exhausted : Pace

    data class RunsOut(val at: Long) : Pace
}

internal fun WindowUsage.elapsed(now: Long): Float? {
    if (resetAt <= now) return null
    val gone = now - startAt
    return if (gone < 0) null else gone.toFloat() / length
}

internal fun WindowUsage.pace(now: Long): Pace {
    if (resetAt in 1..now) return Pace.Unknown
    if (percent >= 100) return Pace.Exhausted
    val elapsed = elapsed(now)
    if (elapsed == null || elapsed < 0.1f || percent == 0) return Pace.Unknown
    // shortcut: average since the window started, not the recent rate; use the history if bursts mislead.
    val start = startAt
    val end = start + (now - start) * 100 / percent
    return if (end < resetAt - length / 10) Pace.RunsOut(end) else Pace.Lasts
}

internal enum class UsageLevel { Ok, High, RunsOut, Exhausted }

internal data class CriticalWindow(val account: Account, val window: WindowUsage, val level: UsageLevel)

private fun WindowUsage.level(now: Long): UsageLevel = when {
    resetAt in 1..now -> UsageLevel.Ok
    percent >= 100 -> UsageLevel.Exhausted
    pace(now) is Pace.RunsOut -> UsageLevel.RunsOut
    percent >= HIGH_USAGE_PERCENT -> UsageLevel.High
    else -> UsageLevel.Ok
}

internal fun criticalWindow(usages: List<AccountUsage>, now: Long): CriticalWindow? = usages
    .filter { it.hasUsage }
    .flatMap { usage -> usage.windows.map { CriticalWindow(usage.account, it, it.level(now)) } }
    .filterNot { it.window.resetAt in 1..now }
    .maxWithOrNull(compareBy<CriticalWindow> { it.level }.thenBy { it.rank(now) })

private fun CriticalWindow.rank(now: Long): Long = when (level) {
    UsageLevel.Exhausted -> window.resetAt
    UsageLevel.RunsOut -> -(window.pace(now) as Pace.RunsOut).at
    else -> window.percent.toLong()
}

/** The fullest window not yet due to renew, for the Usage tab icon; null when no account has one. */
internal fun worstPercent(usages: List<AccountUsage>, now: Long): Int? = usages
    .filter { it.hasUsage }
    .flatMap { it.windows }
    .filterNot { it.resetAt in 1..now }
    .maxOfOrNull { it.percent }

internal fun isToday(epochSeconds: Long, now: Long): Boolean {
    val zone = ZoneId.systemDefault()
    return Instant.ofEpochSecond(epochSeconds).atZone(zone).toLocalDate() ==
        Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
}

internal fun clockLabel(context: Context, epochSeconds: Long, now: Long): String {
    val flags = when {
        isToday(epochSeconds, now) -> DateUtils.FORMAT_SHOW_TIME
        epochSeconds - now < 604_800 ->
            DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_WEEKDAY
        else -> DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR
    }
    return DateUtils.formatDateTime(context, epochSeconds * 1000, flags)
}

internal fun atLabel(context: Context, epochSeconds: Long, now: Long): String {
    val clock = clockLabel(context, epochSeconds, now)
    return if (isToday(epochSeconds, now)) context.getString(R.string.at_today, clock) else clock
}

internal fun List<WindowUsage>.headline(): WindowUsage =
    filter { it.percent >= HIGH_USAGE_PERCENT }.maxByOrNull { it.percent } ?: first()
