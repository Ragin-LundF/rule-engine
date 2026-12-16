package ui.workbench.history

import ruleengine.core.domain.dto.RuleBranch
import ruleengine.dsl.parser.Parser
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.selection.SelectionStep
import ui.workbench.model.InspectorItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/** A location is restored into a fresh parse of its rule, where every row has another id. */
class PositionalSelectionTest {

    private val dsl = """
        rule "refer" {
          when
            ${'$'}ratio > 0.35
            and (sum(loans.balance) > 100
            or count(loans) >= 2)
          then
            decision "refer"
            set reason = "debt"
        }
    """.trimIndent()

    @Test
    fun `a nested row and its drill path come back in a re-parsed rule`() {
        val before = stateOf(dsl = dsl)
        val after = stateOf(dsl = dsl)
        val item = InspectorItem.Condition(
            conditionId = secondInGroup(state = before),
            steps = listOf(SelectionStep.Left),
        )

        val restored = PositionalSelection.resolve(
            item = item,
            anchor = PositionalSelection.anchorOf(item = item, state = before),
            state = after,
        )

        assertNotEquals(illegal = secondInGroup(state = before), actual = secondInGroup(state = after))
        assertEquals(expected = item.copy(conditionId = secondInGroup(state = after)), actual = restored)
    }

    @Test
    fun `a set row is found again by its place among the variables`() {
        val before = stateOf(dsl = dsl)
        val after = stateOf(dsl = dsl)
        val item = InspectorItem.Statement(
            branch = RuleBranch.THEN,
            statementId = before.variablesOf(branch = RuleBranch.THEN).single().id,
        )

        val restored = PositionalSelection.resolve(
            item = item,
            anchor = PositionalSelection.anchorOf(item = item, state = before),
            state = after,
        )

        assertEquals(
            expected = item.copy(statementId = after.variablesOf(branch = RuleBranch.THEN).single().id),
            actual = restored,
        )
    }

    @Test
    fun `a position the rule no longer has resolves to nothing`() {
        val before = stateOf(dsl = dsl)
        val group = "\n    and (sum(loans.balance) > 100\n    or count(loans) >= 2)"
        val shorter = stateOf(dsl = dsl.replace(oldValue = group, newValue = ""))
        val item = InspectorItem.Condition(conditionId = secondInGroup(state = before))

        assertNull(
            actual = PositionalSelection.resolve(
                item = item,
                anchor = PositionalSelection.anchorOf(item = item, state = before),
                state = shorter,
            ),
        )
    }

    @Test
    fun `after the rows shifted the row now in the recorded place is not selected`() {
        val before = stateOf(dsl = dsl)
        val inserted = "    and (count(loans) >= 3\n    or sum(loans.balance) > 100"
        val shifted = stateOf(dsl = dsl.replace(oldValue = "    and (sum(loans.balance) > 100", newValue = inserted))
        val item = InspectorItem.Condition(conditionId = firstInGroup(state = before))

        assertNull(
            actual = PositionalSelection.resolve(
                item = item,
                anchor = PositionalSelection.anchorOf(item = item, state = before),
                state = shifted,
            ),
        )
    }

    @Test
    fun `a row whose id still exists stays selected wherever it moved`() {
        val state = stateOf(dsl = dsl)
        val item = InspectorItem.Condition(conditionId = secondInGroup(state = state))
        val staleAnchor = PositionalSelection.anchorOf(item = item, state = state)?.copy(path = listOf(0))

        assertEquals(
            expected = item,
            actual = PositionalSelection.resolve(item = item, anchor = staleAnchor, state = state),
        )
    }

    private fun firstInGroup(state: BuilderEditorState): String {
        return (state.conditionNodes[1] as MutableConditionNode.Group).nodes[0].id
    }

    private fun secondInGroup(state: BuilderEditorState): String {
        return (state.conditionNodes[1] as MutableConditionNode.Group).nodes[1].id
    }

    private fun stateOf(dsl: String): BuilderEditorState {
        val rule = RuleAstToBuilderMapper.map(rule = Parser(input = dsl).parseRules().single())
        return BuilderEditorState.fromBuilderRule(rule = rule)
    }
}
