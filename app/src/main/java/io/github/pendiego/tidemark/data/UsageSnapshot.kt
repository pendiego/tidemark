package io.github.pendiego.tidemark.data

import io.github.pendiego.tidemark.WindowKind
import io.github.pendiego.tidemark.WindowUsage

data class UsageSnapshot(
    val fiveHourPercent: Int = 0,
    val sevenDayPercent: Int = 0,
    val hasUsage: Boolean = false,
    // Epoch seconds from Anthropic headers; 0 = unknown. Lets the watch count down locally without resyncs.
    val fiveHourResetAt: Long = 0L,
    val sevenDayResetAt: Long = 0L,
    /** Why the last refresh failed; blank after a successful one. */
    val error: String = "",
) {
    internal val windows: List<WindowUsage>
        get() = listOf(
            WindowUsage(WindowKind.FiveHour, fiveHourPercent, fiveHourResetAt),
            WindowUsage(WindowKind.SevenDay, sevenDayPercent, sevenDayResetAt),
        )
}
