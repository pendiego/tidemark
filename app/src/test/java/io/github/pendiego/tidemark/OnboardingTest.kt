package io.github.pendiego.tidemark

import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingTest {
    @Test
    fun untouchedShowsHello() {
        assertEquals(TidePhrase.Hello, tidePhrase(0, touched = false, renewed = false))
    }

    @Test
    fun touchedFollowsUsageLevels() {
        assertEquals(TidePhrase.Calm, tidePhrase(49, touched = true, renewed = false))
        assertEquals(TidePhrase.Half, tidePhrase(50, touched = true, renewed = false))
        assertEquals(TidePhrase.Half, tidePhrase(89, touched = true, renewed = false))
        assertEquals(TidePhrase.High, tidePhrase(90, touched = true, renewed = false))
        assertEquals(TidePhrase.High, tidePhrase(99, touched = true, renewed = false))
        assertEquals(TidePhrase.Full, tidePhrase(100, touched = true, renewed = false))
    }

    @Test
    fun renewedWinsOverFull() {
        assertEquals(TidePhrase.Renewed, tidePhrase(100, touched = true, renewed = true))
    }
}
