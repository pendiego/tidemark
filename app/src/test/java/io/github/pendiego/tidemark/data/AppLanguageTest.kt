package io.github.pendiego.tidemark.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun emptyTagFollowsTheSystem() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.normalize(""))
    }

    @Test
    fun englishTagsNormalizeToEnglish() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.normalize("en"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.normalize("en-US"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.normalize("en-GB,pt-BR"))
    }

    @Test
    fun portugueseTagsNormalizeToPortuguese() {
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.normalize("pt"))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.normalize("pt-BR"))
    }

    @Test
    fun unsupportedTagsFollowTheSystem() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.normalize("de-DE"))
    }
}
