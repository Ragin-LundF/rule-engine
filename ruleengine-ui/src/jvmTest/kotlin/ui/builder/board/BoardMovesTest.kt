package ui.builder.board

import ruleengine.core.domain.dto.RuleBranch
import ruleengine.dsl.parser.Parser
import ui.builder.BuilderToRuleDsl
import ui.builder.RuleAstToBuilderMapper
import ui.builder.board.model.BoardMove
import ui.builder.board.model.DropTarget
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.mutable.moveConditionInto
import ui.builder.model.mutable.shiftCondition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The row menus' moves — the keyboard path to the board's drags — asserted on the written rule text. */
class BoardMovesTest {

    private fun stateOf(dsl: String): BuilderEditorState {
        return BuilderEditorState.fromBuilderRule(
            rule = RuleAstToBuilderMapper.map(rule = Parser(input = dsl).parseRules().single()),
        )
    }

    private fun generate(state: BuilderEditorState): String {
        return assertNotNull(actual = BuilderToRuleDsl.generate(state = state))
    }

    private fun List<BoardMove>.labels(): List<String> = map { move -> move.label }

    private fun List<BoardMove>.named(label: String): BoardMove = single { move -> move.label == label }

    private fun rule(whenLines: String, thenLines: String = "    tick \"x\""): String {
        // Line by line: both parts may span lines, which a trimIndent would re-indent.
        return listOf("""rule "r" {""", "  when", whenLines, "  then", thenLines, "}").joinToString(separator = "\n")
    }

    @Test
    fun `moving a row down an and-run swaps the two rows and keeps each place's join`() {
        val state = stateOf(dsl = rule(whenLines = "    p == 1\n    and q == 2\n    and s == 3"))
        val first = state.conditionNodes.first().id

        assertNull(actual = conditionMoves(state = state, nodeId = first).named(label = "Move down").run())

        assertEquals(
            expected = generate(state = stateOf(dsl = rule(whenLines = "    q == 2\n    and p == 1\n    and s == 3"))),
            actual = generate(state = state),
        )
    }

    @Test
    fun `a row held by an and is not swapped across an or, and the menu does not offer it`() {
        // `(p and q) or s` at one level never survives a parse (the parser brackets it), so the join is set in the
        // model.
        val state = stateOf(dsl = rule(whenLines = "    p == 1\n    and q == 2\n    and s == 3"))
        state.conditionNodes[2].joinToPrevious = "or"
        val before = generate(state = state)
        val second = state.conditionNodes[1].id

        assertEquals(expected = listOf("Move up"), actual = conditionMoves(state = state, nodeId = second).labels())
        assertNotNull(actual = state.shiftCondition(id = second, by = 1))
        assertEquals(expected = before, actual = generate(state = state))
    }

    @Test
    fun `rows joined by and swap even when an or follows them`() {
        val state = stateOf(dsl = rule(whenLines = "    p == 1\n    and q == 2\n    and s == 3"))
        state.conditionNodes[2].joinToPrevious = "or"
        val first = state.conditionNodes[0].id

        assertNull(actual = conditionMoves(state = state, nodeId = first).named(label = "Move down").run())

        assertEquals(
            expected = listOf("q == 2", "p == 1", "s == 3"),
            actual = state.conditionNodes.map { node -> BuilderToRuleDsl.renderRow(node = node) },
        )
        assertEquals(
            expected = listOf("", "and", "or"),
            actual = state.conditionNodes.map { node -> node.joinToPrevious },
        )
    }

    @Test
    fun `a row moved into an or group joins with or at the group's top, and the menu says so`() {
        val state = stateOf(dsl = rule(whenLines = "    q == 2\n    and p == 1\n    and (s == 3 or t == 4)"))
        val p = state.conditionNodes[1].id

        val move = conditionMoves(state = state, nodeId = p).named(label = "Move into group below, joined by OR")
        assertNull(actual = move.run())

        assertEquals(
            expected = generate(
                state = stateOf(dsl = rule(whenLines = "    q == 2\n    and (p == 1 or s == 3 or t == 4)")),
            ),
            actual = generate(state = state),
        )
    }

    @Test
    fun `a group that mixes joins takes no row, by drop or by menu`() {
        val state = stateOf(dsl = rule(whenLines = "    p == 1\n    and (s == 3 or t == 4 or u == 5)"))
        val group = state.conditionNodes[1] as MutableConditionNode.Group
        group.nodes[2].joinToPrevious = "and"
        val p = state.conditionNodes[0].id

        assertEquals(expected = listOf("Move down"), actual = conditionMoves(state = state, nodeId = p).labels())
        assertNotNull(
            actual = validateDrop(
                state = state,
                subject = BoardDragState.DragSubject.Row(nodeId = p),
                target = DropTarget.Group(groupId = group.id),
            ),
        )
        assertFalse(actual = state.moveConditionInto(id = p, groupId = group.id))
    }

    @Test
    fun `an outcome moves up inside its own list and to another branch`() {
        val state = stateOf(dsl = rule(whenLines = "    p == 1", thenLines = """
            |    tick "x"
            |    tock "y"
        """.trimMargin()))
        val second = state.actionsOf(branch = RuleBranch.THEN).last().id

        assertEquals(
            expected = listOf("Move up", "Move to Else", "Move to Not exists"),
            actual = statementMoves(state = state, statementId = second, branch = RuleBranch.THEN).labels(),
        )
        assertNull(
            actual = statementMoves(state = state, statementId = second, branch = RuleBranch.THEN)
                .named(label = "Move up").run(),
        )
        assertEquals(expected = second, actual = state.actionsOf(branch = RuleBranch.THEN).first().id)

        assertNull(
            actual = statementMoves(state = state, statementId = second, branch = RuleBranch.THEN)
                .named(label = "Move to Else").run(),
        )
        assertEquals(
            expected = listOf(second),
            actual = state.actionsOf(branch = RuleBranch.ELSE).map { action -> action.id },
        )
    }

    @Test
    fun `the only then outcome is offered no move out of then`() {
        val state = stateOf(dsl = rule(whenLines = "    p == 1"))
        val only = state.actionsOf(branch = RuleBranch.THEN).single().id

        assertEquals(
            expected = emptyList(),
            actual = statementMoves(state = state, statementId = only, branch = RuleBranch.THEN).labels(),
        )
    }
}
