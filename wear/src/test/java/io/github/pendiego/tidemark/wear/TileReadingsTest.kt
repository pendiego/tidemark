package io.github.pendiego.tidemark.wear

import org.junit.Assert.assertEquals
import org.junit.Test

class TileReadingsTest {
    private fun window(kind: String, percent: Int) = WearWindow(kind, percent, 0L)

    private fun account(id: String, windows: List<WearWindow>) = WearAccount(
        id = id,
        provider = id,
        label = id,
        active = true,
        slotted = true,
        signedIn = true,
        hasUsage = windows.isNotEmpty(),
        windows = windows,
        updatedAt = 0L,
    )

    private val openCode = account("opencode", listOf(window("5h", 20), window("7d", 48), window("month", 91)))

    @Test
    fun singleAccountWithSecondWindowShowsFirstAndFullestRemaining() {
        val readings = tileReadings(listOf(openCode), showSecondWindow = true)
        assertEquals(listOf("5h", "month"), readings.map { it.second.kind })
    }

    @Test
    fun singleAccountWithoutOptionUsesHeadline() {
        assertEquals(listOf("month"), tileReadings(listOf(openCode), showSecondWindow = false).map { it.second.kind })
    }

    @Test
    fun singleWindowAccountRepeatsNothing() {
        val copilot = account("copilot", listOf(window("month", 30)))
        assertEquals(listOf("month"), tileReadings(listOf(copilot), showSecondWindow = true).map { it.second.kind })
    }

    @Test
    fun fourAccountsProduceFourReadings() {
        val accounts = listOf(
            account("claude", listOf(window("5h", 93), window("7d", 40))),
            account("codex", listOf(window("5h", 34), window("7d", 55))),
            openCode,
            account("copilot", listOf(window("month", 30))),
        )
        val readings = tileReadings(accounts, showSecondWindow = true)
        assertEquals(4, readings.size)
        assertEquals(listOf("claude", "codex", "opencode", "copilot"), readings.map { it.first.id })
    }
}
