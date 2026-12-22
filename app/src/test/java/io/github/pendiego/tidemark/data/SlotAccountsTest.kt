package io.github.pendiego.tidemark.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SlotAccountsTest {
    private fun account(id: String, provider: Provider = Provider.Claude) = Account(id, provider, id)

    @Test
    fun withoutChoiceTakesTheFirstTwo() {
        val accounts = listOf(account("a"), account("b"), account("c"))
        assertEquals(listOf("a", "b"), slotAccounts(accounts, emptyList(), emptySet()).map { it.id })
    }

    @Test
    fun activeAccountBeatsAnotherOfTheSameProvider() {
        val accounts = listOf(account("c1"), account("c2"), account("c3"), account("x1", Provider.Codex))
        val result = slotAccounts(accounts, emptyList(), setOf("c3", "x1"))
        assertEquals(listOf("c3", "x1"), result.map { it.id })
    }

    @Test
    fun pickBeatsListOrder() {
        val accounts = listOf(account("a"), account("b"), account("c"))
        assertEquals(listOf("a", "c"), slotAccounts(accounts, listOf("c"), emptySet()).map { it.id })
    }

    @Test
    fun removedPickIsIgnored() {
        val accounts = listOf(account("a"), account("b"), account("c"))
        assertEquals(listOf("a", "b"), slotAccounts(accounts, listOf("gone"), emptySet()).map { it.id })
    }

    @Test
    fun resultKeepsListOrder() {
        val accounts = listOf(account("a"), account("b"), account("c"))
        assertEquals(listOf("b", "c"), slotAccounts(accounts, listOf("c", "b"), emptySet()).map { it.id })
    }
}
