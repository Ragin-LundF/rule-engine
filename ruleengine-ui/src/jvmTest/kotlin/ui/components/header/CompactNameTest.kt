package ui.components.header

import kotlin.test.Test
import kotlin.test.assertEquals

class CompactNameTest {

    @Test
    fun `a short name is shown whole without its folders`() {
        assertEquals(expected = "orders.rule", actual = CompactName.of(path = "rules/checkout/orders.rule"))
    }

    @Test
    fun `a long name keeps seven characters, an ellipsis and the last ten so the extension survives`() {
        assertEquals(
            expected = "shippin…imits.rule",
            actual = CompactName.of(path = "rules/shipping-invoice-limits.rule"),
        )
    }

    @Test
    fun `a name of exactly the limit is not shortened`() {
        assertEquals(expected = "abcdefghij_klm.rule", actual = CompactName.of(path = "abcdefghij_klm.rule"))
    }

    @Test
    fun `a basename shared with a sibling gets its parent folder`() {
        val siblings = listOf("refunds/orders.rule", "checkout/orders.rule", "checkout/invoices.rule")

        assertEquals(
            expected = "refunds/orders.rule",
            actual = CompactName.of(path = siblings[0], siblings = siblings),
        )
        assertEquals(
            expected = "checkout/orders.rule",
            actual = CompactName.of(path = siblings[1], siblings = siblings),
        )
        assertEquals(
            expected = "invoices.rule",
            actual = CompactName.of(path = siblings[2], siblings = siblings),
        )
    }

    @Test
    fun `a duplicate long basename keeps its parent and still elides the name`() {
        val siblings = listOf("a/shipping-invoice-limits.rule", "b/shipping-invoice-limits.rule")

        assertEquals(
            expected = "b/shippin…imits.rule",
            actual = CompactName.of(path = siblings[1], siblings = siblings),
        )
    }

    @Test
    fun `an emoji is counted as one character and never cut in half`() {
        // 7 emoji + "-" + 12 more: the head keeps exactly the seven emoji, each a surrogate pair in UTF-16.
        val name = "\uD83D\uDCE6".repeat(n = 7) + "-shipping-limits.rule"

        assertEquals(
            expected = "\uD83D\uDCE6".repeat(n = 7) + "…imits.rule",
            actual = CompactName.of(path = "rules/$name"),
        )
    }

    @Test
    fun `same-named files in same-named folders get as many parents as it takes to tell them apart`() {
        val siblings = listOf("refunds/outbox/orders.rule", "checkout/outbox/orders.rule")

        assertEquals(
            expected = "checkout/outbox/orders.rule",
            actual = CompactName.of(path = siblings[1], siblings = siblings),
        )
    }

    @Test
    fun `the menu form keeps the whole basename and still tells duplicates apart`() {
        val siblings = listOf("a/shipping-invoice-limits.rule", "b/shipping-invoice-limits.rule")

        assertEquals(
            expected = "b/shipping-invoice-limits.rule",
            actual = CompactName.distinct(path = siblings[1], siblings = siblings),
        )
    }
}
