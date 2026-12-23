package io.github.pendiego.tidemark.data

import io.github.pendiego.tidemark.WindowKind
import io.github.pendiego.tidemark.WindowUsage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HighUsageTest {
    private fun five(percent: Int) = WindowUsage(WindowKind.FiveHour, percent, 0)
    private fun month(percent: Int) = WindowUsage(WindowKind.Month, percent, 0)

    @Test
    fun fiveHourAlertsWhileTheMonthIsAlreadyHigh() {
        assertTrue(crossedHighUsage(listOf(month(95), five(80)), listOf(month(95), five(92))))
    }

    @Test
    fun windowAlreadyHighDoesNotAlertAgain() {
        assertFalse(crossedHighUsage(listOf(month(95)), listOf(month(96))))
    }

    @Test
    fun firstReadingAboveTheThresholdAlerts() {
        assertTrue(crossedHighUsage(emptyList(), listOf(five(90))))
    }

    @Test
    fun droppingDoesNotAlert() {
        assertFalse(crossedHighUsage(listOf(five(95)), listOf(five(10))))
    }
}
