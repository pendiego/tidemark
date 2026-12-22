package io.github.pendiego.tidemark

import io.github.pendiego.tidemark.data.Account
import io.github.pendiego.tidemark.data.AccountUsage
import io.github.pendiego.tidemark.data.Provider
import org.junit.Assert.assertEquals
import org.junit.Test

class UsagePresentationTest {
    private val now = 1_000_000L

    @Test
    fun unknownResetDoesNotPretendTheWindowIsAboutToRenew() {
        assertEquals(Renewal.Unknown, renewal(0L, now))
    }

    @Test
    fun elapsedResetWaitsForFreshDataInsteadOfShowingNegativeTime() {
        assertEquals(Renewal.Awaiting, renewal(now - 60, now))
        assertEquals(Renewal.Awaiting, renewal(now, now))
    }

    @Test
    fun partialMinutesRoundUpSoAnActiveWindowNeverShowsZeroMinutes() {
        assertEquals(Renewal.In("1min"), renewal(now + 1, now))
        assertEquals(Renewal.In("1min"), renewal(now + 60, now))
        assertEquals(Renewal.In("2min"), renewal(now + 61, now))
    }

    @Test
    fun countdownCarriesIntoHoursAndDays() {
        assertEquals(Renewal.In("1h 00min"), renewal(now + 3_599, now))
        assertEquals(Renewal.In("2h 05min"), renewal(now + 7_500, now))
        assertEquals(Renewal.In("1d 0h"), renewal(now + 86_399, now))
        assertEquals(Renewal.In("2d 3h"), renewal(now + 183_600, now))
    }

    private val start = 1_000_000L
    private val reset = start + 18_000

    private fun five(percent: Int, resetAt: Long = reset) = WindowUsage(WindowKind.FiveHour, percent, resetAt)

    @Test
    fun monthWindowStartsOneCalendarMonthBeforeReset() {
        val resetAt = java.time.Instant.parse("2027-01-01T00:00:00Z").epochSecond
        val startAt = java.time.Instant.parse("2026-12-01T00:00:00Z").epochSecond
        val month = WindowUsage(WindowKind.Month, 50, resetAt)
        assertEquals(startAt, month.startAt)
        assertEquals(resetAt - startAt, month.length)
    }

    @Test
    fun fastSpendingPredictsWhenTheWindowRunsOut() {
        assertEquals(Pace.RunsOut(start + 11_250), five(80).pace(start + 9_000))
        assertEquals(Pace.Lasts, five(55).pace(start + 9_000))
    }

    @Test
    fun paceStaysQuietEarlyAndOnStaleData() {
        assertEquals(Pace.Unknown, five(50).pace(start + 1_700))
        assertEquals(Pace.Exhausted, five(100).pace(start + 9_000))
        assertEquals(Pace.Unknown, five(100).pace(reset + 1))
    }

    private fun usage(id: String, percent: Int, resetAt: Long = reset, hasUsage: Boolean = true) = AccountUsage(
        account = Account(id, Provider.Claude, id), slotted = false, active = false, signedIn = true, hasUsage = hasUsage,
        windows = listOf(five(percent, resetAt), WindowUsage(WindowKind.SevenDay, 0, 0L)),
        planType = "", error = "", refreshedAt = 0L,
    )

    @Test
    fun criticalWindowIsTheOneThatStopsTheUserFirst() {
        val now = start + 9_000
        fun pick(vararg usages: AccountUsage) =
            criticalWindow(usages.toList(), now)?.let { it.account.id to it.level }
        val high = usage("high", 92, resetAt = now + 1_000)
        assertEquals("high" to UsageLevel.High, pick(high))
        assertEquals("fast" to UsageLevel.RunsOut, pick(high, usage("fast", 80)))
        assertEquals("sooner" to UsageLevel.RunsOut, pick(usage("fast", 80), usage("sooner", 90)))
        assertEquals("fuller" to UsageLevel.Ok, pick(usage("low", 40), usage("fuller", 55)))
        assertEquals(null, pick(usage("off", 100, hasUsage = false)))
        assertEquals(null, pick())
    }

    @Test
    fun worstPercentTakesTheFullestRunningWindowOfAnyAccount() {
        val now = start + 9_000
        assertEquals(72, worstPercent(listOf(usage("a", 40), usage("b", 72)), now))
        assertEquals(40, worstPercent(listOf(usage("old", 95, resetAt = now - 1), usage("new", 40)), now))
        assertEquals(null, worstPercent(listOf(usage("off", 100, hasUsage = false)), now))
        assertEquals(null, worstPercent(emptyList(), now))
    }
}

