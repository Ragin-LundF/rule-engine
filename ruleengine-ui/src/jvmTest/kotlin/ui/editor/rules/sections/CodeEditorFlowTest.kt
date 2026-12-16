package ui.editor.rules.sections

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import ui.workbench.workspace.WorkspaceLayout
import ui.workbench.workspace.runLoanSample
import ui.workbench.workspace.selectRule
import ui.workbench.workspace.showMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Code tab's editor in the real app on the shipped sample: where a click lands after Visual (F14), and find (F15).
 */
@OptIn(ExperimentalTestApi::class)
class CodeEditorFlowTest {

    @Test
    fun `the first click after Visual puts the caret there and keeps the scroll`() = runLoanSample {
        // The app's path: an edit in Visual (it rewrites the text, caret at 0), the Code tab and the wheel by mouse.
        showMode(mode = "Visual")
        selectRule(rule = "auto-approve")
        onAllNodes(matcher = hasText(text = "AND") and inWorkspace())[1].performScrollTo().performClick()
        waitForIdle()
        onNodeWithContentDescription(label = "Code").performMouseInput { click() }
        waitForIdle()
        scroller().performMouseInput {
            moveTo(position = center)
            scroll(delta = SCROLL_WHEEL)
        }
        waitForIdle()
        val scrolled = scrollValue()
        assertTrue(actual = scrolled > 0f)

        val view = scroller().fetchSemanticsNode().boundsInRoot
        val field = editor().fetchSemanticsNode().boundsInRoot
        val clicked = Offset(x = view.center.x - field.left, y = view.center.y - field.top)
        editor().performMouseInput {
            moveTo(position = clicked)
            press()
            release()
        }
        // The debounced checks and the caret's own effects have run as well.
        mainClock.advanceTimeBy(milliseconds = SETTLE_MS)
        waitForIdle()

        assertEquals(expected = scrolled, actual = scrollValue(), message = "the click must not scroll the editor")
        val firstClick = editorValue().selection
        // Once focused, the field places the caret itself: the first click has to land on the same spot.
        editor().performMouseInput { click(position = clicked) }
        waitForIdle()
        assertEquals(expected = editorValue().selection, actual = firstClick)
        assertTrue(actual = firstClick.start > 0)
    }

    @Test
    fun `Cmd F opens find and Enter selects each match in turn`() = runLoanSample {
        showMode(mode = "Code")
        editor().performMouseInput { click(position = Offset(x = 1f, y = 1f)) }
        editor().performKeyInput { withKeyDown(key = Key.MetaLeft) { pressKey(key = Key.F) } }
        waitForIdle()

        val find = onNode(
            matcher = hasContentDescription(value = "Find in code", substring = true) and hasSetTextAction(),
        )
        find.assertIsFocused()
        find.performTextInput(text = QUERY)
        find.performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()
        val text = editorValue().text
        val first = text.indexOf(string = QUERY, ignoreCase = true)
        assertEquals(expected = TextRange(start = first, end = first + QUERY.length), actual = editorValue().selection)

        find.performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()
        val second = text.indexOf(string = QUERY, startIndex = first + 1, ignoreCase = true)
        assertEquals(
            expected = TextRange(start = second, end = second + QUERY.length),
            actual = editorValue().selection,
        )
        onNode(matcher = hasContentDescription(value = "Find in code, 2 of", substring = true)).assertExists()

        find.performKeyInput { pressKey(key = Key.Escape) }
        waitForIdle()
        onNode(matcher = hasContentDescription(value = "Find in code", substring = true)).assertDoesNotExist()
        editor().assertIsFocused()
    }

    @Test
    fun `the Code editor grip resizes with Down and Up and Enter goes back to the default height`() = runLoanSample {
        showMode(mode = "Code")
        val default = viewportHeight()
        onNodeWithContentDescription(label = GRIP).performSemanticsAction(key = SemanticsActions.RequestFocus)

        onNodeWithContentDescription(label = GRIP).performKeyInput { pressKey(key = Key.DirectionDown) }
        waitForIdle()
        assertTrue(actual = viewportHeight() > default, message = "Down did not grow the editor")

        onNodeWithContentDescription(label = GRIP).performKeyInput { pressKey(key = Key.DirectionUp) }
        onNodeWithContentDescription(label = GRIP).performKeyInput { pressKey(key = Key.DirectionUp) }
        waitForIdle()
        assertTrue(actual = viewportHeight() < default, message = "Up did not shrink the editor")

        onNodeWithContentDescription(label = GRIP).performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()
        assertEquals(expected = default, actual = viewportHeight())
    }

    private fun DesktopComposeUiTest.viewportHeight(): Float {
        return scroller().fetchSemanticsNode().boundsInRoot.height
    }

    private fun DesktopComposeUiTest.editor(): SemanticsNodeInteraction {
        return onNode(matcher = autoApproveText())
    }

    private fun DesktopComposeUiTest.scroller(): SemanticsNodeInteraction {
        return onNode(
            matcher = hasScrollAction() and
                hasAnyDescendant(matcher = autoApproveText()),
        )
    }

    private fun DesktopComposeUiTest.scrollValue(): Float {
        return scroller().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
    }

    private fun DesktopComposeUiTest.editorValue(): TextFieldValue {
        val node = editor().fetchSemanticsNode()
        return TextFieldValue(
            text = node.config[SemanticsProperties.EditableText].text,
            selection = node.config[SemanticsProperties.TextSelectionRange],
        )
    }

    private fun inWorkspace() = hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.WORKSPACE_TAG))

    private fun autoApproveText() = hasSetTextAction() and hasText(text = "rule \"auto-approve\"", substring = true)

    private companion object {
        const val SCROLL_WHEEL = 40f
        const val SETTLE_MS = 2_000L
        const val GRIP = "Resize code editor"
        const val QUERY = "approve"
    }
}
