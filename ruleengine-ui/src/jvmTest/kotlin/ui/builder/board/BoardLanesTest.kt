package ui.builder.board

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ruleengine.core.domain.dto.RuleBranch
import ruleengine.dsl.parser.Parser
import ui.AppTheme
import ui.builder.BuilderToRuleDsl
import ui.builder.RuleAstToBuilderMapper
import ui.builder.board.model.DropTarget
import ui.builder.model.mutable.BuilderEditorState
import ui.theme.LocalWindowSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * C-15 on the Board: the stop refuses removal where `then` would be empty, the grip's menu moves an outcome from the
 * keyboard (and the focus stays on it), a drag works on the rule as it is now, the lane header adds, and a refused
 * drop says why where it would land.
 */
@OptIn(ExperimentalTestApi::class)
class BoardLanesTest {

    private val messages = mutableListOf<String>()
    private var edits = 0

    private fun stateOf(dsl: String): BuilderEditorState {
        return BuilderEditorState.fromBuilderRule(
            rule = RuleAstToBuilderMapper.map(rule = Parser(input = dsl).parseRules().single()),
        )
    }

    private fun ComposeUiTest.showLanes(state: BuilderEditorState, drag: BoardDragState = BoardDragState()) {
        setContent {
            CompositionLocalProvider(LocalWindowSize provides DpSize(width = 1_536.dp, height = 864.dp)) {
                AppTheme {
                    BoardLanes(
                        state = state,
                        catalogActions = emptyList(),
                        drag = drag,
                        selectedStatementId = null,
                        onSelectStatement = { _, _ -> },
                        onEdited = { edits++ },
                        onMessage = { message -> messages += message },
                    )
                }
            }
        }
    }

    @Test
    fun `the stop of a then holding nothing else is not removed, and says why`() = runDesktopComposeUiTest {
        val dsl = """
            rule "r" {
              when
                grade == "a"
              then
                stop
              else
                flag "miss"
            }
        """.trimIndent()
        val state = stateOf(dsl = dsl)
        showLanes(state = state)

        onNodeWithContentDescription(label = "Remove stop").performClick()
        waitForIdle()

        assertEquals(expected = 1, actual = messages.size)
        assertEquals(expected = 0, actual = edits)
        assertTrue(actual = state.stopOf(branch = RuleBranch.THEN))
    }

    @Test
    fun `an outcome moves to another branch by keyboard through its grip's menu`() = runDesktopComposeUiTest {
        val state = stateOf(dsl = """
            rule "r" {
              when
                p == 1
              then
                tick "x"
                tock "y"
            }
        """.trimIndent())
        val moved = state.actionsOf(branch = RuleBranch.THEN).last().id
        showLanes(state = state)

        onNodeWithContentDescription(label = "Move tock \"y\", opens menu").requestFocus()
            .performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()
        onNodeWithText(text = "Move to Else").requestFocus().performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()

        assertEquals(
            expected = listOf(moved),
            actual = state.actionsOf(branch = RuleBranch.ELSE).map { action -> action.id },
        )
        assertEquals(expected = 1, actual = edits)
        assertTrue(actual = messages.isEmpty())
    }

    @Test
    fun `an outcome moved down by keyboard keeps the focus on its own grip`() = runDesktopComposeUiTest {
        val state = stateOf(dsl = """
            rule "r" {
              when
                p == 1
              then
                tick "x"
                tock "y"
            }
        """.trimIndent())
        showLanes(state = state)

        val grip = onNodeWithContentDescription(label = "Move tick \"x\", opens menu")
        grip.requestFocus().performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()
        onNodeWithText(text = "Move down").requestFocus().performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()

        assertEquals(
            expected = listOf("tock", "tick"),
            actual = state.actionsOf(branch = RuleBranch.THEN).map { action -> action.name },
        )
        onNodeWithContentDescription(label = "Move tick \"x\", opens menu").assertIsFocused()
    }

    @Test
    fun `a drag after the rule is re-read moves in the rule as it is now`() = runDesktopComposeUiTest {
        val dsl = """
            rule "r" {
              when
                p == 1
              then
                tick "x"
                tock "y"
                tuck "w"
            }
        """.trimIndent()
        var current by mutableStateOf(value = stateOf(dsl = dsl))
        setContent {
            CompositionLocalProvider(LocalWindowSize provides DpSize(width = 1_536.dp, height = 864.dp)) {
                AppTheme {
                    BoardLanes(
                        state = current,
                        catalogActions = emptyList(),
                        drag = remember { BoardDragState() },
                        selectedStatementId = null,
                        onSelectStatement = { _, _ -> },
                        // As the editor does: the generated text is parsed again into a fresh state (same row ids).
                        onEdited = {
                            current = stateOf(dsl = assertNotNull(actual = BuilderToRuleDsl.generate(state = current)))
                        },
                        onMessage = { message -> messages += message },
                    )
                }
            }
        }

        dragToElse(grip = "Move tuck \"w\", opens menu")
        dragToElse(grip = "Move tock \"y\", opens menu")

        assertEquals(
            expected = listOf("tick"),
            actual = current.actionsOf(branch = RuleBranch.THEN).map { action -> action.name },
        )
        assertEquals(
            expected = setOf("tuck", "tock"),
            actual = current.actionsOf(branch = RuleBranch.ELSE).map { action -> action.name }.toSet(),
        )
    }

    private fun ComposeUiTest.dragToElse(grip: String) {
        val elseLane = onNodeWithText(text = "When false").fetchSemanticsNode().boundsInRoot
        val node = onNodeWithContentDescription(label = grip)
        val origin = node.fetchSemanticsNode().boundsInRoot.topLeft
        node.performMouseInput {
            moveTo(position = center)
            press()
        }
        node.performMouseInput { moveBy(delta = Offset(x = PAST_SLOP, y = 0f)) }
        node.performMouseInput { moveTo(position = elseLane.center - origin) }
        node.performMouseInput { release() }
        waitForIdle()
    }

    @Test
    fun `dragging the grip still moves an outcome, and opens no menu`() = runDesktopComposeUiTest {
        val state = stateOf(dsl = """
            rule "r" {
              when
                p == 1
              then
                tick "x"
                tock "y"
            }
        """.trimIndent())
        val moved = state.actionsOf(branch = RuleBranch.THEN).last().id
        showLanes(state = state)
        val elseLane = onNodeWithText(text = "When false").fetchSemanticsNode().boundsInRoot

        val grip = onNodeWithContentDescription(label = "Move tock \"y\", opens menu")
        val gripOrigin = grip.fetchSemanticsNode().boundsInRoot.topLeft
        grip.performMouseInput {
            moveTo(position = center)
            press()
        }
        grip.performMouseInput { moveBy(delta = Offset(x = PAST_SLOP, y = 0f)) }
        grip.performMouseInput { moveTo(position = elseLane.center - gripOrigin) }
        grip.performMouseInput { release() }
        waitForIdle()

        val inElse = state.actionsOf(branch = RuleBranch.ELSE).map { action -> action.id }
        assertEquals(expected = listOf(moved), actual = inElse)
        onNodeWithText(text = "Move to Else").assertDoesNotExist()
    }

    @Test
    fun `an outcome's remove icon removes it`() = runDesktopComposeUiTest {
        val state = stateOf(dsl = """
            rule "r" {
              when
                p == 1
              then
                tick "x"
                tock "y"
            }
        """.trimIndent())
        showLanes(state = state)

        onNodeWithContentDescription(label = "Remove Then outcome 2").performClick()
        waitForIdle()

        assertEquals(
            expected = listOf("tick"),
            actual = state.actionsOf(branch = RuleBranch.THEN).map { action -> action.name },
        )
        assertEquals(expected = 1, actual = edits)
    }

    @Test
    fun `adding an action to a lane without an actions catalog is refused, and says why`() = runDesktopComposeUiTest {
        val state = stateOf(dsl = """
            rule "r" {
              when
                p == 1
              then
                tick "x"
            }
        """.trimIndent())
        showLanes(state = state)

        onNodeWithContentDescription(label = "Add to Else, opens menu").performClick()
        waitForIdle()
        onNodeWithText(text = "Action").performClick()
        waitForIdle()

        assertEquals(
            expected = listOf("Link an actions schema first: an action needs a name from it."),
            actual = messages,
        )
        assertTrue(actual = state.actionsOf(branch = RuleBranch.ELSE).isEmpty())
    }

    @Test
    fun `a refused drop shows its reason on the lane under the pointer`() = runDesktopComposeUiTest {
        val state = stateOf(dsl = """
            rule "r" {
              when
                p == 1
              then
                tick "x"
            }
        """.trimIndent())
        val only = state.actionsOf(branch = RuleBranch.THEN).single().id
        val drag = BoardDragState()
        showLanes(state = state, drag = drag)
        val elseLane = onNodeWithText(text = "When false").fetchSemanticsNode().boundsInRoot

        runOnIdle {
            drag.start(
                subject = BoardDragState.DragSubject.Statement(
                    statementId = only,
                    from = DropTarget.Lane(branch = RuleBranch.THEN),
                ),
                at = elseLane.center,
            )
            drag.moveTo(at = elseLane.center) { subject, target ->
                validateDrop(state = state, subject = subject, target = target)
            }
        }
        waitForIdle()

        val reason = assertNotNull(actual = state.blockedMove(id = only, from = RuleBranch.THEN))
        onNodeWithText(text = reason).assertExists()
    }
}

/** A first move longer than the drag slop, so the drag starts before the pointer travels to the target. */
private const val PAST_SLOP = 40f
