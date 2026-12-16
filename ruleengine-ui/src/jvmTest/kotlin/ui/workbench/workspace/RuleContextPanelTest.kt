package ui.workbench.workspace

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextRange
import ui.AppCloseController
import ui.AppHistoryController
import ui.AppTheme
import ui.Bg
import ui.RuleEditor
import ui.settings.InMemoryPreferencesFactory
import ui.tester.model.RuleResult
import ui.tester.model.SimulationOutcome
import ui.tester.model.TestInputState
import ui.workbench.RightPanelPersistence
import ui.workbench.model.workspace.ContextScope
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The context column (C-20) in the real app: the result box belongs to the entry it ran against, an earlier
 * variable jumps to the rule that publishes it, and a run that cannot start says why.
 */
@OptIn(ExperimentalTestApi::class)
class RuleContextPanelTest {

    private val history = AppHistoryController()

    @Test
    fun `editing the rule after a run removes the result box`() {
        runContextColumn {
            replaceRecord(json = "{}")
            clickInContext(text = RUN)
            context(text = RESULT).assertExists()

            onNodeWithContentDescription(label = "Code").performClick()
            waitForIdle()
            val code = onNode(
                matcher = hasSetTextAction() and hasText(text = "rule \"$COMPLEX_RULE_NAME\"", substring = true),
            )
            code.performTextInputSelection(selection = TextRange(index = 0))
            code.performTextInput(text = "\n")
            waitForIdle()
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()

            context(text = RUN).assertExists()
            context(text = RESULT).assertDoesNotExist()
        }
    }

    @Test
    fun `editing the record after a run removes the result box`() {
        runContextColumn {
            replaceRecord(json = "{}")
            clickInContext(text = RUN)
            context(text = RESULT).assertExists()

            replaceRecord(json = "{ }")

            context(text = RESULT).assertDoesNotExist()
        }
    }

    @Test
    fun `a producer in another file opens that file`() {
        runContextColumn(file = DECISION_FILE) {
            clickInContext(text = "\$debtToIncomeRatio ← $PRODUCER")

            onNode(matcher = hasContentDescription(value = "$PRODUCER_FILE, opens file menu", substring = true))
                .assertExists()
            onNode(matcher = hasText(text = "· $PRODUCER", substring = true)).assertExists()
        }
    }

    @Test
    fun `a scoped entry is summarised per member, never one member's answer`() {
        runPanel(
            outcome = SimulationOutcome.Completed(
                ruleResults = listOf(
                    memberResult(member = "m1", matched = true),
                    memberResult(member = "m2", matched = false),
                    memberResult(member = "m3", matched = true),
                ),
            ),
        ) {
            onNodeWithText(text = "$PANEL_RULE · 3 members").assertExists()
            onNodeWithText(text = "Matched for 2 of 3 · No match for 1 of 3").assertExists()
            onNode(matcher = hasText(text = "Matched · ", substring = true)).assertDoesNotExist()
        }
    }

    @Test
    fun `a run filtered to another test target says so`() {
        runPanel(
            outcome = SimulationOutcome.Completed(
                ruleResults = listOf(memberResult(member = null, matched = true, ruleId = "other")),
            ),
            target = "other",
        ) {
            onNodeWithText(text = "The last run reported only other, the test target set in Test.").assertExists()
        }
    }

    @Test
    fun `an earlier variable jumps to the rule that publishes it, and Back returns`() {
        runContextColumn {
            clickInContext(text = "\$debtToIncomeRatio ← $PRODUCER")

            onNode(matcher = hasText(text = "· $PRODUCER", substring = true)).assertExists()
            assertTrue(actual = runOnIdle { history.canBack() }, message = "the producer link was not a recorded jump")

            runOnIdle { history.onBack?.invoke() }
            waitForIdle()
            onNode(matcher = hasText(text = "· $COMPLEX_RULE_NAME", substring = true)).assertExists()
        }
    }

    @Test
    fun `a record that is not JSON is explained in a dialog`() {
        runContextColumn {
            replaceRecord(json = "{ not json")
            clickInContext(text = RUN)

            onNodeWithText(text = "Invalid JSON").assertExists()
            onNodeWithText(text = "Close").performClick()
            waitForIdle()
            onNodeWithText(text = "Invalid JSON").assertDoesNotExist()
        }
    }

    /** The complex sample rule open in Visual with the context column shown, in [file] or all files. */
    private fun runContextColumn(file: String? = null, block: DesktopComposeUiTest.() -> Unit) {
        InMemoryPreferencesFactory.resetUserRoot()
        RightPanelPersistence.saveExpanded(expanded = false)
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                AppTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                        RuleEditor(closeController = AppCloseController(), historyController = history)
                    }
                }
            }
            loadSample(name = COMPLEX_SAMPLE_NAME)
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            file?.let { name -> openFile(name = name) }
            selectComplexRule()
            onNodeWithText(text = "Inspector").performClick()
            waitForIdle()
            block()
        }
        InMemoryPreferencesFactory.resetUserRoot()
    }

    /** The panel alone, with a hand-made last run. */
    private fun runPanel(outcome: SimulationOutcome, target: String = "", block: DesktopComposeUiTest.() -> Unit) {
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                AppTheme {
                    RuleContextPanel(
                        ruleId = PANEL_RULE,
                        testInput = TestInputState(inputJson = "{}", selectedRuleId = target, outcome = outcome),
                        onJsonChange = {},
                        onRun = {},
                        onLoadJson = {},
                        scope = ContextScope(title = "Record fields", fields = emptyList(), variables = emptyList()),
                        expanded = true,
                        onToggleExpanded = {},
                        runsWholeEntry = true,
                        refusal = null,
                        onDismissRefusal = {},
                        onViewTrace = {},
                        onOpenSchema = {},
                        onOpenProducer = {},
                    )
                }
            }
            block()
        }
    }

    private fun memberResult(member: String?, matched: Boolean, ruleId: String = PANEL_RULE): RuleResult {
        return RuleResult(
            ruleId = ruleId,
            matched = matched,
            actions = emptyList(),
            traceRows = emptyList(),
            scopeMember = member,
        )
    }

    /** The binding chip's menu. */
    private fun DesktopComposeUiTest.openFile(name: String) {
        onNodeWithContentDescription(label = "File: All files", substring = true).performClick()
        waitForIdle()
        onNode(matcher = hasText(text = name) and hasAnyAncestor(matcher = isPopup())).performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.context(text: String): SemanticsNodeInteraction {
        return onNode(
            matcher = hasText(text = text, substring = true) and
                hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.CONTEXT_TAG)),
        )
    }

    private fun DesktopComposeUiTest.clickInContext(text: String) {
        context(text = text).performScrollTo().performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.replaceRecord(json: String) {
        onNode(
            matcher = hasSetTextAction() and
                hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.CONTEXT_TAG)),
        ).performTextReplacement(text = json)
        waitForIdle()
    }

    private companion object {
        const val WIDTH = 1440
        const val HEIGHT = 900

        /** The sample opens all files, so the button runs the whole entry. */
        const val RUN = "Run entry"

        /** The bold line of the result box: "<status> · id". */
        const val RESULT = " · $COMPLEX_RULE_NAME"

        /** The first rule that sets `$debtToIncomeRatio` in the sample, and its file. */
        const val PRODUCER = "affordability-basis"
        const val PRODUCER_FILE = "applicant-ratios.rule"
        const val DECISION_FILE = "underwriting-decision.rule"

        const val PANEL_RULE = "scoped-rule"
    }
}
