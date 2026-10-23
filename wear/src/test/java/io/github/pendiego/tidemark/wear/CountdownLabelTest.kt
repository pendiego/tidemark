package io.github.pendiego.tidemark.wear

import org.junit.Assert.assertEquals
import org.junit.Test

class CountdownLabelTest {
    private val nowMs = 1_800_000_000_000L
    private val nowS = nowMs / 1000

    @Test
    fun unknownResetFallsBackToPhoneLabel() {
        assertEquals("4d20h", countdownLabel(0L, "4d20h", nowMs))
    }

    @Test
    fun formatsEachMagnitude() {
        assertEquals("4d 20h", countdownLabel(nowS + 4 * 86_400 + 20 * 3_600 + 59, "--", nowMs))
        assertEquals("1h 5min", countdownLabel(nowS + 3_600 + 5 * 60, "--", nowMs))
        assertEquals("42min", countdownLabel(nowS + 42 * 60 + 30, "--", nowMs))
    }

    @Test
    fun underOneMinuteShowsOneMinuteAndPastResetAwaitsRenewal() {
        assertEquals("1min", countdownLabel(nowS + 20, "--", nowMs))
        assertEquals(RESET_AWAITING, countdownLabel(nowS, "--", nowMs))
        assertEquals(RESET_AWAITING, countdownLabel(nowS - 600, "--", nowMs))
    }
}
