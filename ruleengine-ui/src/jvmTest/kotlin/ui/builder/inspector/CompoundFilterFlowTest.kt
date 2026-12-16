package ui.builder.inspector

import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextRange
import ui.workbench.workspace.WorkspaceLayout
import ui.workbench.workspace.codeEditorOf
import ui.workbench.workspace.codeTextOf
import ui.workbench.workspace.runLoanSample
import ui.workbench.workspace.selectRule
import ui.workbench.workspace.showMode
import ui.workbench.workspace.typeInCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A filter with `and` typed in Code, edited part by part in Visual on the shipped sample (T6.4): it opens without a
 * Code only part, a value changed in the drawer changes only that value, and switching the join changes the meaning
 * the drawer states and the text the same way.
 */
@OptIn(ExperimentalTestApi::class)
class CompoundFilterFlowTest {

    @Test
    fun `a filter with and opens in Visual as editable parts, not as Code only`() = runArrearsWithAndFilter {
        openFilterDrawer()

        val codeOnly = onAllNodes(matcher = hasText(text = "Code only") and inWorkspace()).fetchSemanticsNodes()
        assertTrue(actual = codeOnly.isEmpty())
        workspaceNode(text = "[ $AND_PREDICATE ]").assertExists()
        workspaceNode(text = "All of these").assertExists()
        workspaceNode(text = "inArrears == false").assertExists()
        workspaceNode(text = "remainingBalance > 0").assertExists()
    }

    @Test
    fun `a filter typed in Code shows in the Visual row as the text writes it`() = runArrearsWithAndFilter {
        workspaceNode(text = "[$AND_PREDICATE]").assertExists()
        assertTrue(actual = workspaceNodes(text = "[inArrears == true]").isEmpty())
    }

    @Test
    fun `a whole condition pasted in Code shows in the Visual row as the text writes it`() = runLoanSample {
        showMode(mode = "Visual")
        selectRule(rule = ARREARS)
        showMode(mode = "Code")
        val start = codeTextOf(rule = ARREARS).indexOf(string = ORIGINAL_CONDITION)
        codeEditorOf(rule = ARREARS).performTextInputSelection(
            selection = TextRange(start = start, end = start + ORIGINAL_CONDITION.length),
        )
        codeEditorOf(rule = ARREARS).performTextInput(text = "count($AND_FILTER) > 0")
        waitForIdle()
        showMode(mode = "Visual")

        workspaceNode(text = "[$AND_PREDICATE]").assertExists()
        assertTrue(actual = workspaceNodes(text = "[inArrears == true]").isEmpty())
    }

    @Test
    fun `changing 0 to 5 in the drawer changes only that value in the rule text`() = runArrearsWithAndFilter {
        showMode(mode = "Code")
        val before = codeTextOf(rule = ARREARS)
        showMode(mode = "Visual")
        openFilterDrawer()

        workspaceNode(text = "remainingBalance > 0").performScrollTo().performClick()
        waitForIdle()
        onAllNodes(matcher = hasClickAction() and hasText(text = "0") and hasText(text = "edit ›") and inWorkspace())[0]
            .performScrollTo()
            .performClick()
        waitForIdle()
        onAllNodes(matcher = hasSetTextAction() and hasText(text = "0") and inWorkspace())[0]
            .performTextReplacement(text = "5")
        waitForIdle()

        showMode(mode = "Code")
        val expected = before.replace(oldValue = "remainingBalance > 0]", newValue = "remainingBalance > 5]")
        assertEquals(expected = normalised(text = expected), actual = normalised(text = codeTextOf(rule = ARREARS)))
    }

    @Test
    fun `switching AND to OR changes the stated meaning and the text alike`() = runArrearsWithAndFilter {
        openFilterDrawer()

        workspaceNode(text = "AND").performScrollTo().performClick()
        waitForIdle()

        workspaceNode(text = "Any of these").assertExists()
        workspaceNode(text = "[ inArrears == false or remainingBalance > 0 ]").assertExists()
        showMode(mode = "Code")
        val switched = "count(existingLoans[inArrears == false or remainingBalance > 0]) > 0"
        assertTrue(actual = switched in codeTextOf(rule = ARREARS))

        // And back: the rule reads as it did before the switch.
        showMode(mode = "Visual")
        openFilterDrawer(text = "inArrears == false or remainingBalance > 0")
        workspaceNode(text = "OR").performScrollTo().performClick()
        waitForIdle()
        showMode(mode = "Code")
        assertTrue(actual = "count($AND_FILTER) > 0" in codeTextOf(rule = ARREARS))
    }

    @Test
    fun `a part inside a group opens on its own and its value changes in the rule text`() =
        runArrearsWithFilter(filter = GROUPED_FILTER) {
            openFilterDrawer(text = GROUPED_PREDICATE)

            workspaceNode(text = "remainingBalance > 0").performScrollTo().performClick()
            waitForIdle()
            workspaceNode(text = "Part 2").assertExists()
            onAllNodes(
                matcher = hasClickAction() and hasText(text = "0") and hasText(text = "edit ›") and inWorkspace(),
            )[0].performScrollTo().performClick()
            waitForIdle()
            onAllNodes(matcher = hasSetTextAction() and hasText(text = "0") and inWorkspace())[0]
                .performTextReplacement(text = "5")
            waitForIdle()

            showMode(mode = "Code")
            val expected = GROUPED_PREDICATE.replace(oldValue = "> 0", newValue = "> 5")
            assertTrue(actual = "existingLoans[$expected]" in normalised(text = codeTextOf(rule = ARREARS)))
        }

    @Test
    fun `a part still selected after Code drops it leaves Visual working`() =
        runArrearsWithFilter(filter = GROUPED_FILTER) {
            openFilterDrawer(text = GROUPED_PREDICATE)
            workspaceNode(text = "remainingBalance > 0").performScrollTo().performClick()
            waitForIdle()

            showMode(mode = "Code")
            typeInCode(rule = ARREARS, old = GROUPED_FILTER, new = ORIGINAL_FILTER)
            showMode(mode = "Visual")

            workspaceNode(text = "existingLoans").assertExists()
        }

    @Test
    fun `NOT on a part writes not in front of it`() = runArrearsWithAndFilter {
        openFilterDrawer()

        described(description = "NOT on part 2").performScrollTo().performClick()
        waitForIdle()

        workspaceNode(text = "[ inArrears == false and not remainingBalance > 0 ]").assertExists()
        showMode(mode = "Code")
        val negated = "existingLoans[inArrears == false and not remainingBalance > 0]"
        assertTrue(actual = negated in codeTextOf(rule = ARREARS))
    }

    @Test
    fun `ungrouping a group the brackets need is refused with the reason, and the text stays`() =
        runArrearsWithFilter(filter = GROUPED_FILTER) {
            openFilterDrawer(text = GROUPED_PREDICATE)

            described(description = "Ungroup part 2").performScrollTo().performClick()
            waitForIdle()

            onAllNodes(matcher = hasText(text = "Not ungrouped", substring = true) and inWorkspace())[0].assertExists()
            showMode(mode = "Code")
            assertTrue(actual = GROUPED_FILTER in normalised(text = codeTextOf(rule = ARREARS)))
        }

    @Test
    fun `removing a part down to one gives a simple filter, and + or makes it compound again`() =
        runArrearsWithAndFilter {
            openFilterDrawer()

            described(description = "Remove part 2").performScrollTo().performClick()
            waitForIdle()

            workspaceNode(text = "[ inArrears == false ]").assertExists()
            workspaceNode(text = "Operator").assertExists()
            showMode(mode = "Code")
            assertTrue(actual = "count(existingLoans[inArrears == false]) > 0" in codeTextOf(rule = ARREARS))

            showMode(mode = "Visual")
            openFilterDrawer(text = "inArrears == false")
            described(description = "Add a part to the filter, joined by or").performScrollTo().performClick()
            waitForIdle()

            workspaceNode(text = "Any of these").assertExists()
            described(description = "Remove part 2").assertExists()
        }

    @Test
    fun `switching a join among three parts shows the parser's group at once`() =
        runArrearsWithFilter(filter = THREE_PART_FILTER) {
            openFilterDrawer(text = THREE_PART_PREDICATE)
            val ungroup = hasContentDescription(value = "Ungroup part 2") and inWorkspace()
            assertTrue(actual = onAllNodes(matcher = ungroup, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

            described(description = "Join of part 2: AND, switch to OR").performScrollTo().performClick()
            waitForIdle()

            // `a or b and c` reads as `a or (b and c)`: the drawer shows that group without a trip through Code.
            described(description = "Ungroup part 2").assertExists()
            workspaceNode(text = "[ inArrears == false or (remainingBalance > 0 and $LENDER) ]").assertExists()
            showMode(mode = "Code")
            val bracketed = "existingLoans[inArrears == false or (remainingBalance > 0 and $LENDER)]"
            assertTrue(actual = bracketed in normalised(text = codeTextOf(rule = ARREARS)))
        }

    /** The sample's arrears rule with its filter changed to use `and` in Code, then shown in Visual. */
    private fun runArrearsWithAndFilter(block: DesktopComposeUiTest.() -> Unit) {
        runArrearsWithFilter(filter = AND_FILTER, block = block)
    }

    /** The sample's arrears rule with its filter replaced by [filter] in Code, then shown in Visual. */
    private fun runArrearsWithFilter(filter: String, block: DesktopComposeUiTest.() -> Unit) {
        runLoanSample {
            showMode(mode = "Visual")
            selectRule(rule = ARREARS)
            showMode(mode = "Code")
            typeInCode(rule = ARREARS, old = ORIGINAL_FILTER, new = filter)
            showMode(mode = "Visual")
            block()
        }
    }

    private fun DesktopComposeUiTest.described(description: String) =
        onAllNodes(matcher = hasContentDescription(value = description) and inWorkspace(), useUnmergedTree = true)[0]

    /** Opens the collection's path step from the row, then its filter: the drawer with the filter's parts. */
    private fun DesktopComposeUiTest.openFilterDrawer(text: String = AND_PREDICATE) {
        workspaceNode(text = "existingLoans").performScrollTo().performClick()
        waitForIdle()
        workspaceNode(text = "[ $text ]").performScrollTo().performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.workspaceNode(text: String) =
        onAllNodes(matcher = hasText(text = text) and inWorkspace(), useUnmergedTree = true)[0]

    private fun DesktopComposeUiTest.workspaceNodes(text: String) =
        onAllNodes(matcher = hasText(text = text) and inWorkspace(), useUnmergedTree = true).fetchSemanticsNodes()

    private fun inWorkspace(): SemanticsMatcher {
        return hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.WORKSPACE_TAG))
    }

    private fun normalised(text: String): String {
        return text.split(Regex(pattern = """\s+""")).filter { word -> word.isNotEmpty() }.joinToString(separator = " ")
    }

    private companion object {
        const val ARREARS = "arrears-on-existing-commitment"
        const val ORIGINAL_FILTER = "existingLoans[inArrears == true]"
        const val ORIGINAL_CONDITION = "count($ORIGINAL_FILTER) > 0"
        const val AND_PREDICATE = "inArrears == false and remainingBalance > 0"
        const val AND_FILTER = "existingLoans[$AND_PREDICATE]"
        const val LENDER = "lender == \"quickcash\""
        const val GROUPED_PREDICATE = "inArrears == false and (remainingBalance > 0 or $LENDER)"
        const val GROUPED_FILTER = "existingLoans[$GROUPED_PREDICATE]"
        const val THREE_PART_PREDICATE = "inArrears == false and remainingBalance > 0 and $LENDER"
        const val THREE_PART_FILTER = "existingLoans[$THREE_PART_PREDICATE]"
    }
}
