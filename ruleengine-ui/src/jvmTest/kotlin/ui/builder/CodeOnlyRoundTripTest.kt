package ui.builder

import ruleengine.dsl.parser.Parser
import ui.builder.model.BuilderConditionNode
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderRule
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.selection.SelectionStep
import ui.builder.selection.SelectionResolver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Parts the Builder cannot edit (fallback F1): they open inside an editable rule, are kept as their exact
 * DSL text, and are written back unchanged whatever is edited around them.
 */
class CodeOnlyRoundTripTest {

    private fun wrap(condition: String): String {
        return """
            rule "advanced" {
              when
                $condition
              then
                flag "hit"
            }
        """.trimIndent()
    }

    /**
     * A join with an input the Builder cannot hold opens as code-only text inside an editable row, and editing
     * the row around it must write that text back unchanged.
     */
    @Test
    fun `a join with an input the Builder cannot hold opens and stays verbatim when the row's operator changes`() {
        val sale = """sales[tag in [["a"], "b"]].amount"""
        val join = """joinByKey("month", sale: $sale, refund: refunds.amount)[sale > refund]"""
        val ast = Parser(input = wrap(condition = "count($join) > \$min")).parseRules().single()
        val rule = assertIs<BuilderRule.Supported>(value = RuleAstToBuilderMapper.map(rule = ast))
        val state = BuilderEditorState.fromBuilderRule(rule = rule)
        val row = assertIs<MutableConditionNode.ComparisonLeaf>(value = state.conditionNodes.single())
        val count = assertIs<BuilderOperand.Call>(value = row.inner.left)
        val raw = assertIs<BuilderOperand.Raw>(value = count.args.single())

        row.inner.operator = ">="
        val generated = assertNotNull(actual = BuilderToRuleDsl.generate(state = state))

        assertTrue(actual = generated.contains(other = "count($join) >= \$min"), message = generated)
        assertEquals(
            expected = Parser(input = wrap(condition = "count($join) >= \$min")).parseRules().single(),
            actual = Parser(input = generated).parseRules().single(),
        )
        assertTrue(actual = raw.reason.contains(other = "joinByKey with a nested list"), message = raw.reason)
        assertNull(actual = RowIssues.of(node = row), message = "code-only text is never incomplete")
        assertNull(
            actual = SelectionResolver.resolveCondition(
                state = state,
                conditionId = row.id,
                steps = listOf(
                    SelectionStep.Left,
                    SelectionStep.Argument(index = 0),
                    SelectionStep.Segment(index = 0),
                ),
            ),
            message = "the selection must not step into code-only text",
        )
    }

    /** A plain row keeps a list it cannot hold as written instead of locking the rule. */
    @Test
    fun `a plain condition with a list the row cannot hold opens and round-trips`() {
        listOf(
            "flagged in [true]",
            """status in ["a", true, 1]""",
            """status in [["a"], "b"]""",
            """status == ["a", true]""",
            """status in [true, "x"] ignoreCase""",
        ).forEach { condition ->
            val original = Parser(input = wrap(condition = condition)).parseRules().single()
            val rule = assertIs<BuilderRule.Supported>(value = RuleAstToBuilderMapper.map(rule = original))
            val state = BuilderEditorState.fromBuilderRule(rule = rule)
            assertNull(actual = RowIssues.of(node = state.conditionNodes.single()), message = condition)

            val generated = assertNotNull(actual = BuilderToRuleDsl.generate(state = state))

            assertEquals(
                expected = original.condition,
                actual = Parser(input = generated).parseRules().single().condition,
                message = generated,
            )
        }
    }

    @Test
    fun `a code-only part names the construct it keeps`() {
        listOf(
            """count(orders[total > 1 or status in [["a"], "b"]]) > 0""" to "a nested list inside a filter",
            """count(orders[status in [["a"], "b"]]) > 0""" to "a nested list inside a filter",
        ).forEach { (condition, construct) ->
            val ast = Parser(input = wrap(condition = condition)).parseRules().single()
            val rule = assertIs<BuilderRule.Supported>(value = RuleAstToBuilderMapper.map(rule = ast))
            val comparison = assertIs<BuilderConditionNode.Comparison>(value = rule.conditionNodes.single())
            val raw = assertNotNull(actual = firstRaw(operand = comparison.left), message = condition)
            assertTrue(actual = raw.reason.contains(other = construct), message = raw.reason)
        }
    }

    private fun firstRaw(operand: BuilderOperand): BuilderOperand.Raw? {
        return when (operand) {
            is BuilderOperand.Raw -> operand
            is BuilderOperand.Call -> operand.args.firstNotNullOfOrNull { arg -> firstRaw(operand = arg) }
            else -> null
        }
    }

    /** An action argument row holds one value; a list is kept as written instead of becoming `""`. */
    @Test
    fun `a list as action argument round-trips as written`() {
        val dsl = """
            rule "advanced" {
              when
                amount > 1
              then
                flag ["a", "100", 7]
            }
        """.trimIndent()
        val original = Parser(input = dsl).parseRules().single()
        val state = BuilderEditorState.fromBuilderRule(rule = RuleAstToBuilderMapper.map(rule = original))

        val generated = assertNotNull(actual = BuilderToRuleDsl.generate(state = state))

        assertEquals(
            expected = original,
            actual = Parser(input = generated).parseRules().single(),
            message = generated,
        )
    }

}
