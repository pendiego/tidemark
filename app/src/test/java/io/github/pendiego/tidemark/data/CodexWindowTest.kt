package io.github.pendiego.tidemark.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CodexWindowTest {
    private val resetAt = 1_700_000_000L

    @Test
    fun unstartedWindowReportsZero() {
        assertEquals(0L, startedResetAt(resetAt, 18_000, 18_000))
    }

    @Test
    fun startedWindowKeepsResetTime() {
        assertEquals(resetAt, startedResetAt(resetAt, 17_821, 18_000))
    }

    @Test
    fun missingLimitKeepsResetTime() {
        assertEquals(resetAt, startedResetAt(resetAt, 0, 0))
    }
}
