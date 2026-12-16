package ui.builder.outline

import ui.AccentGreen
import ui.TextPrimary
import ui.builder.model.LiteralKind
import ui.builder.model.mutable.MutableBuilderCondition
import kotlin.test.Test
import kotlin.test.assertEquals

/** The value token of a plain row shows what the rule file holds, quotes included. */
class RowTokensTest {

    private fun conditionOf(
        operator: String,
        value: String = "",
        valueKind: LiteralKind? = null,
        listItems: List<String> = emptyList(),
        listItemKinds: List<LiteralKind?> = emptyList(),
    ): MutableBuilderCondition {
        return MutableBuilderCondition(
            id = "c1",
            field = "code",
            operator = operator,
            value = value,
            valueKind = valueKind,
            listItems = listItems,
            listItemKinds = listItemKinds,
        )
    }

    @Test
    fun `a value read as text shows its quotes in the value colour`() {
        val condition = conditionOf(operator = "==", value = "100", valueKind = LiteralKind.TEXT)

        assertEquals(expected = "\"100\"", actual = conditionValueText(condition = condition))
        assertEquals(expected = AccentGreen, actual = valueColour(condition = condition))
    }

    /** C-13: every value is `.value` green (D-5); the quotes, not the colour, tell text from a number. */
    @Test
    fun `a typed number shows bare in the same value colour`() {
        val condition = conditionOf(operator = "==", value = "100")

        assertEquals(expected = "100", actual = conditionValueText(condition = condition))
        assertEquals(expected = AccentGreen, actual = valueColour(condition = condition))
    }

    @Test
    fun `a value kept as written reads as code, not as data`() {
        val condition = conditionOf(operator = "==", value = "a + b", valueKind = LiteralKind.RAW)

        assertEquals(expected = TextPrimary, actual = valueColour(condition = condition))
    }

    @Test
    fun `list items show the way each was read`() {
        val condition = conditionOf(
            operator = "in",
            listItems = listOf("1", "2"),
            listItemKinds = listOf(LiteralKind.TEXT, LiteralKind.NUMBER),
        )

        assertEquals(expected = "[\"1\", 2]", actual = conditionValueText(condition = condition))
    }
}
