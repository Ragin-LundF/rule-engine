package ui.workbench.history

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.InternalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import ruleengine.dsl.parser.Parser
import ui.AppCloseController
import ui.AppHistoryController
import ui.AppTheme
import ui.Bg
import ui.RuleEditor
import ui.builder.BuilderRulesController
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.outline.INLINE_EDITOR_TAG
import ui.editor.rules.RuleEditorState
import ui.findRuleBlockRange
import ui.project.ProjectWorkspace
import ui.workbench.RuleWorkbenchViewModel
import ui.workbench.model.InspectorItem
import ui.workbench.model.history.RowAnchor
import ui.workbench.workspace.COMPLEX_RULE_NAME
import ui.workbench.workspace.COMPLEX_SAMPLE_NAME
import ui.workbench.workspace.WorkspaceLayout
import ui.workbench.workspace.loadSample
import ui.workbench.workspace.openComplexCondition
import ui.workbench.workspace.selectComplexRule
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Back and Forward through the real app: the jump sites record, and a step restores file, mode, rule,
 * selection path and scroll through the writers that own them.
 */
@OptIn(ExperimentalTestApi::class)
class WorkbenchNavigatorTest {

    private val history = AppHistoryController()

    @Test
    fun `back twice restores the rule, its file, mode, selection and scroll`() {
        runApp {
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            openFile(name = A_FILE)
            selectComplexRule()
            onAllNodes(
                matcher = hasText(text = "sum(") and
                    hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.WORKSPACE_TAG)),
            )[0].performScrollTo().performClick()
            waitForIdle()
            outline().performSemanticsAction(key = SemanticsActions.ScrollBy) { scrollBy ->
                val _ = scrollBy(0f, SCROLL_PX)
            }
            waitForIdle()
            val scrolled = outlineScroll()
            assertTrue(actual = scrolled > 0f, message = "the rule does not scroll, so the test would prove nothing")

            selectInNavigator(ruleId = B_RULE)
            assertFileShown(name = B_FILE)
            onNodeWithText(text = "Schema").performClick()
            waitForIdle()
            onAllNodesWithText(text = "product").onFirst().performClick()
            waitForIdle()

            pressHistoryKey(key = Key.DirectionLeft)
            assertFileShown(name = B_FILE)
            onNode(matcher = hasText(text = "· $B_RULE", substring = true)).assertExists()

            pressHistoryKey(key = Key.DirectionLeft)
            assertFileShown(name = A_FILE)
            onNodeWithContentDescription(label = "Visual").assertIsSelected()
            onNode(matcher = hasText(text = "· $COMPLEX_RULE_NAME", substring = true)).assertExists()
            onNode(matcher = hasText(text = "Left value · Esc to go up")).assertExists()
            onNodeWithTag(testTag = INLINE_EDITOR_TAG).assertExists()
            assertEquals(expected = scrolled, actual = outlineScroll())
        }
    }

    @Test
    fun `Done in the inline editor goes up to the rule and closes the editor`() {
        runApp {
            openComplexCondition()
            onNode(matcher = hasText(text = "Editing left value")).assertExists()

            onNodeWithText(text = "Done").performClick()
            waitForIdle()

            onAllNodes(matcher = hasTestTag(testTag = INLINE_EDITOR_TAG)).assertCountEquals(expectedSize = 0)
            onAllNodesWithText(text = "Esc to go up", substring = true).assertCountEquals(expectedSize = 0)
            onNode(matcher = hasText(text = "· $COMPLEX_RULE_NAME", substring = true)).assertExists()
        }
    }

    @Test
    fun `back skips a deleted rule and says so`() {
        runApp {
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            selectComplexRule()
            selectInNavigator(ruleId = B_RULE)
            selectInNavigator(ruleId = C_RULE)

            deleteRuleInCode(ruleId = B_RULE)
            // Out of the text field, which keeps Alt+← for moving the caret by word.
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            pressHistoryKey(key = Key.DirectionLeft)

            onNode(matcher = hasText(text = "· $COMPLEX_RULE_NAME", substring = true)).assertExists()
            val skipped = onAllNodes(matcher = hasText(text = SKIPPED, substring = true)).fetchSemanticsNodes()
            assertTrue(
                actual = skipped.isNotEmpty(),
                message = "no status message for the skipped place",
            )
        }
    }

    @Test
    fun `typing, caret moves, mode tabs and row clicks are not places to go back to`() {
        runApp {
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            selectComplexRule()
            assertTrue(actual = runOnIdle { history.canBack() }, message = "choosing a rule is a jump")

            onAllNodes(
                matcher = hasText(text = "sum(") and
                    hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.WORKSPACE_TAG)),
            )[0].performScrollTo().performClick()
            waitForIdle()
            onNodeWithContentDescription(label = "Code").performClick()
            waitForIdle()
            val code = onNode(
                matcher = hasSetTextAction() and hasText(text = "rule \"$COMPLEX_RULE_NAME\"", substring = true),
            )
            code.performTextInputSelection(selection = TextRange(index = 0))
            code.performTextInput(text = "\n")
            code.performTextInputSelection(selection = TextRange(index = 1))
            waitForIdle()
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()

            pressHistoryKey(key = Key.DirectionLeft)

            assertFalse(actual = runOnIdle { history.canBack() }, message = "something besides the jump was recorded")
        }
    }

    /**
     * The window hands an Esc nobody handled to the open menu, which closes on it — so the workspace must
     * leave it alone while the menu is open, and take it once the menu is closed.
     */
    @Test
    fun `esc with a dropdown open is the menu's, not a step up a level`() {
        runApp {
            openComplexCondition()
            val trigger = onAllNodes(
                matcher = SemanticsMatcher.expectValue(key = SemanticsProperties.Role, expectedValue = DROPDOWN) and
                    hasAnyAncestor(matcher = hasTestTag(testTag = INLINE_EDITOR_TAG)),
            ).onFirst()
            val chosen = trigger.fetchSemanticsNode().config[SemanticsProperties.Text].first().text
            trigger.performScrollTo().performClick()
            waitForIdle()

            assertFalse(actual = pressEscape(), message = "Esc was taken while the menu was open")
            onNode(matcher = hasText(text = "Left value · Esc to go up")).assertExists()

            // Choosing the value it already has closes the menu and changes nothing.
            onNode(matcher = hasText(text = chosen) and hasAnyAncestor(matcher = isPopup())).performClick()
            waitForIdle()
            assertTrue(actual = pressEscape(), message = "Esc did not go up a level once the menu was closed")
            onAllNodes(matcher = hasText(text = "Left value · Esc to go up")).assertCountEquals(expectedSize = 0)
        }
    }

    @Test
    fun `a condition leaf selects the row at its position, also among rows written alike`() {
        val rows = conditionRulePicked(text = TWINS, anchor = RowAnchor(path = listOf(1), fingerprint = "gross > 100"))

        val twin = rows.nodes[1]
        assertEquals(expected = InspectorItem.Condition(conditionId = twin.id), actual = rows.selected)
        assertTrue(actual = rows.nodes[0].id != twin.id)
    }

    @Test
    fun `a condition leaf inside a group selects the row of that group`() {
        val rows = conditionRulePicked(
            text = GROUPED,
            anchor = RowAnchor(path = listOf(1, 1), fingerprint = "c == 3"),
        )

        val inner = (rows.nodes[1] as MutableConditionNode.Group).nodes[1]
        assertEquals(expected = InspectorItem.Condition(conditionId = inner.id), actual = rows.selected)
    }

    @Test
    fun `a condition leaf whose row was edited meanwhile selects the rule`() {
        val rows = conditionRulePicked(text = TWINS, anchor = RowAnchor(path = listOf(1), fingerprint = "gross > 7"))

        assertEquals(expected = InspectorItem.Rule(id = "r"), actual = rows.selected)
    }

    private class PickedRows(val nodes: List<MutableConditionNode>, val selected: InspectorItem?)

    /** [text] holds the rule "r"; the navigator opens the leaf at [anchor] and settles on the rule. */
    private fun conditionRulePicked(text: String, anchor: RowAnchor): PickedRows {
        val state = RuleEditorState(scope = CoroutineScope(context = EmptyCoroutineContext))
        state.ruleValue.value = TextFieldValue(text = text)
        val builderRules = BuilderRulesController(ruleText = { state.ruleValue.value.text }, onRuleTextChange = {})
        val rules = Parser(input = text).parseRules().map { rule -> RuleAstToBuilderMapper.map(rule = rule) }
        builderRules.rebuildStateMap(rules = rules)
        builderRules.syncSelection(rules = rules, preferredId = null)
        val viewModel = RuleWorkbenchViewModel()
        val navigator = WorkbenchNavigator(
            state = state,
            workspace = ProjectWorkspace(state = state),
            builderRules = builderRules,
            viewModel = viewModel,
            canvasScroll = ScrollState(initial = 0),
            onSkipped = {},
        )

        navigator.openCondition(ruleId = "r", anchor = anchor)
        runBlocking { navigator.settle(activeRuleId = "r") }

        return PickedRows(
            nodes = builderRules.activeState().conditionNodes,
            selected = viewModel.state.value.selectedInspectorItem,
        )
    }

    private fun runApp(block: DesktopComposeUiTest.() -> Unit) {
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                AppTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                        RuleEditor(
                            closeController = AppCloseController(),
                            historyController = history,
                        )
                    }
                }
            }
            loadSample(name = COMPLEX_SAMPLE_NAME)
            block()
        }
    }

    /** The binding chip's menu, which is also a jump. */
    private fun DesktopComposeUiTest.openFile(name: String) {
        onNodeWithContentDescription(label = "File: All files", substring = true).performClick()
        waitForIdle()
        onNode(matcher = hasText(text = name) and hasAnyAncestor(matcher = isPopup())).performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.selectInNavigator(ruleId: String) {
        onNode(
            matcher = hasText(text = ruleId) and
                hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.NAVIGATOR_TAG)),
        ).performScrollTo().performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.assertFileShown(name: String) {
        // The chip shows a compact name; its accessible name carries the whole path.
        onNode(matcher = hasContentDescription(value = "$name, opens file menu", substring = true)).assertExists()
    }

    /** The chord as the window hands it on, after its content had the chance to keep it. */
    @OptIn(InternalComposeUiApi::class)
    private fun DesktopComposeUiTest.pressHistoryKey(key: Key) {
        val handled = runOnIdle {
            history.handleKey(event = KeyEvent(key = key, type = KeyEventType.KeyDown, isAltPressed = true))
        }
        assertTrue(actual = handled, message = "the editor did not take the history key")
        waitForIdle()
    }

    /**
     * Through the scene, as the window delivers it: to the focused layer, which is the menu while it is open.
     * True when the content handled it.
     */
    @OptIn(InternalComposeUiApi::class, InternalTestApi::class)
    private fun DesktopComposeUiTest.pressEscape(): Boolean {
        val handled = runOnUiThread {
            val down = scene.sendKeyEvent(keyEvent = KeyEvent(key = Key.Escape, type = KeyEventType.KeyDown))
            scene.sendKeyEvent(keyEvent = KeyEvent(key = Key.Escape, type = KeyEventType.KeyUp))
            down
        }
        waitForIdle()
        return handled
    }

    /** The outline is the scroll container that holds the open editor. */
    private fun DesktopComposeUiTest.outline(): SemanticsNodeInteraction {
        return onNode(
            matcher = SemanticsMatcher.keyIsDefined(key = SemanticsProperties.VerticalScrollAxisRange) and
                hasAnyDescendant(matcher = hasTestTag(testTag = INLINE_EDITOR_TAG)),
        )
    }

    private fun DesktopComposeUiTest.outlineScroll(): Float {
        return outline().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
    }

    /** Deletes the rule's block in the Code tab, the way an author would, without leaving the area. */
    private fun DesktopComposeUiTest.deleteRuleInCode(ruleId: String) {
        onNodeWithContentDescription(label = "Code").performClick()
        waitForIdle()
        val editor = onNode(matcher = hasSetTextAction() and hasText(text = "rule \"$ruleId\"", substring = true))
        val text = editor.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        val block = findRuleBlockRange(fullText = text, ruleId = ruleId) ?: error("no block for $ruleId")
        editor.performTextReplacement(text = text.removeRange(range = block))
        waitForIdle()
    }

    private companion object {
        const val WIDTH = 1440
        const val HEIGHT = 900
        const val SCROLL_PX = 200f
        const val A_FILE = "underwriting-decision.rule"
        const val B_FILE = "risk-pricing.rule"
        const val B_RULE = "price-prime"
        const val C_RULE = "auto-approve"
        val DROPDOWN = Role.DropdownList
        const val SKIPPED = "Skipped 1 place that no longer exists"
        const val TWINS = """
            rule "r" {
              when
                gross > 100
                and gross > 100
              then
                mark "a"
            }
        """.trimIndent()
        const val GROUPED =
            """
                rule "r" {
                  when
                    a == 1
                    and (b == 2 or c == 3)
                  then
                    mark "a"
                }
            """.trimIndent()
    }
}
