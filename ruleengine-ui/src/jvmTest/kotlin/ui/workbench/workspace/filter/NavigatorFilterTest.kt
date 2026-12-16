package ui.workbench.workspace.filter

import ui.builder.board.ribbon.model.RibbonCard
import ui.builder.board.ribbon.model.RibbonGroup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NavigatorFilterTest {

    private val groups = listOf(
        RibbonGroup(
            relativePath = "rules/totals.rule",
            cards = listOf(
                card(ordinal = 1, ruleId = "order-total", sets = listOf("orderTotal")),
                card(ordinal = 2, ruleId = "refund-window"),
            ),
        ),
        RibbonGroup(
            relativePath = "rules/limits.rule",
            cards = listOf(
                card(ordinal = 3, ruleId = "large-order", reads = listOf("orderTotal"), halts = true),
                card(ordinal = 4, ruleId = "bonus-check", reads = listOf("bonusRate")),
            ),
        ),
    )

    @Test
    fun `a match keeps its ordinal from the whole run`() {
        val shown = filter(descriptions = emptyMap(), query = "LARGE")

        assertEquals(expected = listOf("rules/limits.rule"), actual = shown.map { group -> group.relativePath })
        assertEquals(expected = listOf(3), actual = shown.single().cards.map { card -> card.ordinal })
    }

    @Test
    fun `a variable search finds the rule that sets it and the rule that reads it`() {
        val shown = filter(descriptions = emptyMap(), query = "\$orderTotal")

        assertEquals(
            expected = listOf(1 to "order-total", 3 to "large-order"),
            actual = shown.flatMap { group -> group.cards }.map { card -> card.ordinal to card.ruleId },
        )
    }

    @Test
    fun `description, file and badge text match too`() {
        val descriptions = mapOf("refund-window" to "Allows refunds within thirty days")

        assertEquals(
            expected = listOf("refund-window"),
            actual = ids(filter(descriptions = descriptions, query = "thirty")),
        )
        assertEquals(
            expected = listOf("large-order", "bonus-check"),
            actual = ids(filter(descriptions = emptyMap(), query = "limits")),
        )
        assertEquals(
            expected = listOf("large-order"),
            actual = ids(filter(descriptions = emptyMap(), query = "stops run")),
        )
    }

    @Test
    fun `nothing matching leaves no group, which the navigator shows as the no-match text`() {
        val shown = filter(descriptions = emptyMap(), query = "\$unknownVariable")

        assertTrue(actual = shown.isEmpty())
    }

    @Test
    fun `a blank query leaves the list untouched`() {
        assertEquals(
            expected = groups,
            actual = filter(descriptions = emptyMap(), query = "  "),
        )
    }

    @Test
    fun `a read nothing earlier sets is marked, a read set earlier or by the rule itself is not`() {
        val withOwnRead = groups + RibbonGroup(
            relativePath = "rules/tags.rule",
            cards = listOf(
                card(ordinal = 5, ruleId = "tag-once", reads = listOf("tags"), sets = listOf("tags"))
                    .copy(ownResolvedReads = listOf("tags")),
            ),
        )

        assertEquals(
            expected = mapOf(
                1 to listOf("↑\u00A0\$orderTotal"),
                2 to emptyList(),
                3 to listOf("↓\u00A0\$orderTotal", "Stops run"),
                4 to listOf("↓\u00A0\$bonusRate ⚠"),
                5 to listOf("↓\u00A0\$tags", "↑\u00A0\$tags"),
            ),
            actual = NavigatorFilter.badgesByOrdinal(groups = withOwnRead),
        )
    }

    private fun filter(descriptions: Map<String, String>, query: String): List<RibbonGroup> {
        return NavigatorFilter.filter(
            groups = groups,
            descriptions = descriptions,
            badges = NavigatorFilter.badgesByOrdinal(groups = groups),
            query = query,
        )
    }

    private fun ids(shown: List<RibbonGroup>): List<String> {
        return shown.flatMap { group -> group.cards }.map { card -> card.ruleId }
    }

    private fun card(
        ordinal: Int,
        ruleId: String,
        reads: List<String> = emptyList(),
        sets: List<String> = emptyList(),
        halts: Boolean = false,
    ): RibbonCard {
        return RibbonCard(ordinal = ordinal, ruleId = ruleId, reads = reads, sets = sets, halts = halts, locked = false)
    }
}
