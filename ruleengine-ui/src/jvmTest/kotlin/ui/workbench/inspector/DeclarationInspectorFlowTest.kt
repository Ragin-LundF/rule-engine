package ui.workbench.inspector

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import ui.editor.rules.sections.BACK
import ui.workbench.workspace.runLoanSample
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** T9.3: the Field and Action inspectors' "Show usages" and danger Remove (C-34) on the shipped Loan sample. */
@OptIn(ExperimentalTestApi::class)
class DeclarationInspectorFlowTest {

    @Test
    fun `removing a field a rule reads is refused from the Inspector and the field stays`() {
        runLoanSample {
            selectFieldRow(name = "creditScore")

            onNodeWithText(text = "Remove field").performScrollTo().performClick()
            waitForIdle()

            assertTrue(actual = hasNode(text = "Not removed: creditScore is read by"))
            onAllNodesWithText(text = "creditScore").onFirst().assertExists()
            onNodeWithText(text = "Remove field").assertExists()
        }
    }

    @Test
    fun `removing a field no rule reads is allowed from the Inspector`() {
        runLoanSample {
            onNodeWithText(text = "Schema").performClick()
            waitForIdle()
            onNodeWithText(text = "+ string").performClick()
            waitForIdle()
            onAllNodes(matcher = newRow).assertCountEquals(expectedSize = 1)
            onAllNodes(matcher = newRow).onFirst().performClick()
            waitForIdle()

            onNodeWithText(text = "Remove field").performScrollTo().performClick()
            waitForIdle()

            onAllNodes(matcher = newRow).assertCountEquals(expectedSize = 0)
            assertTrue(actual = !hasNode(text = "Not removed"))
        }
    }

    @Test
    fun `Show usages lists the rules reading the field and Hide usages folds them away`() {
        runLoanSample {
            selectFieldRow(name = "creditScore")
            val before = count(text = "price-prime")

            onNodeWithText(text = "Show usages").performScrollTo().performClick()
            waitForIdle()

            assertEquals(expected = before + 1, actual = count(text = "price-prime"))
            onNodeWithText(text = "Hide usages").performScrollTo().performClick()
            waitForIdle()
            assertEquals(expected = before, actual = count(text = "price-prime"))
        }
    }

    @Test
    fun `a rule named under Show usages opens, and Back returns to the field in the Inspector`() {
        runLoanSample {
            selectFieldRow(name = "creditScore")
            onNodeWithText(text = "Show usages").performScrollTo().performClick()
            waitForIdle()

            onNodeWithContentDescription(label = "Open rule price-prime").performScrollTo().performClick()
            waitForIdle()

            onAllNodesWithText(text = "Remove field").assertCountEquals(expectedSize = 0)
            onNodeWithContentDescription(label = BACK).performClick()
            waitForIdle()

            onNodeWithText(text = "Remove field").assertExists()
            onNodeWithText(text = "Show usages").assertExists()
        }
    }

    @Test
    fun `a rule named under an action's Show usages opens, and Back returns to the action`() {
        runLoanSample {
            selectActionRow(name = "requireDocument")
            onNodeWithText(text = "Show usages").performScrollTo().performClick()
            waitForIdle()

            onNodeWithContentDescription(label = "Open rule thin-collateral").performScrollTo().performClick()
            waitForIdle()

            onAllNodesWithText(text = "Remove action").assertCountEquals(expectedSize = 0)
            onNodeWithContentDescription(label = BACK).performClick()
            waitForIdle()

            onNodeWithText(text = "Remove action").assertExists()
        }
    }

    @Test
    fun `an action two rules emit is refused its removal from the Inspector and lists both rules`() {
        runLoanSample {
            selectActionRow(name = "requireDocument")
            val before = count(text = "thin-collateral")

            onNodeWithText(text = "Show usages").performScrollTo().performClick()
            waitForIdle()
            assertEquals(expected = before + 1, actual = count(text = "thin-collateral"))

            onNodeWithText(text = "Remove action").performScrollTo().performClick()
            waitForIdle()

            assertTrue(actual = hasNode(text = "Not removed: requireDocument is emitted by 2 rules"))
            onNodeWithText(text = "Remove action").assertExists()
        }
    }

    @Test
    fun `an action no rule emits is removed from the Inspector`() {
        runLoanSample {
            onNodeWithText(text = "Actions").performClick()
            waitForIdle()
            onNodeWithText(text = "+ action").performClick()
            waitForIdle()

            onNodeWithText(text = "Remove action").performScrollTo().performClick()
            waitForIdle()

            onAllNodesWithText(text = "Remove action").assertCountEquals(expectedSize = 0)
            assertTrue(actual = !hasNode(text = "Not removed"))
        }
    }

    @Test
    fun `an action's Inspector offers a first argument only while the list is empty`() {
        runLoanSample {
            onNodeWithText(text = "Actions").performClick()
            waitForIdle()
            onNodeWithText(text = "+ action").performClick()
            waitForIdle()

            assertTrue(actual = hasNode(text = "arg 1"))
            assertFalse(actual = hasNode(text = "+ integer"))
            assertTrue(actual = hasNode(text = "The rule language allows at most one argument per action."))

            onAllNodesWithText(text = "×").onLast().performScrollTo().performClick()
            waitForIdle()
            onNodeWithText(text = "+ integer").performScrollTo().performClick()
            waitForIdle()

            assertTrue(actual = hasNode(text = "arg 1"))
            assertFalse(actual = hasNode(text = "+ decimal"))
        }
    }

    @Test
    fun `the header's close button collapses the right panel`() {
        runLoanSample {
            selectFieldRow(name = "creditScore")
            onNodeWithText(text = "Remove field").assertExists()

            onNodeWithContentDescription(label = "Close Inspector").performClick()
            waitForIdle()

            onAllNodesWithText(text = "Remove field").assertCountEquals(expectedSize = 0)
            onAllNodesWithContentDescription(label = "Close Inspector").assertCountEquals(expectedSize = 0)
        }
    }

    @Test
    fun `Edit in Visual on the rule Inspector opens the rule in Visual`() {
        runLoanSample {
            val editor = onNode(matcher = hasSetTextAction())
            val text = editor.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
            editor.performTextInputSelection(selection = TextRange(index = text.indexOf(string = "rule \"") + 8))
            waitForIdle()
            onNodeWithText(text = "Inspector").performClick()
            waitForIdle()
            onAllNodesWithContentDescription(label = "Board").assertCountEquals(expectedSize = 0)

            onNodeWithText(text = "Edit in Visual").performClick()
            waitForIdle()

            onNodeWithContentDescription(label = "Board").assertExists()
        }
    }

    /** The row `+ string` adds: a `tags` field no rule reads. */
    private val newRow = hasText(text = "tags") and hasText(text = "unread")

    private fun DesktopComposeUiTest.selectFieldRow(name: String) {
        onNodeWithText(text = "Schema").performClick()
        waitForIdle()
        onAllNodesWithText(text = name).onFirst().performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.selectActionRow(name: String) {
        onNodeWithText(text = "Actions").performClick()
        waitForIdle()
        onAllNodesWithText(text = name).onFirst().performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.count(text: String): Int {
        return onAllNodesWithText(text = text).fetchSemanticsNodes().size
    }

    private fun DesktopComposeUiTest.hasNode(text: String): Boolean {
        return onAllNodes(matcher = hasText(text = text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }
}
