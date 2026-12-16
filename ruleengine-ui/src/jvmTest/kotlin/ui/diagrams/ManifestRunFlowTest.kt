package ui.diagrams

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import ui.workbench.workspace.COMPLEX_RULE_NAME
import ui.workbench.workspace.runLoanSample
import ui.workbench.workspace.selectRule
import ui.workbench.workspace.showMode
import ui.workbench.workspace.typeInCode
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * C-30 in the real editor on the Loan Decisioning sample: three rule files whose manifest order is not their
 * alphabetical order, so a diagram that sorts or restarts per file shows it.
 */
@OptIn(ExperimentalTestApi::class)
class ManifestRunFlowTest {

    @Test
    fun `rules are numbered across the files in manifest order, one spine from first to last`() {
        runLoanSample {
            showRun()

            onNodeWithText(text = "17 rules").assertExists()
            onNodeWithText(text = "3 files").assertExists()
            val first = top(description = "Rule 01 affordability-basis, $RATIOS")
            val fourth = top(description = "Rule 04 arrears-on-existing-commitment, $UNDERWRITING")
            val twelfth = top(description = "Rule 12 price-prime, $PRICING")
            val last = top(description = "Rule 17 concentrated-debt-load, $PRICING")
            assertTrue(actual = first < fourth && fourth < twelfth && twelfth < last, message = "run order")
        }
    }

    @Test
    fun `with one file open the numbering and the files stay the entry's`() {
        runLoanSample {
            showRun()
            chooseFile(name = "risk-pricing.rule")

            listOf("Rule 12 price-prime, $PRICING", "Rule 01 affordability-basis, $RATIOS").forEach { description ->
                onNodeWithContentDescription(label = description, substring = true).assertExists()
            }
            onAllNodesWithContentDescription(label = "Rule 12 ", substring = true).assertCountEquals(expectedSize = 1)
            onAllNodes(matcher = isRunCard()).assertCountEquals(expectedSize = 17)
            onNodeWithText(text = "17 rules").assertExists()
        }
    }

    @Test
    fun `each card says what the DSL says, a stop in amber and the rule open in the editor marked`() {
        runLoanSample {
            showMode(mode = "Visual")
            selectRule(rule = COMPLEX_RULE_NAME)
            showRun()

            onNodeWithContentDescription(label = "Rule 06 $COMPLEX_RULE_NAME, $UNDERWRITING, selected").assertExists()
            onAllNodes(matcher = hasText(text = "\$debtToIncomeRatio > 0.35"))[0].assertExists()
            onAllNodesWithText(text = "requireDocument \"loan-statements\"")[0].assertExists()
            onAllNodesWithText(text = "stop")[0].assertExists()
        }
    }

    @Test
    fun `an edit in All files shows one unlabeled section that says why the files are gone`() {
        runLoanSample {
            showMode(mode = "Code")
            typeInCode(rule = "affordability-basis", old = "affordability-basis", new = "z")
            showRun()

            onNodeWithText(text = EDITED_CAPTION).assertExists()
            onNodeWithText(text = "17 rules").assertExists()
            onNodeWithContentDescription(label = "Rule 01 z", substring = true).assertExists()
            onAllNodesWithContentDescription(label = "File rules/", substring = true)
                .assertCountEquals(expectedSize = 0)
            onAllNodes(matcher = isRunCard()).assertCountEquals(expectedSize = 0)
        }
    }

    private fun isRunCard(): SemanticsMatcher {
        return SemanticsMatcher("is a run card") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { RUN_CARD.matches(input = it) } == true
        }
    }

    private fun DesktopComposeUiTest.showRun() {
        showMode(mode = "Diagram")
        onNodeWithText(text = "Manifest run").performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.chooseFile(name: String) {
        onNodeWithContentDescription(label = "File: ", substring = true).performClick()
        waitForIdle()
        onNode(matcher = hasText(text = name, substring = true) and hasAnyAncestor(matcher = isPopup())).performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.top(description: String): Float {
        val node: SemanticsNodeInteraction = onNodeWithContentDescription(label = description, substring = true)
        return node.fetchSemanticsNode().positionInRoot.y
    }

    private companion object {
        val RUN_CARD = Regex(pattern = "Rule \\d{2} .+, rules/.+")
        const val EDITED_CAPTION = "All files · edited — file headings return once saved or reopened"
        const val RATIOS = "rules/applicant-ratios.rule"
        const val UNDERWRITING = "rules/underwriting-decision.rule"
        const val PRICING = "rules/risk-pricing.rule"
    }
}
