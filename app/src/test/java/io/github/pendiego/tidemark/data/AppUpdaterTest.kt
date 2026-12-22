package io.github.pendiego.tidemark.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {
    @Test
    fun comparesDottedVersions() {
        assertTrue(isNewerVersion("0.1.10", "0.1.9"))
        assertTrue(isNewerVersion("0.2", "0.1.9"))
        assertFalse(isNewerVersion("0.1.3", "0.1.3"))
        assertFalse(isNewerVersion("0.1.2", "0.1.3"))
        assertFalse(isNewerVersion("0.1.3-beta", "0.1.3"))
        assertFalse(isNewerVersion("0.1.+4", "0.1.3"))
        assertFalse(isNewerVersion("1.-1", "0.1.3"))
        assertFalse(isNewerVersion("", "0.1.3"))
    }
}
