package io.github.pendiego.tidemark.wear

import org.junit.Assert.assertEquals
import org.junit.Test

class HeadlineTest {
    private fun window(kind: String, percent: Int) = WearWindow(kind, percent, 0L)

    @Test
    fun picksFullestWindowOnlyWhenAnyIsHigh() {
        assertEquals("month", listOf(window("5h", 20), window("7d", 48), window("month", 91)).headline().kind)
        assertEquals("5h", listOf(window("5h", 20), window("7d", 48)).headline().kind)
        assertEquals("7d", listOf(window("5h", 95), window("7d", 100)).headline().kind)
        assertEquals("month", listOf(window("month", 30)).headline().kind)
    }
}
