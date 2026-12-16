package ui.builder.model.mutable

import ruleengine.dsl.parser.Parser
import ui.builder.BuilderToRuleDsl
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.BuilderRule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * A list item keeps its read kind only while the list still holds that text. Items are matched by text,
 * not by position, so removing or adding an item does not move a kind onto its neighbour (a text read
 * twice with different kinds is the known exception, see `kindsAsRead`).
 */
class MutableBuilderConditionTest {

    private val rule = """
        rule "r" {
          when
            orderCode in ["100", 200, "300"]
          then
            mark "x"
        }
    """.trimIndent()

    private fun stateOf(dsl: String): BuilderEditorState {
        val ast = Parser(input = dsl).parseRules().single()
        return BuilderEditorState.fromBuilderRule(rule = RuleAstToBuilderMapper.map(rule = ast))
    }

    private fun conditionOf(state: BuilderEditorState): MutableBuilderCondition {
        return (state.conditionNodes.single() as MutableConditionNode.Leaf).inner
    }

    private fun whenText(state: BuilderEditorState): String {
        val dsl = assertNotNull(actual = BuilderToRuleDsl.generate(state = state))
        return dsl.substringAfter(delimiter = "when").substringBefore(delimiter = "then").trim()
    }

    @Test
    fun `removing a read item keeps the kinds of the items after it`() {
        val state = stateOf(dsl = rule)

        conditionOf(state = state).listItems.removeAt(index = 0)

        assertEquals(expected = "orderCode in [200, \"300\"]", actual = whenText(state = state))
    }

    @Test
    fun `an edited or added item is guessed while untouched items keep their kind`() {
        val state = stateOf(dsl = rule)
        val items = conditionOf(state = state).listItems

        items[0] = "101"
        items.add("400")

        assertEquals(expected = "orderCode in [101, 200, \"300\", 400]", actual = whenText(state = state))
    }

    @Test
    fun `list item kinds survive the immutable snapshot and a reload`() {
        val snapshot = stateOf(dsl = rule).conditionNodes.single().toImmutable()
        val reloaded = BuilderEditorState.fromBuilderRule(
            rule = BuilderRule.Supported(id = "r", conditionNodes = listOf(snapshot), actions = emptyList()),
        )

        assertEquals(expected = "orderCode in [\"100\", 200, \"300\"]", actual = whenText(state = reloaded))
    }

    @Test
    fun `typed values follow the field type while read values keep their kind`() {
        val state = stateOf(dsl = rule)
        val condition = conditionOf(state = state)

        condition.valueType = "text"
        condition.listItems.add("400")

        assertEquals(expected = "orderCode in [\"100\", 200, \"300\", \"400\"]", actual = whenText(state = state))
    }
}
