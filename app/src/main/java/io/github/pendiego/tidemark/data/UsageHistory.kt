package io.github.pendiego.tidemark.data

import android.content.Context
import android.util.AtomicFile
import io.github.pendiego.tidemark.WindowKind
import io.github.pendiego.tidemark.WindowUsage
import io.github.pendiego.tidemark.elapsed
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

internal data class UsageSample(
    val at: Long,
    val fiveHourPercent: Int,
    val sevenDayPercent: Int,
    val fiveHourResetAt: Long,
    val sevenDayResetAt: Long,
)

/** Usage samples of one account, one CSV line each; times in epoch seconds. */
class UsageHistory(context: Context, accountId: String) {
    private val file = File(context.applicationContext.filesDir, "history_$accountId.csv")
    private val atomicFile = AtomicFile(file)

    internal fun record(sample: UsageSample) = synchronized(LOCK) {
        // A disk failure must not fail the usage refresh.
        runCatching {
            val text = readText()
            val samples = parseHistory(text.lines())
            val last = samples.lastOrNull()
            if (last != null && last.repeats(sample)) return@runCatching
            val cutoff = sample.at - KEEP_SECONDS
            if (samples.isNotEmpty() && samples.first().at < cutoff) {
                rewrite(samples.filter { it.at >= cutoff } + sample)
            } else {
                // An interrupted write leaves no newline; start a fresh line so only the torn one is lost.
                val separator = if (text.isEmpty() || text.endsWith("\n")) "" else "\n"
                file.appendText(separator + sample.line())
            }
        }
        Unit
    }

    internal fun read(): List<UsageSample> = synchronized(LOCK) {
        runCatching { parseHistory(readText().lines()) }.getOrDefault(emptyList())
    }

    fun clear() = synchronized(LOCK) { atomicFile.delete() }

    /** Goes through AtomicFile so an interrupted rewrite is recovered. */
    private fun readText(): String =
        try {
            atomicFile.openRead().bufferedReader().use { it.readText() }
        } catch (e: java.io.FileNotFoundException) {
            ""
        }

    private fun rewrite(samples: List<UsageSample>) {
        val stream = atomicFile.startWrite()
        try {
            stream.write(samples.joinToString("") { it.line() }.toByteArray())
            atomicFile.finishWrite(stream)
        } catch (e: Exception) {
            atomicFile.failWrite(stream)
            throw e
        }
    }

    private fun UsageSample.line() = "$at,$fiveHourPercent,$sevenDayPercent,$fiveHourResetAt,$sevenDayResetAt\n"

    private companion object {
        // The UI and the alarm receiver both record.
        val LOCK = Any()
        const val KEEP_SECONDS = 15 * 86_400L
    }
}

/** Reset times drift a little between responses; a new window moves them by about its whole length. */
internal fun sameWindow(resetA: Long, resetB: Long, kind: WindowKind): Boolean =
    abs(resetA - resetB) < kind.seconds / 2

private fun UsageSample.repeats(next: UsageSample): Boolean =
    fiveHourPercent == next.fiveHourPercent && sevenDayPercent == next.sevenDayPercent &&
        sameWindow(fiveHourResetAt, next.fiveHourResetAt, WindowKind.FiveHour) &&
        sameWindow(sevenDayResetAt, next.sevenDayResetAt, WindowKind.SevenDay)

/** Skips anything that is not five numbers, such as an interrupted write. */
internal fun parseHistory(lines: List<String>): List<UsageSample> = lines.mapNotNull { line ->
    val fields = line.split(',').map { it.toLongOrNull() ?: return@mapNotNull null }
    if (fields.size != 5) return@mapNotNull null
    UsageSample(fields[0], fields[1].toInt(), fields[2].toInt(), fields[3], fields[4])
}

/** [points] of the 7-day limit spent on [date]; null when there is no data yet. */
internal data class DaySpend(val date: LocalDate, val points: Int?)

/** The 14 days ending [today], oldest first. */
internal fun dailySpend(samples: List<UsageSample>, today: LocalDate, zone: ZoneId): List<DaySpend> {
    fun day(at: Long) = Instant.ofEpochSecond(at).atZone(zone).toLocalDate()
    val spent = mutableMapOf<LocalDate, Int>()
    samples.zipWithNext { a, b ->
        val points = if (sameWindow(a.sevenDayResetAt, b.sevenDayResetAt, WindowKind.SevenDay)) {
            maxOf(0, b.sevenDayPercent - a.sevenDayPercent)
        } else {
            b.sevenDayPercent
        }
        spent.merge(day(b.at), points, Int::plus)
    }
    val firstDay = samples.firstOrNull()?.let { day(it.at) }
    return (13L downTo 0L).map { back ->
        val date = today.minusDays(back)
        DaySpend(date, if (firstDay == null || date < firstDay) null else spent[date] ?: 0)
    }
}

/** (time fraction, usage fraction) points of the current window, from its start to [now]. */
internal fun windowCurve(window: WindowUsage, samples: List<UsageSample>, now: Long): List<Pair<Float, Float>> {
    val elapsed = window.elapsed(now) ?: return emptyList()
    val start = window.resetAt - window.kind.seconds
    fun fraction(percent: Int) = (percent / 100f).coerceIn(0f, 1f)
    val recorded = samples.mapNotNull { sample ->
        val (percent, resetAt) = when (window.kind) {
            WindowKind.FiveHour -> sample.fiveHourPercent to sample.fiveHourResetAt
            WindowKind.SevenDay -> sample.sevenDayPercent to sample.sevenDayResetAt
        }
        if (sample.at !in start..now || !sameWindow(resetAt, window.resetAt, window.kind)) return@mapNotNull null
        (sample.at - start).toFloat() / window.kind.seconds to fraction(percent)
    }
    return listOf(0f to 0f) + recorded + (elapsed to fraction(window.percent))
}
