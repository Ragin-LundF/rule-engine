package ui.workbench.areas

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasNoClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import ui.workbench.workspace.runLoanSample
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/** T9.1: the Schema and Actions canvases (C-32) on the shipped Loan sample. */
@OptIn(ExperimentalTestApi::class)
class DeclarationCanvasFlowTest {

    @Test
    fun `a field read three times by one rule counts one rule, and a field read by four rules counts four`() {
        runLoanSample {
            onNodeWithText(text = "Schema").performClick()
            waitForIdle()

            onNodeWithText(text = "Input fields").assertExists()
            assertOneRow(name = "monthlyNetIncome", tag = "1 rule")
            assertOneRow(name = "creditScore", tag = "4 rules")
        }
    }

    @Test
    fun `the path and its type tag share one vertical centre`() {
        runLoanSample {
            onNodeWithText(text = "Schema").performClick()
            waitForIdle()

            val row = onAllNodes(matcher = hasText(text = "monthlyNetIncome") and hasText(text = "decimal"))
                .fetchSemanticsNodes().single().boundsInRoot
            val centres = listOf("monthlyNetIncome", "decimal").map { text ->
                onAllNodes(matcher = hasText(text = text) and hasNoClickAction(), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .map { node -> node.boundsInRoot }
                    .first { bounds -> bounds.top >= row.top && bounds.bottom <= row.bottom }
                    .center.y
            }

            assertTrue(
                actual = abs(x = centres[0] - centres[1]) <= CENTRE_TOLERANCE_PX,
                message = "the path is at ${centres[0]} and its type tag at ${centres[1]}",
            )
        }
    }

    @Test
    fun `the selected row says so and a read field is refused its removal`() {
        runLoanSample {
            onNodeWithText(text = "Schema").performClick()
            waitForIdle()

            onAllNodesWithText(text = "creditScore").onFirst().performClick()
            waitForIdle()

            assertSelectedRow(name = "creditScore")
            onAllNodesWithText(text = REMOVE).onFirst().performClick()
            waitForIdle()

            assertTrue(
                actual = onAllNodes(matcher = hasText(text = "Not removed: creditScore is read by", substring = true))
                    .fetchSemanticsNodes().isNotEmpty(),
            )
            assertOneRow(name = "creditScore", tag = "4 rules")
        }
    }

    @Test
    fun `an action emitted by two rules counts two and is refused its removal`() {
        runLoanSample {
            onNodeWithText(text = "Actions").performClick()
            waitForIdle()
            onNodeWithText(text = "Available actions").assertExists()
            assertOneRow(name = "requireDocument", tag = "2 rules")

            onAllNodesWithText(text = "requireDocument").onFirst().performClick()
            waitForIdle()
            assertSelectedRow(name = "requireDocument")
            onAllNodesWithText(text = REMOVE).onFirst().performClick()
            waitForIdle()

            assertTrue(
                actual = onAllNodes(
                    matcher = hasText(text = "Not removed: requireDocument is emitted by 2 rules", substring = true),
                ).fetchSemanticsNodes().isNotEmpty(),
            )
            assertOneRow(name = "requireDocument", tag = "2 rules")
        }
    }

    private fun DesktopComposeUiTest.assertOneRow(name: String, tag: String) {
        onAllNodes(matcher = hasText(text = name) and hasText(text = tag)).assertCountEquals(expectedSize = 1)
    }

    private fun DesktopComposeUiTest.assertSelectedRow(name: String) {
        onAllNodes(matcher = hasText(text = name) and isSelectedRow).assertCountEquals(expectedSize = 1)
    }

    private val isSelectedRow = SemanticsMatcher.expectValue(key = SemanticsProperties.Selected, expectedValue = true)

    private companion object {
        const val REMOVE = "×"
        const val CENTRE_TOLERANCE_PX = 2f
    }
}
