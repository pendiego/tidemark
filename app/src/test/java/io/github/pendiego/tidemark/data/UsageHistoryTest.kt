package io.github.pendiego.tidemark.data

import io.github.pendiego.tidemark.WindowKind
import io.github.pendiego.tidemark.WindowUsage
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class UsageHistoryTest {
    private val today = LocalDate.of(2026, 3, 10)
    private val noon = today.atTime(12, 0).toEpochSecond(ZoneOffset.UTC)
    private val weekReset = noon + 300_000

    private fun week(at: Long, percent: Int, resetAt: Long = weekReset) = UsageSample(at, 0, percent, 0L, resetAt)

    private fun month(at: Long, percent: Int, resetAt: Long = weekReset) =
        UsageSample(at, 0, 0, 0L, 0L, percent, resetAt)

    private fun todaySpend(vararg samples: UsageSample) = dailySpend(samples.toList(), today, ZoneOffset.UTC).last().points

    private fun todayMonthSpend(vararg samples: UsageSample) =
        dailySpend(samples.toList(), today, ZoneOffset.UTC, WindowKind.Month).last().points

    @Test
    fun dailySpendCanReadTheMonthlyWindow() {
        assertEquals(25, todayMonthSpend(month(noon, 10), month(noon + 60, 35)))
        assertEquals(4, todayMonthSpend(month(noon, 60), month(noon + 60, 4, weekReset + 31 * 86_400)))
    }

    @Test
    fun interruptedWritesAreIgnored() {
        assertEquals(
            listOf(UsageSample(1, 2, 3, 4, 5)),
            parseHistory("1,2,3,4,5\n6,7,8\n6,7,8,9,10"),
        )
    }

    @Test
    fun parsesBothFiveAndSevenFieldLines() {
        assertEquals(
            listOf(
                UsageSample(1, 2, 3, 4, 5),
                UsageSample(6, 7, 8, 9, 10, 11, 12),
            ),
            parseHistory("1,2,3,4,5\n6,7,8,9,10,11,12\n"),
        )
    }

    @Test
    fun dailySpendCountsOnlyWhatWasUsed() {
        assertEquals(15, todaySpend(week(noon, 10), week(noon + 60, 25)))
        assertEquals(5, todaySpend(week(noon, 60), week(noon + 60, 5, weekReset + 604_800)))
        assertEquals(0, todaySpend(week(noon, 60), week(noon + 60, 40)))
    }

    @Test
    fun aMissingWeeklyReadingKeepsTheLastBaseline() {
        assertEquals(1, todaySpend(week(noon, 60), week(noon + 60, 0, 0L), week(noon + 120, 61)))
    }

    @Test
    fun daysBeforeTheFirstSampleHaveNoData() {
        val days = dailySpend(listOf(week(noon - 86_400, 10), week(noon, 30)), today, ZoneOffset.UTC)
        assertEquals(14, days.size)
        assertEquals(listOf(null, 0, 20), days.takeLast(3).map { it.points })
        assertEquals(today, days.last().date)
    }

    @Test
    fun curveLeavesOutThePreviousWindow() {
        val start = 1_000_000L
        val reset = start + 18_000
        val lateReadingOfOldWindow = UsageSample(start + 60, 90, 0, start, 0L)
        val samples = listOf(
            UsageSample(start - 60, 90, 0, start, 0L),
            lateReadingOfOldWindow,
            UsageSample(start + 4_500, 20, 0, reset, 0L),
        )
        assertEquals(
            listOf(0f to 0f, 0.25f to 0.2f, 0.5f to 0.4f),
            windowCurve(WindowUsage(WindowKind.FiveHour, 40, reset), samples, start + 9_000),
        )
    }
}
