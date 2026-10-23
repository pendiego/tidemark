package io.github.pendiego.tidemark.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountNamingTest {
    @Test
    fun firstAccountIsNumberedOne() {
        assertEquals("Claude 1", defaultAccountName(Provider.Claude, emptyList()))
    }

    @Test
    fun defaultNameFillsTheFirstGap() {
        assertEquals("Claude 2", defaultAccountName(Provider.Claude, listOf("Claude 1", "Claude 3")))
    }

    @Test
    fun labelAddsTheProviderWhenTheNameLacksIt() {
        assertEquals("Claude (Work)", Account("claude_2", Provider.Claude, "Work").label)
    }

    @Test
    fun labelKeepsANameThatAlreadyNamesTheProvider() {
        assertEquals("codex pessoal", Account("codex_3", Provider.Codex, "codex pessoal").label)
    }
}
