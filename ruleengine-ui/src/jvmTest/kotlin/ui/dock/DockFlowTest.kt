package ui.dock

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.workbench.workspace.COMPLEX_RULE_NAME
import ui.workbench.workspace.codeEditorOf
import ui.workbench.workspace.codeTextOf
import ui.workbench.workspace.runLoanSample
import ui.workbench.workspace.selectRule
import ui.workbench.workspace.showMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The dock in the real editor: its grip, Wrap, the active line and the Checks count. */
@OptIn(ExperimentalTestApi::class)
class DockFlowTest {

    @Test
    fun `double-clicking the grip puts the preview back to 116 dp`() = runComplexRule {
        assertEquals(expected = DEFAULT_PREVIEW_DP, actual = previewHeightDp())

        onNodeWithContentDescription(label = GRIP).performMouseInput {
            moveTo(position = center)
            press()
            moveBy(delta = Offset(x = 0f, y = -80f * density))
            release()
        }
        waitForIdle()
        assertTrue(actual = previewHeightDp() > DEFAULT_PREVIEW_DP + 40f, message = "the drag did not grow the dock")

        onNodeWithContentDescription(label = GRIP).performMouseInput { doubleClick() }
        waitForIdle()
        assertEquals(expected = DEFAULT_PREVIEW_DP, actual = previewHeightDp())
    }

    @Test
    fun `the focused grip resizes with Up and Down and Enter or Home resets to 116 dp`() = runComplexRule {
        onNodeWithContentDescription(label = GRIP).performSemanticsAction(key = SemanticsActions.RequestFocus)

        onNodeWithContentDescription(label = GRIP).performKeyInput { pressKey(key = Key.DirectionUp) }
        assertEquals(expected = DEFAULT_PREVIEW_DP + KEY_STEP_DP, actual = previewHeightDp())

        onNodeWithContentDescription(label = GRIP).performKeyInput { pressKey(key = Key.DirectionDown) }
        onNodeWithContentDescription(label = GRIP).performKeyInput { pressKey(key = Key.DirectionDown) }
        assertEquals(expected = DEFAULT_PREVIEW_DP - KEY_STEP_DP, actual = previewHeightDp())

        onNodeWithContentDescription(label = GRIP).performKeyInput { pressKey(key = Key.Enter) }
        assertEquals(expected = DEFAULT_PREVIEW_DP, actual = previewHeightDp())

        onNodeWithContentDescription(label = GRIP).performKeyInput { pressKey(key = Key.DirectionUp) }
        onNodeWithContentDescription(label = GRIP).performKeyInput { pressKey(key = Key.MoveHome) }
        assertEquals(expected = DEFAULT_PREVIEW_DP, actual = previewHeightDp())
    }

    @Test
    fun `the dock tabs are tabs and the copy button is named Copy`() = runComplexRule {
        onAllNodes(matcher = SemanticsMatcher.expectValue(key = SemanticsProperties.Role, expectedValue = Role.Tab))
            .assertCountEquals(expectedSize = 2)
        onNodeWithText(text = "Copy").assertExists()
    }

    @Test
    fun `Wrap toggles, is reported as a toggle, and wraps the preview to its width`() = runComplexRule {
        onNodeWithText(text = "Wrap off").assertIsOff()
        val unwrapped = previewTextSize()

        onNodeWithText(text = "Wrap off").performClick()
        waitForIdle()

        onNodeWithText(text = "Wrap on").assertIsOn()
        val wrapped = previewTextSize()
        assertTrue(
            actual = wrapped.first <= previewWidth() && wrapped.second >= unwrapped.second,
            message = "wrapped $wrapped, unwrapped $unwrapped, view ${previewWidth()}",
        )
    }

    @Test
    fun `the selected row's line is marked full width with a start bar, a hand-wrapped row over both lines`() =
        runComplexRule {
            editRow()
            val single = activeBand()
            assertTrue(actual = single.isNotEmpty(), message = "no full-width active line in the dock")
            assertEquals(expected = PrimaryBlue.toArgb(), actual = barColourAt(row = single.first()))

            showMode(mode = "Code")
            val wrappedText = codeTextOf(rule = COMPLEX_RULE_NAME).replace(oldValue = ROW_START, newValue = ROW_WRAPPED)
            codeEditorOf(rule = COMPLEX_RULE_NAME).performTextReplacement(text = wrappedText)
            waitForIdle()
            showMode(mode = "Visual")
            editRow()

            val wrapped = activeBand()
            assertTrue(
                actual = wrapped.size >= single.size * 3 / 2,
                message = "the wrapped row's band is ${wrapped.size} px, one line is ${single.size} px",
            )
        }

    @Test
    fun `the Checks tab carries its count, amber when something is open`() = runComplexRule {
        onNode(matcher = hasText(text = "Checks") and hasText(text = "0") and hasClickAction()).assertExists()

        showMode(mode = "Code")
        val broken = codeTextOf(rule = COMPLEX_RULE_NAME).replace(oldValue = "then", newValue = "thenn")
        codeEditorOf(rule = COMPLEX_RULE_NAME).performTextReplacement(text = broken)
        showMode(mode = "Visual")
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithChecksCount().none { count -> count == "0" } && onAllNodesWithChecksCount().isNotEmpty()
        }
    }

    private fun DesktopComposeUiTest.onAllNodesWithChecksCount(): List<String> {
        return onAllNodes(matcher = hasText(text = "Checks") and hasClickAction()).fetchSemanticsNodes()
            .mapNotNull { node ->
                node.config[SemanticsProperties.Text].map { part -> part.text }.firstOrNull { part -> part != "Checks" }
            }
    }

    private fun runComplexRule(block: DesktopComposeUiTest.() -> Unit) {
        runLoanSample {
            showMode(mode = "Visual")
            selectRule(rule = COMPLEX_RULE_NAME)
            block()
        }
    }

    private fun DesktopComposeUiTest.editRow() {
        onNodeWithContentDescription(label = "Edit condition 2.1").performScrollTo().performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.previewHeightDp(): Float {
        return onNodeWithTag(testTag = DOCK_PREVIEW_TAG).fetchSemanticsNode().size.height / density.density
    }

    private fun DesktopComposeUiTest.previewWidth(): Int {
        return onNodeWithTag(testTag = DOCK_PREVIEW_TAG).fetchSemanticsNode().size.width
    }

    private fun DesktopComposeUiTest.previewTextSize(): Pair<Int, Int> {
        val dockText = hasText(text = "rule \"$COMPLEX_RULE_NAME\"", substring = true) and !hasSetTextAction()
        val size = onNode(matcher = dockText).fetchSemanticsNode().size
        return size.width to size.height
    }

    /** The pixel rows of the preview's right edge that carry the active line's fill. */
    private fun DesktopComposeUiTest.activeBand(): List<Int> {
        val image = onNodeWithTag(testTag = DOCK_PREVIEW_TAG).captureToImage().toPixelMap()
        val glow = PrimaryGlow.toArgb()
        return (0 until image.height).filter { row -> image[image.width - 2, row].toArgb() == glow }
    }

    private fun DesktopComposeUiTest.barColourAt(row: Int): Int {
        return onNodeWithTag(testTag = DOCK_PREVIEW_TAG).captureToImage().toPixelMap()[1, row].toArgb()
    }

    private companion object {
        const val DEFAULT_PREVIEW_DP = 116f
        const val GRIP = "Resize dock"
        const val KEY_STEP_DP = 16f
        const val ROW_START = "sum(take(sortBy(existingLoans"
        const val ROW_WRAPPED = "sum(\n    take(sortBy(existingLoans"
    }
}
