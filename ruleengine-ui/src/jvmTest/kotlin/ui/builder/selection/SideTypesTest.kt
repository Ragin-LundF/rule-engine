package ui.builder.selection

import ruleengine.dsl.parser.Parser
import ui.builder.BuilderToRuleDsl
import ui.builder.RowForm
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.BuilderOperand
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.CatalogFieldInfo
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.pathOperand
import ui.builder.model.selection.SelectionStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/**
 * A value typed into a comparison or filter follows the declared type of the other side *as it is now*
 * (OQ-7): switching that side between a text and a number field re-quotes the typed value, both ways.
 *
 * Driven through the resolver's setters, which is what every inspector edit goes through.
 */
class SideTypesTest {

    private val catalog = BuilderCatalog.of(
        fields = listOf(
            CatalogFieldInfo(id = "purpose", type = "text"),
            CatalogFieldInfo(id = "amount", type = "decimal"),
            CatalogFieldInfo(
                id = "invoices",
                type = "collection",
                nestedFields = listOf(
                    CatalogFieldInfo(id = "status", type = "text"),
                    CatalogFieldInfo(id = "amount", type = "decimal"),
                ),
            ),
        ),
    )

    @Test
    fun `a typed comparison value is re-quoted when the other side changes type`() {
        val state = stateOf(condition = "invoices[amount > 1].status == \"open\"")

        type(state = state, steps = listOf(SelectionStep.Right), text = "200")
        assertEquals(expected = "invoices[amount > 1].status == \"200\"", actual = whenText(state = state))

        renameLast(state = state, steps = listOf(SelectionStep.Left), name = "amount")
        assertEquals(expected = "invoices[amount > 1].amount == 200", actual = whenText(state = state))

        renameLast(state = state, steps = listOf(SelectionStep.Left), name = "status")
        assertEquals(expected = "invoices[amount > 1].status == \"200\"", actual = whenText(state = state))
    }

    @Test
    fun `a typed filter value is re-quoted when the filter member changes type`() {
        val state = stateOf(condition = "count(invoices[status == \"paid\"]) > 1")

        type(state = state, steps = FILTER + SelectionStep.Right, text = "200")
        assertEquals(expected = "count(invoices[status == \"200\"]) > 1", actual = whenText(state = state))

        renameLast(state = state, steps = FILTER + SelectionStep.Left, name = "amount")
        assertEquals(expected = "count(invoices[amount == 200]) > 1", actual = whenText(state = state))

        renameLast(state = state, steps = FILTER + SelectionStep.Left, name = "status")
        assertEquals(expected = "count(invoices[status == \"200\"]) > 1", actual = whenText(state = state))
    }

    @Test
    fun `a read value keeps its kind whatever the other side becomes`() {
        val state = stateOf(condition = "invoices[amount > 1].status == \"200\"")

        renameLast(state = state, steps = listOf(SelectionStep.Left), name = "amount")

        assertEquals(expected = "invoices[amount > 1].amount == \"200\"", actual = whenText(state = state))
    }

    @Test
    fun `a typed value stays typed when the row turns back into a simple condition`() {
        val state = stateOf(condition = "invoices[amount > 1].status == \"open\"")
        type(state = state, steps = listOf(SelectionStep.Right), text = "200")

        operandAt(state = state, steps = listOf(SelectionStep.Left)).write(pathOperand(dotted = "purpose"))
        RowForm.normalizeRow(state = state, rowId = rowId(state = state))
        assertEquals(expected = "purpose == \"200\"", actual = whenText(state = state))

        // What the condition editor does when another field is picked.
        val condition = assertIs<MutableConditionNode.Leaf>(value = state.conditionNodes.single()).inner
        condition.field = "amount"
        condition.valueType = "decimal"
        assertEquals(expected = "amount == 200", actual = whenText(state = state))
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private fun stateOf(condition: String): BuilderEditorState {
        val dsl = """
            rule "r" {
              when
                $condition
              then
                label "x"
            }
        """.trimIndent()
        return BuilderEditorState.fromBuilderRule(
            rule = RuleAstToBuilderMapper.map(rule = Parser(input = dsl).parseRules().single()),
        )
    }

    private fun rowId(state: BuilderEditorState): String {
        return state.conditionNodes.single().id
    }

    private fun operandAt(state: BuilderEditorState, steps: List<SelectionStep>): SelectionTarget.Operand {
        val target = SelectionResolver.resolveCondition(
            state = state,
            conditionId = rowId(state = state),
            steps = steps,
            catalog = catalog,
        )
        return assertIs(value = target)
    }

    /** What the literal editor writes for a keystroke: the text, without a kind. */
    private fun type(state: BuilderEditorState, steps: List<SelectionStep>, text: String) {
        operandAt(state = state, steps = steps).write(BuilderOperand.Literal(text = text))
    }

    /** Points the field path at [steps] at its sibling [name], keeping the segments before it. */
    private fun renameLast(state: BuilderEditorState, steps: List<SelectionStep>, name: String) {
        val target = operandAt(state = state, steps = steps)
        val field = assertIs<BuilderOperand.FieldRef>(value = target.operand)
        val path = field.path.dropLast(n = 1) + field.path.last().copy(name = name)
        target.write(field.copy(path = path))
    }

    private fun whenText(state: BuilderEditorState): String {
        val dsl = assertNotNull(actual = BuilderToRuleDsl.generate(state = state))
        return dsl.substringAfter(delimiter = "when").substringBefore(delimiter = "then").trim()
    }

    private companion object {
        /** From a `count(invoices[…])` row into its filter. */
        val FILTER: List<SelectionStep> = listOf(
            SelectionStep.Left,
            SelectionStep.Segment(index = 0),
            SelectionStep.Filter(index = 0),
        )
    }
}
