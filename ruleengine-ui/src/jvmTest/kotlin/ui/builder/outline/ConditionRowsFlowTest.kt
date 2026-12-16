package ui.builder.outline

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import ui.PrimaryGlow
import ui.theme.dimens.CanvasDimens
import ui.workbench.workspace.COMPLEX_RULE_NAME
import ui.workbench.workspace.WorkspaceLayout
import ui.workbench.workspace.runLoanSample
import ui.workbench.workspace.runSample
import ui.workbench.workspace.selectRule
import ui.workbench.workspace.showMode
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * C-13/C-14 rows in the real editor on the shipped samples: the user's test plan for T5.5 (1.1–1.4) and the
 * findings from it — a row can be removed again (F10), a group can be ungrouped unless that changes the rule (F11),
 * and the selected row is the one marked (F12).
 */
@OptIn(ExperimentalTestApi::class)
class ConditionRowsFlowTest {

    @Test
    fun `1_1 a bare predicate row shows its call without == true, the next row its join and NOT`() =
        runSample(name = BILLING_SAMPLE) {
            showMode(mode = "Visual")
            selectRule(rule = BARE_PREDICATE_RULE)

            workspaceNode(text = "every(").assertExists()
            workspaceNode(text = "lineItems").assertExists()
            workspaceNode(text = "AND").assertExists()
            workspaceNode(text = "NOT").assertExists()
            workspaceNode(text = "any(").assertExists()
            onAllNodes(matcher = hasText(text = "==") and inWorkspace()).assertCountEquals(expectedSize = 0)
            onAllNodes(matcher = hasText(text = "true") and inWorkspace()).assertCountEquals(expectedSize = 0)
        }

    @Test
    fun `1_2 two ticked neighbouring rows are grouped into brackets in the rule text`() = runAutoApprove {
        pick(row = "1")
        pick(row = "2")
        onNodeWithText(text = "Group 2 rows").performClick()
        waitForIdle()

        assertTrue(actual = "(\$debtToIncomeRatio <= 0.35 and \$disposableIncome >= 600)" in ruleText())
        onNodeWithText(text = "Group 1").assertExists()
    }

    @Test
    fun `1_2 ticked rows apart are refused with a reason and the text stays`() = runAutoApprove {
        val before = ruleText()

        pick(row = "1")
        pick(row = "3")
        onNodeWithText(text = "Group 2 rows").performClick()
        waitForIdle()

        onAllNodesWithText(text = "Not grouped: pick rows that sit next to each other at the same level.")
            .fetchSemanticsNodes().let { nodes -> assertTrue(actual = nodes.isNotEmpty()) }
        assertEquals(expected = before, actual = ruleText())
    }

    @Test
    fun `1_3 clicking AND on a row makes it OR in the rule text`() = runAutoApprove {
        onAllNodes(matcher = hasText(text = "AND") and inWorkspace())[0].performScrollTo().performClick()
        waitForIdle()

        // The rest of the rows stay `and`ed, so the text brackets them as the parser reads them.
        assertTrue(actual = "0.35 or (\$disposableIncome >= 600" in ruleText(), message = ruleText())
    }

    @Test
    fun `1_4 row 2_1 carries the trail's number`() = runComplexRule {
        editRow(number = "2.1")

        workspaceNode(text = "2.1").assertExists()
        assertTrue(actual = onAllNodesWithText(text = "Condition 2.1").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun `F12 the selected row is marked selected, and only it, also while one of its parts is open`() =
        runComplexRule {
            editRow(number = "2.1")

            row(number = "2.1").assertIsSelected()
            row(number = "1").assertIsNotSelected()
            row(number = "2.2").assertIsNotSelected()

            workspaceNode(text = "sum(").performScrollTo().performClick()
            waitForIdle()

            row(number = "2.1").assertIsSelected()
            row(number = "1").assertIsNotSelected()
        }

    @Test
    fun `Q-606 opening a left value marks every token of it and no other token of the row`() = runComplexRule {
        workspaceNode(text = "sum(").performScrollTo().performClick()
        waitForIdle()

        // The left value is `sum(<path>.remainingBalance)`; the right one is `sum(existingLoans.remainingBalance)`.
        assertTrue(actual = isMarked(node = workspaceNode(text = "sum(", index = 0)), message = "sum(")
        assertTrue(actual = isMarked(node = workspaceNode(text = "remainingBalance", index = 0)), message = "path")
        assertTrue(actual = !isMarked(node = workspaceNode(text = "sum(", index = 1)), message = "right sum(")
        assertTrue(actual = !isMarked(node = workspaceNode(text = "0.6")), message = "0.6")
        assertTrue(actual = !isMarked(node = workspaceNode(text = "\$debtToIncomeRatio")), message = "other row")
    }

    @Test
    fun `F10 an added row is removed again, by mouse and by keyboard`() = runComplexRule {
        val before = ruleText()

        onNodeWithText(text = "+ Condition").performClick()
        waitForIdle()
        onNodeWithContentDescription(label = "Remove condition 3").performScrollTo().performClick()
        waitForIdle()

        onNodeWithContentDescription(label = "Remove condition 3").assertDoesNotExist()
        assertEquals(expected = before, actual = ruleText())

        onNodeWithText(text = "+ Condition").performClick()
        waitForIdle()
        onNodeWithContentDescription(label = "Remove condition 3").performScrollTo().requestFocus()
            .performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()

        onNodeWithContentDescription(label = "Remove condition 3").assertDoesNotExist()
        assertEquals(expected = before, actual = ruleText())
    }

    @Test
    fun `F10 removing the last condition is refused with the reason and the rule stays`() = runLoanSample {
        showMode(mode = "Visual")
        selectRule(rule = SINGLE_CONDITION_RULE)
        val before = ruleText()

        onNodeWithContentDescription(label = "Remove condition 1").performScrollTo().performClick()
        waitForIdle()

        assertTrue(
            actual = onAllNodesWithText(text = "A rule needs at least one condition", substring = true)
                .fetchSemanticsNodes().isNotEmpty(),
        )
        onNodeWithContentDescription(label = "Remove condition 1").assertExists()
        assertEquals(expected = before, actual = ruleText())
    }

    @Test
    fun `F11 an OR group inside AND is not ungrouped, and the reason says why`() = runComplexRule {
        val before = ruleText()

        onNodeWithContentDescription(label = "Ungroup group 2").performScrollTo().performClick()
        waitForIdle()

        assertTrue(
            actual = onAllNodesWithText(text = "joins its rows with OR but sits next to AND", substring = true)
                .fetchSemanticsNodes().isNotEmpty(),
        )
        onNodeWithText(text = "Group 2").assertExists()
        assertEquals(expected = before, actual = ruleText())
    }

    @Test
    fun `F11 a group of AND rows inside AND is ungrouped by keyboard, back to the rule it was`() = runAutoApprove {
        val before = ruleText()
        pick(row = "1")
        pick(row = "2")
        onNodeWithText(text = "Group 2 rows").performClick()
        waitForIdle()

        onNodeWithContentDescription(label = "Ungroup group 1").performScrollTo().requestFocus()
            .performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()

        onNodeWithText(text = "Group 1").assertDoesNotExist()
        onNodeWithContentDescription(label = "Remove condition 5").assertExists()
        // Through Code and back: the text the ungroup wrote reads back as the same five rows.
        assertEquals(expected = before, actual = ruleText())
        onNodeWithContentDescription(label = "Remove condition 5").assertExists()
        onNodeWithText(text = "Group 1").assertDoesNotExist()
    }

    private fun runComplexRule(block: DesktopComposeUiTest.() -> Unit) {
        runLoanSample {
            showMode(mode = "Visual")
            selectRule(rule = COMPLEX_RULE_NAME)
            block()
        }
    }

    private fun runAutoApprove(block: DesktopComposeUiTest.() -> Unit) {
        runLoanSample {
            showMode(mode = "Visual")
            selectRule(rule = AUTO_APPROVE_RULE)
            block()
        }
    }

    private fun DesktopComposeUiTest.pick(row: String) {
        onNodeWithContentDescription(label = "Select row $row for grouping").performScrollTo().performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.editRow(number: String) {
        onNodeWithContentDescription(label = "Edit condition $number").performScrollTo().performClick()
        waitForIdle()
    }

    /** The row whose edit icon is "Edit condition [number]": the node that carries its selected state. */
    private fun DesktopComposeUiTest.row(number: String): SemanticsNodeInteraction {
        return onNode(
            matcher = SemanticsMatcher.keyIsDefined(key = SemanticsProperties.Selected) and
                hasAnyDescendant(matcher = hasContentDescription(value = "Edit condition $number")),
        )
    }

    /**
     * The rule file as the Code tab holds it, with runs of whitespace as one space: the Builder writes its own layout
     * on the first Visual edit, and what these flows protect is the rule, not the indentation.
     */
    private fun DesktopComposeUiTest.ruleText(): String {
        showMode(mode = "Code")
        val text = onNode(matcher = hasSetTextAction() and hasText(text = "rule \"", substring = true))
            .fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        showMode(mode = "Visual")
        return text.replace(regex = WHITESPACE, replacement = " ").replace(oldValue = "( ", newValue = "(")
            .replace(oldValue = " )", newValue = ")")
    }

    private fun DesktopComposeUiTest.workspaceNode(text: String, index: Int = 0): SemanticsNodeInteraction {
        return onAllNodes(matcher = hasText(text = text) and inWorkspace(), useUnmergedTree = true)[index]
    }

    /** A token's wash is its background inside the horizontal padding, left of the text. */
    private fun DesktopComposeUiTest.isMarked(node: SemanticsNodeInteraction): Boolean {
        val pixels = node.captureToImage().toPixelMap()
        val inset = with(density) { CanvasDimens.ROW_TOKEN_PADDING_H.roundToPx() } / 2
        val pixel = pixels[inset, pixels.height / 2]
        return abs(pixel.red - PrimaryGlow.red) < COLOR_TOLERANCE &&
            abs(pixel.green - PrimaryGlow.green) < COLOR_TOLERANCE &&
            abs(pixel.blue - PrimaryGlow.blue) < COLOR_TOLERANCE
    }

    private fun inWorkspace() = hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.WORKSPACE_TAG))

    private companion object {
        const val BILLING_SAMPLE = "Subscription Billing (per account)"
        const val BARE_PREDICATE_RULE = "line-item-sanity"
        const val AUTO_APPROVE_RULE = "auto-approve"
        const val SINGLE_CONDITION_RULE = "decline-unaffordable"
        const val COLOR_TOLERANCE = 0.02f
        val WHITESPACE = Regex(pattern = "\\s+")
    }
}
