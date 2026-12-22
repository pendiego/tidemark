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
    val monthPercent: Int = 0,
    val monthResetAt: Long = 0L,
)

internal fun usageSample(at: Long, windows: List<WindowUsage>): UsageSample {
    fun usage(kind: WindowKind): WindowUsage? = windows.firstOrNull { it.kind == kind }
    val five = usage(WindowKind.FiveHour)
    val week = usage(WindowKind.SevenDay)
    val month = usage(WindowKind.Month)
    return UsageSample(
        at = at,
        fiveHourPercent = five?.percent ?: 0,
        sevenDayPercent = week?.percent ?: 0,
        fiveHourResetAt = five?.resetAt ?: 0L,
        sevenDayResetAt = week?.resetAt ?: 0L,
        monthPercent = month?.percent ?: 0,
        monthResetAt = month?.resetAt ?: 0L,
    )
}

internal fun UsageSample.reading(kind: WindowKind): Pair<Int, Long> = when (kind) {
    WindowKind.FiveHour -> fiveHourPercent to fiveHourResetAt
    WindowKind.SevenDay -> sevenDayPercent to sevenDayResetAt
    WindowKind.Month -> monthPercent to monthResetAt
}

class UsageHistory(context: Context, accountId: String) {
    private val file = File(context.applicationContext.filesDir, "history_$accountId.csv")
    private val atomicFile = AtomicFile(file)

    internal fun record(sample: UsageSample) = synchronized(LOCK) {
        runCatching {
            val text = readText()
            val samples = parseHistory(text)
            if (samples.lastOrNull()?.repeats(sample) == true) return@runCatching
            val cutoff = sample.at - KEEP_SECONDS
            val torn = text.isNotEmpty() && !text.endsWith("\n")
            if (torn || (samples.isNotEmpty() && samples.first().at < cutoff)) {
                rewrite(samples.filter { it.at >= cutoff } + sample)
            } else {
                file.appendText(sample.line())
            }
        }
        Unit
    }

    internal fun read(): List<UsageSample> = synchronized(LOCK) {
        runCatching { parseHistory(readText()) }.getOrDefault(emptyList())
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

    private fun UsageSample.line() =
        "$at,$fiveHourPercent,$sevenDayPercent,$fiveHourResetAt,$sevenDayResetAt,$monthPercent,$monthResetAt\n"

    private companion object {
        val LOCK = Any()
        const val KEEP_SECONDS = 32 * 86_400L
    }
}

internal fun sameWindow(resetA: Long, resetB: Long, kind: WindowKind): Boolean =
    abs(resetA - resetB) < kind.seconds / 2

private fun UsageSample.repeats(next: UsageSample): Boolean =
    WindowKind.entries.all { kind ->
        val (percent, resetAt) = reading(kind)
        val (nextPercent, nextResetAt) = next.reading(kind)
        percent == nextPercent && sameWindow(resetAt, nextResetAt, kind)
    }

internal fun parseHistory(text: String): List<UsageSample> {
    val completeLines = text.substring(0, text.lastIndexOf('\n') + 1).lines()
    return completeLines.mapNotNull { line ->
        val fields = line.split(',').map { it.toLongOrNull() ?: return@mapNotNull null }
        when (fields.size) {
            5 -> UsageSample(fields[0], fields[1].toInt(), fields[2].toInt(), fields[3], fields[4])
            7 -> UsageSample(
                fields[0], fields[1].toInt(), fields[2].toInt(), fields[3], fields[4],
                fields[5].toInt(), fields[6],
            )
            else -> null
        }
    }
}

internal data class DaySpend(val date: LocalDate, val points: Int?)

internal fun dailySpend(
    samples: List<UsageSample>,
    today: LocalDate,
    zone: ZoneId,
    kind: WindowKind = WindowKind.SevenDay,
): List<DaySpend> {
    fun day(at: Long) = Instant.ofEpochSecond(at).atZone(zone).toLocalDate()
    val spent = mutableMapOf<LocalDate, Int>()
    val readings = samples.filter { it.reading(kind).second > 0 }
    readings.zipWithNext { a, b ->
        val (aPercent, aReset) = a.reading(kind)
        val (bPercent, bReset) = b.reading(kind)
        val points = if (sameWindow(aReset, bReset, kind)) {
            maxOf(0, bPercent - aPercent)
        } else {
            bPercent
        }
        spent.merge(day(b.at), points, Int::plus)
    }
    val firstDay = readings.firstOrNull()?.let { day(it.at) }
    return (13L downTo 0L).map { back ->
        val date = today.minusDays(back)
        DaySpend(date, if (firstDay == null || date < firstDay) null else spent[date] ?: 0)
    }
}

internal fun windowCurve(window: WindowUsage, samples: List<UsageSample>, now: Long): List<Pair<Float, Float>> {
    val elapsed = window.elapsed(now) ?: return emptyList()
    val start = window.startAt
    fun fraction(percent: Int) = percent / 100f
    val recorded = samples.mapNotNull { sample ->
        val (percent, resetAt) = sample.reading(window.kind)
        if (sample.at !in start..now || !sameWindow(resetAt, window.resetAt, window.kind)) return@mapNotNull null
        (sample.at - start).toFloat() / window.length to fraction(percent)
    }
    return listOf(0f to 0f) + recorded + (elapsed to fraction(window.percent))
}
