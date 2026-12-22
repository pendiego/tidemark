package io.github.pendiego.tidemark.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CopilotApiTest {
    @Test
    fun percentRemainingConvertsToUsedPercentRoundedDown() {
        assertEquals(0, copilotPercent(100.0))
        assertEquals(99, copilotPercent(0.4))
        assertEquals(100, copilotPercent(0.0))
        assertEquals(100, copilotPercent(-3.0))
    }
}
