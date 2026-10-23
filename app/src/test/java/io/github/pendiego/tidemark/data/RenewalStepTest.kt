package io.github.pendiego.tidemark.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RenewalStepTest {
    private val now = 1_000_000L

    private fun window(resetAt: Long, percent: Int = 40, available: Boolean = true) =
        UsageWindow("claude_1_5h", "Claude", "Claude 1", resetAt, percent, available)

    @Test
    fun announcesRenewalWithUsageSeenBeforeIt() {
        // A refresh already replaced the reset time with the next window's; the recorded one still counts.
        val step = renewalStep(listOf(window(now + 18_000, percent = 3)), mapOf("claude_1_5h" to (now - 60 to 72)), now)
        assertEquals(72, step.renewed.single().percent)
        assertEquals(now + 18_000 to 3, step.tracked["claude_1_5h"])
    }

    @Test
    fun announcesOnceWhenDataIsNotRefreshedYet() {
        val first = renewalStep(listOf(window(now - 60)), mapOf("claude_1_5h" to (now - 60 to 40)), now)
        assertEquals(1, first.renewed.size)
        val second = renewalStep(listOf(window(now - 60)), first.tracked, now + 300)
        assertTrue(second.renewed.isEmpty())
    }

    @Test
    fun skipsUnusedWindowsAndRemovedAccounts() {
        val unused = renewalStep(listOf(window(now + 18_000)), mapOf("claude_1_5h" to (now - 1 to 0)), now)
        assertTrue(unused.renewed.isEmpty())
        val removed = renewalStep(listOf(window(0L, available = false)), mapOf("claude_1_5h" to (now - 1 to 50)), now)
        assertTrue(removed.renewed.isEmpty())
        assertTrue(removed.tracked.isEmpty())
    }

    @Test
    fun keepsWatchingUntilTheResetTime() {
        val step = renewalStep(listOf(window(now + 600, percent = 55)), mapOf("claude_1_5h" to (now + 600 to 50)), now)
        assertTrue(step.renewed.isEmpty())
        assertEquals(now + 600 to 55, step.tracked["claude_1_5h"])
    }
}
