package ui.builder.model.mutable

import ruleengine.dsl.parser.Parser
import ui.builder.BuilderToRuleDsl
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.BuilderConditionNode
import ui.builder.model.BuilderRule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * An action argument read as text stays quoted only while it is what was read: the same action, the
 * same text. Anything the author types is guessed, as before.
 */
class MutableBuilderActionTest {

    private val rule = """
        rule "r" {
          when
            gross > 0
          then
            mark "12"
        }
    """.trimIndent()

    private fun stateOf(dsl: String): BuilderEditorState {
        val ast = Parser(input = dsl).parseRules().single()
        return BuilderEditorState.fromBuilderRule(rule = RuleAstToBuilderMapper.map(rule = ast))
    }

    private fun thenText(state: BuilderEditorState): String {
        val dsl = assertNotNull(actual = BuilderToRuleDsl.generate(state = state))
        return dsl.substringAfter(delimiter = "then").substringBefore(delimiter = "}").trim()
    }

    @Test
    fun `a read text argument stays quoted until the author types another value`() {
        val state = stateOf(dsl = rule)
        assertEquals(expected = "mark \"12\"", actual = thenText(state = state))

        state.actions.single().arguments[0] = "13"
        assertEquals(expected = "mark 13", actual = thenText(state = state))
    }

    @Test
    fun `a read kind survives the immutable snapshot and a reload`() {
        val snapshot = stateOf(dsl = rule).actions.single().toImmutable()
        val reloaded = BuilderEditorState.fromBuilderRule(
            rule = BuilderRule.Supported(
                id = "r",
                conditionNodes = listOf(
                    BuilderConditionNode.Condition(nodeId = "c1", field = "gross", operator = ">", value = "0"),
                ),
                actions = listOf(snapshot),
            ),
        )

        assertEquals(expected = "mark \"12\"", actual = thenText(state = reloaded))
    }

    @Test
    fun `switching the action drops the read kinds, even for the same text`() {
        val state = stateOf(dsl = rule)
        val action = state.actions.single()

        action.name = "score"
        action.arguments.clear()
        action.arguments.add("12")

        assertEquals(expected = "score 12", actual = thenText(state = state))
    }
}
