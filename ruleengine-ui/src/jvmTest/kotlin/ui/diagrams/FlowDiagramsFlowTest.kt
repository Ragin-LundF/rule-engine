package ui.diagrams

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import ui.workbench.workspace.runLoanSample
import ui.workbench.workspace.showMode
import kotlin.test.Test

/** C-31 in the real editor on the Loan Decisioning sample: the outcome map and the field flow. */
@OptIn(ExperimentalTestApi::class)
class FlowDiagramsFlowTest {

    @Test
    fun `the outcome map counts the rules that can decide one value`() {
        runLoanSample {
            showMode(mode = "Diagram")
            onNodeWithText(text = "Outcome map").performClick()

            onNodeWithText(text = "OUTCOMES BY VALUE").assertExists()
            onNodeWithContentDescription(label = "Outcome decision:decline, 3 rules can decide this").assertExists()
            onNodeWithContentDescription(label = "Outcome decision:approve, 1 rule decides this").assertExists()
        }
    }

    @Test
    fun `selecting an outcome keeps only the rules that decide it on the paths`() {
        runLoanSample {
            showMode(mode = "Diagram")
            onNodeWithText(text = "Outcome map").performClick()

            onNodeWithContentDescription(label = "Outcome decision:approve, 1 rule decides this")
                .performScrollTo().performClick()
            waitForIdle()

            onNodeWithContentDescription(label = "Outcome decision:approve, 1 rule decides this, selected")
                .assertExists()
            onNodeWithContentDescription(label = "Rule auto-approve, on the selected paths").assertExists()
            onNodeWithContentDescription(label = "Rule decline-no-headroom, not on the selected paths").assertExists()
            onNodeWithContentDescription(label = "Clear selection", substring = true).assertHasClickAction()
        }
    }

    @Test
    fun `clearing the selection lights every node again`() {
        runLoanSample {
            showMode(mode = "Diagram")
            onNodeWithText(text = "Outcome map").performClick()
            onNodeWithContentDescription(label = "Outcome decision:approve, 1 rule decides this")
                .performScrollTo().performClick()

            onNodeWithContentDescription(label = "Clear selection", substring = true).performScrollTo().performClick()
            waitForIdle()

            onAllNodesWithContentDescription(label = "not on the selected paths", substring = true)
                .assertCountEquals(expectedSize = 0)
            onNodeWithText(text = "All connections").assertExists()
        }
    }

    @Test
    fun `selecting a field isolates its readers and leaves the rules that do not read it off the paths`() {
        runLoanSample {
            showMode(mode = "Diagram")
            onNodeWithText(text = "Field flow").performClick()

            onNode(matcher = describedAs(start = "Field creditScore, ")).performScrollTo().performClick()
            waitForIdle()

            onNode(matcher = describedAs(start = "Field creditScore, ", end = ", selected")).assertExists()
            onNode(matcher = describedAs(start = "Rule auto-approve, ", end = ", on the selected paths")).assertExists()
            onNode(
                matcher = describedAs(
                    start = "Rule arrears-on-existing-commitment, ",
                    end = ", not on the selected paths",
                ),
            ).assertExists()
            onNode(matcher = describedAs(start = "Field requestedAmount, ", end = ", not on the selected paths"))
                .assertExists()
        }
    }

    private fun describedAs(start: String, end: String = ""): SemanticsMatcher {
        return SemanticsMatcher(description = "description $start…$end") { node ->
            val text = node.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull().orEmpty()
            text.startsWith(prefix = start) && text.endsWith(suffix = end)
        }
    }

    @Test
    fun `a field no rule reads is marked unused`() {
        runLoanSample {
            showMode(mode = "Diagram")
            onNodeWithText(text = "Field flow").performClick()

            onAllNodesWithContentDescription(label = ", Unused", substring = true)[0].assertExists()
        }
    }

    @Test
    fun `a single rule left in view offers its route to the Builder`() {
        runLoanSample {
            showMode(mode = "Diagram")
            onNodeWithText(text = "Outcome map").performClick()
            onNodeWithContentDescription(label = "Outcome decision:approve, 1 rule decides this")
                .performScrollTo().performClick()
            waitForIdle()

            onNodeWithContentDescription(label = "Edit rule auto-approve").assertHasClickAction()
        }
    }
}
