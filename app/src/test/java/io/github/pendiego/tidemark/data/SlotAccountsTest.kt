package io.github.pendiego.tidemark.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SlotAccountsTest {
    private fun account(id: String, provider: Provider = Provider.Claude) = Account(id, provider, id)

    private fun ids(accounts: List<Account>, hidden: Set<String> = emptySet(), active: Set<String> = emptySet()) =
        slotAccounts(accounts, hidden, active).map { it.id }

    private val five = listOf("a", "b", "c", "d", "e").map { account(it) }

    @Test
    fun takesTheFirstFourWhenNoneIsHidden() {
        assertEquals(listOf("a", "b", "c", "d"), ids(five))
    }

    @Test
    fun hiddenAccountStaysOut() {
        assertEquals(listOf("a", "c", "d", "e"), ids(five, hidden = setOf("b")))
    }

    @Test
    fun activeAccountBeatsAnotherOfTheSameProvider() {
        assertEquals(listOf("a", "b", "c", "e"), ids(five, active = setOf("e")))
    }

    @Test
    fun unknownHiddenIdIsIgnored() {
        assertEquals(listOf("a", "b", "c", "d"), ids(five, hidden = setOf("gone")))
    }

    @Test
    fun resultKeepsListOrder() {
        assertEquals(listOf("a", "b", "d", "e"), ids(five, active = setOf("e", "d")))
    }
}
