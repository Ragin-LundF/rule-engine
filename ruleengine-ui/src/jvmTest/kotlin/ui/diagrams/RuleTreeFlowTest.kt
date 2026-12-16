package ui.diagrams

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import ui.builder.outline.INLINE_EDITOR_TAG
import ui.workbench.workspace.COMPLEX_RULE_NAME
import ui.workbench.workspace.runLoanSample
import ui.workbench.workspace.selectRule
import ui.workbench.workspace.showMode
import kotlin.test.Test

/** C-29 in the real editor on the Loan Decisioning sample: the rule trees of Diagram mode. */
@OptIn(ExperimentalTestApi::class)
class RuleTreeFlowTest {

    @Test
    fun `a nested group is an OR box inside the rule's AND box and each leaf says what the DSL says`() {
        runLoanSample {
            showMode(mode = "Diagram")

            onNodeWithText(text = COMPLEX_RULE_NAME).assertExists()
            onAllNodesWithText(text = "OR")[0].assertExists()
            onNodeWithContentDescription(label = "Edit condition $PAYDAY_CONDITION").assertExists()
            onAllNodesWithContentDescription(label = "Edit condition $DEBT_RATIO_CONDITION")[0].assertExists()
        }
    }

    @Test
    fun `a rule shows its number and a route to the branch it declares`() {
        runLoanSample {
            showMode(mode = "Diagram")

            onAllNodesWithText(text = "RULE 01")[0].assertExists()
            onAllNodesWithText(text = "THEN")[0].assertExists()
            onAllNodesWithText(text = "decision \"refer\"")[0].assertExists()
        }
    }

    @Test
    fun `a head shows the rule's description, not its accessible name`() {
        runLoanSample {
            showMode(mode = "Diagram")

            onAllNodesWithText(text = "A stretched applicant", substring = true)[0].assertExists()
            onAllNodesWithText(text = "Rule 01 ", substring = true).assertCountEquals(expectedSize = 0)
            onAllNodesWithText(text = "Rule 02 ", substring = true).assertCountEquals(expectedSize = 0)
        }
    }

    @Test
    fun `the rule selected in the editor is marked in the diagram`() {
        runLoanSample {
            showMode(mode = "Visual")
            selectRule(rule = COMPLEX_RULE_NAME)
            showMode(mode = "Diagram")

            onNodeWithContentDescription(label = "$COMPLEX_RULE_NAME, selected", substring = true).assertExists()
        }
    }

    @Test
    fun `clicking a leaf opens that condition in the Builder with its editor`() {
        runLoanSample {
            showMode(mode = "Diagram")

            onNodeWithContentDescription(label = "Edit condition $PAYDAY_CONDITION").performScrollTo().performClick()
            waitForIdle()

            onNodeWithTag(testTag = INLINE_EDITOR_TAG).assertExists()
            onNodeWithText(text = "Export PNG").assertDoesNotExist()
        }
    }

    @Test
    fun `a leaf is a button the keyboard reaches and Enter opens`() {
        runLoanSample {
            showMode(mode = "Diagram")

            val leaf = onNodeWithContentDescription(label = "Edit condition $PAYDAY_CONDITION")
            leaf.performScrollTo().assertHasClickAction().requestFocus().assertIsFocused()
            leaf.performKeyInput { pressKey(key = Key.Enter) }
            waitForIdle()

            onNodeWithTag(testTag = INLINE_EDITOR_TAG).assertExists()
        }
    }
}

private const val PAYDAY_CONDITION = """count(existingLoans[lender in ["payday-direct", "quickcash"]]) >= 2"""
private const val DEBT_RATIO_CONDITION = "\$debtToIncomeRatio > 0.35"
