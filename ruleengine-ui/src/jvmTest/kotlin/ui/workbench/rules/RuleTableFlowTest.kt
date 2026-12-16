package ui.workbench.rules

import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import ui.AppTheme
import ui.builder.model.BuilderRule
import ui.workbench.rules.model.TableFileModel
import ui.workbench.rules.model.TableRuleModel
import ui.workbench.workspace.COMPLEX_RULE_NAME
import ui.workbench.workspace.runLoanSample
import ui.workbench.workspace.showMode
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class RuleTableFlowTest {

    @Test
    fun `the table lists every rule with its status, mode tag and exact branch outputs`() = runLoanSample {
        showMode(mode = "Table")

        onNodeWithText(text = "All rules").assertExists()
        scrollTableTo(text = COMPLEX_RULE_NAME)
        onNodeWithText(text = COMPLEX_RULE_NAME).assertExists()
        assertTrue(actual = onAllNodesWithText(text = "valid").fetchSemanticsNodes().isNotEmpty())
        onAllNodesWithText(text = "Visual")[0].assertExists()
        onAllNodesWithText(text = "decision \"refer\"")[0].assertExists()
        onAllNodesWithText(text = "reason \"concentrated-debt\"")[0].assertExists()
        onAllNodesWithText(text = "requireDocument \"loan-statements\"")[0].assertExists()
    }

    @Test
    fun `a long expression shows its compact comparison and the link reveals the exact text`() = runLoanSample {
        showMode(mode = "Table")
        scrollTableTo(text = COMPLEX_RULE_NAME)
        val exact = "sum(take(sortBy(existingLoans[inArrears == false], \"remainingBalance\", desc), 3)" +
            ".remainingBalance)"

        onNode(matcher = hasText(text = exact, substring = true)).assertDoesNotExist()
        onAllNodesWithText(text = "Show full expression")[0].performClick()
        waitForIdle()

        onNode(matcher = hasText(text = exact, substring = true)).assertExists()
        onNodeWithText(text = "Show compact").assertExists()
    }

    @Test
    fun `every link names its rule and the selected row says so`() = runLoanSample {
        showMode(mode = "Table")
        scrollTableTo(text = COMPLEX_RULE_NAME)

        onAllNodesWithContentDescription(label = "Show full expression of rule $COMPLEX_RULE_NAME")[0].assertExists()
        onNodeWithContentDescription(label = "Open rule $COMPLEX_RULE_NAME").assertExists()
    }

    @Test
    fun `an unsupported rule shows its id, its reason and its text`() {
        val text = """
            rule "odd" {
              when
                something new
            }
        """.trimIndent()
        val unsupported = BuilderRule.Unsupported(
            id = "odd",
            reason = "uses syntax the Builder does not know",
            reads = emptyList(),
            writes = emptyList(),
            ownResolvedReads = emptyList(),
        )
        runDesktopComposeUiTest {
            setContent {
                AppTheme {
                    RuleTablePanel(
                        entryName = "e",
                        files = listOf(
                            TableFileModel(
                                path = "rules/odd.rule",
                                rules = listOf(
                                    TableRuleModel(rule = unsupported, file = "rules/odd.rule", sourceText = text),
                                ),
                            ),
                        ),
                        catalogRules = emptyList(),
                        selectedRuleId = "odd",
                        onRuleClick = {},
                        onShowInCode = {},
                    )
                }
            }
            onNodeWithText(text = "odd").assertExists()
            onNodeWithText(text = "⚠ uses syntax the Builder does not know").assertExists()
            onNodeWithText(text = text).assertExists()
            onNodeWithText(text = "01 · rules/odd.rule").assertExists()
        }
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun DesktopComposeUiTest.scrollTableTo(text: String) {
    onNode(matcher = hasScrollToIndexAction()).performScrollToNode(matcher = hasText(text = text))
    waitForIdle()
}
