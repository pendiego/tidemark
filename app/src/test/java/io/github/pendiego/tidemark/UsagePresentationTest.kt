package io.github.pendiego.tidemark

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
}
