package ui.tester

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import ui.workbench.workspace.runLoanSample
import ui.workbench.workspace.selectRule
import ui.workbench.workspace.showMode
import ui.workbench.workspace.typeInCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Test mode in the real editor on the Loan Decisioning sample. */
@OptIn(ExperimentalTestApi::class)
class TestModeFlowTest {

    @Test
    fun `the rule selected in the navigator stays shown in Test mode`() = runLoanSample {
        openTestFor(rule = OPEN_RULE)

        assertOpenRuleShown()
        onNodeWithText(text = "Rule:").assertDoesNotExist()
    }

    @Test
    fun `with All files on, Test says how to pick a single rule`() = runLoanSample {
        openTestFor(rule = OPEN_RULE)

        onNodeWithText(text = SINGLE_RULE_HINT).assertExists()
    }

    @Test
    fun `each filter has its own count and shows only its rules`() = runLoanSample {
        openTestFor(rule = OPEN_RULE)
        run(record = CLEAN_RECORD)

        listOf("All 17", "Matched 2", "Else 0", "Not exists 0", "Partial 1", "No match 14", "Not evaluated 0")
            .forEach { label -> onNodeWithText(text = label).assertExists() }

        onNodeWithText(text = "No match 14").performClick()
        waitForIdle()
        assertEquals(expected = 14, actual = statusTags(label = "No match"))
        assertEquals(expected = 0, actual = statusTags(label = "Matched"))

        onNodeWithText(text = "Matched 2").performClick()
        waitForIdle()
        assertEquals(expected = 2, actual = statusTags(label = "Matched"))
        assertEquals(expected = 0, actual = statusTags(label = "No match"))
    }

    @Test
    fun `a rule that stopped the run leaves the later rules not evaluated`() = runLoanSample {
        openTestFor(rule = OPEN_RULE)
        run(record = ARREARS_RECORD)

        val filter = onAllNodes(matcher = SemanticsMatcher(description = "a Not evaluated filter") { node ->
            val texts = node.config.getOrNull(key = SemanticsProperties.Text).orEmpty()
            texts.any { text -> NOT_EVALUATED.matches(input = text.text) }
        }).fetchSemanticsNodes().single()
        val count = NOT_EVALUATED.matchEntire(
            input = filter.config[SemanticsProperties.Text].single().text,
        )!!.groupValues[1].toInt()
        assertTrue(actual = count > 0)

        onNodeWithText(text = "Not evaluated $count").performClick()
        waitForIdle()
        assertEquals(expected = count, actual = statusTags(label = "Not evaluated"))
    }

    @Test
    fun `editing the rule clears the results and the open rule stays shown`() = runLoanSample {
        openTestFor(rule = OPEN_RULE)
        run(record = CLEAN_RECORD)
        onNodeWithText(text = "All 17").assertExists()

        showMode(mode = "Code")
        typeInCode(rule = OPEN_RULE, old = "700", new = "701")
        showMode(mode = "Test")

        onNodeWithText(text = "Choose an input and run the test to see outcomes.").assertExists()
        onNodeWithText(text = "All 17").assertDoesNotExist()
        assertOpenRuleShown()
    }

    @Test
    fun `the trace diagram shows each verdict, the value found and which branch was taken`() = runLoanSample {
        openTestFor(rule = OPEN_RULE)
        run(record = CLEAN_RECORD)
        showTrace()

        onAllNodesWithText(text = "True")[0].assertExists()
        onAllNodesWithText(text = "was ", substring = true)[0].assertExists()
        onAllNodesWithText(text = "Taken")[0].assertExists()
        onAllNodesWithText(text = "Not taken")[0].assertExists()
        onAllNodesWithText(text = "Matched")[0].assertExists()
    }

    @Test
    fun `a rule never reached after a stop is drawn as skipped, not as a failed tree`() = runLoanSample {
        openTestFor(rule = OPEN_RULE)
        run(record = ARREARS_RECORD)
        showTrace()

        onAllNodesWithText(text = "Skipped after stop")[0].assertExists()
        onAllNodesWithText(text = "Not evaluated")[0].assertExists()
    }

    @Test
    fun `a head of the trace opens that rule in the Builder`() = runLoanSample {
        openTestFor(rule = OPEN_RULE)
        run(record = CLEAN_RECORD)
        showTrace()

        onNodeWithContentDescription(label = "Open rule $OPEN_RULE").performScrollTo().performClick()
        waitForIdle()

        onNodeWithText(text = "Trace diagram").assertDoesNotExist()
        onNodeWithContentDescription(label = "Visual").assertExists()
    }

    private fun DesktopComposeUiTest.showTrace() {
        onNodeWithText(text = "Trace diagram").performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.openTestFor(rule: String) {
        showMode(mode = "Visual")
        selectRule(rule = rule)
        showMode(mode = "Test")
    }

    private fun DesktopComposeUiTest.run(record: String) {
        onNodeWithContentDescription(label = "Input JSON").performTextInput(text = record)
        waitForIdle()
        onNodeWithText(text = "Run test").performClick()
        waitUntil(timeoutMillis = RUN_TIMEOUT_MS) {
            onAllNodesWithText(text = "All ", substring = true).fetchSemanticsNodes().any { node ->
                node.config.toString().contains(other = "Role : Button") && node.config.toString().contains("All 1")
            }
        }
        waitForIdle()
    }

    /** How many result rows carry the tag [label]; the filter buttons read "<label> <count>", so they never match. */
    private fun DesktopComposeUiTest.statusTags(label: String): Int {
        return onAllNodesWithText(text = label).fetchSemanticsNodes().size
    }

    private fun DesktopComposeUiTest.assertOpenRuleShown() {
        onNode(matcher = hasText(text = OPEN_RULE) and hasAnyAncestor(matcher = hasTestTag(testTag = OPEN_RULE_TAG)))
            .assertExists()
    }
}

private const val OPEN_RULE = "auto-approve"
private val NOT_EVALUATED = Regex(pattern = "Not evaluated ([1-9]\\d*)")
private const val RUN_TIMEOUT_MS = 15_000L
private const val CLEAN_RECORD =
    """{"product":"personal","requestedAmount":10000,"requestedTermMonths":36,"requestedMonthlyPayment":300,""" +
        """"monthlyNetIncome":4000,"employmentType":"employed","employmentMonths":24,"creditScore":720,""" +
        """"dependents":1,"flags":[],"applicationDate":"2026-01-01","propertyValue":0,"existingLoans":[]}"""
private const val ARREARS_RECORD =
    """{"product":"personal","requestedAmount":10000,"requestedTermMonths":36,"requestedMonthlyPayment":300,""" +
        """"monthlyNetIncome":4000,"employmentType":"employed","employmentMonths":24,"creditScore":720,""" +
        """"dependents":1,"flags":[],"applicationDate":"2026-01-01","propertyValue":0,""" +
        """"existingLoans":[{"lender":"x","monthlyPayment":100,"remainingBalance":1000,"inArrears":true}]}"""
