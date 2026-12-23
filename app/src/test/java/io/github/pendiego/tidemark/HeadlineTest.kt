package io.github.pendiego.tidemark

import org.junit.Assert.assertEquals
import org.junit.Test

class HeadlineTest {
    private fun five(percent: Int) = WindowUsage(WindowKind.FiveHour, percent, 0)
    private fun week(percent: Int) = WindowUsage(WindowKind.SevenDay, percent, 0)
    private fun month(percent: Int) = WindowUsage(WindowKind.Month, percent, 0)

    @Test
    fun fullestWindowWinsAboveTheThreshold() {
        assertEquals(month(91), listOf(five(20), week(48), month(91)).headline())
        assertEquals(week(100), listOf(five(95), week(100)).headline())
    }

    @Test
    fun otherwiseTheFirstWindow() {
        assertEquals(five(20), listOf(five(20), week(48)).headline())
        assertEquals(month(30), listOf(month(30)).headline())
    }
}
