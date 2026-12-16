package ui.builder.code

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.printToString
import androidx.compose.ui.text.TextRange
import ruleengine.dsl.parser.Parser
import ui.builder.BuilderToRuleDsl
import ui.builder.RuleAstToBuilderMapper
import ui.builder.UNPARSABLE_REASON
import ui.builder.inspector.SHOW_IN_CODE
import ui.builder.model.mutable.BuilderEditorState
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
 * Text Visual cannot edit, in the real editor on the shipped sample: a filter with a nested list typed in Code shows
 * as a Code only part that is edited as code (plan 1.1–1.5, F12); text that does not parse is never shown as the last
 * rule that did (F12); and mixed `and`/`or` look the same in Visual whichever side wrote them (F13).
 */
@OptIn(ExperimentalTestApi::class)
class CodeOnlyFlowTest {

    @Test
    fun `a nested list filter typed in Code shows in Visual as a Code only part`() = runArrearsWithCodeOnlyFilter {
        workspaceNode(text = CODE_ONLY_FILTER).assertExists()
        onNode(matcher = hasContentDescription(value = "code only: $REASON", substring = true))
            .assertExists()
        onNodeWithText(text = "Code only").assertExists()
    }

    @Test
    fun `clicking the Code only part opens its code editor with the reason, Apply and Show in Code`() =
        runArrearsWithCodeOnlyFilter {
            openCodeOnlyPart()

            codeField().assertExists()
            onNodeWithText(text = "$REASON, which the Builder cannot edit yet.").assertExists()
            onNodeWithText(text = "Apply").assertExists()
            onNodeWithText(text = SHOW_IN_CODE).assertExists()
        }

    @Test
    fun `an edited Code only part is written to the rule text on Enter`() = runArrearsWithCodeOnlyFilter {
        openCodeOnlyPart()
        val edited = CODE_ONLY_FILTER.replace(oldValue = "\"b\"]]", newValue = "\"c\"]]")

        codeField().performTextReplacement(text = edited)
        codeField(text = edited).performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()

        // The dock's Rule text shows the buffer; the inline field is the only editable copy.
        val ruleText = onAllNodes(matcher = hasText(text = "count($edited) > 0", substring = true))
            .fetchSemanticsNodes().filterNot { node -> SemanticsProperties.EditableText in node.config }
        assertTrue(actual = ruleText.isNotEmpty())
        showMode(mode = "Code")
        assertTrue(actual = "count($edited) > 0" in codeText())
    }

    @Test
    fun `broken text is not applied and the rule text stays`() = runArrearsWithCodeOnlyFilter {
        openCodeOnlyPart()
        showMode(mode = "Code")
        val before = codeText()
        showMode(mode = "Visual")
        openCodeOnlyPart()

        codeField().performTextReplacement(text = "existingLoans[")
        onNodeWithText(text = "Apply").performClick()
        waitForIdle()

        onNodeWithText(text = "Not applied:", substring = true).assertExists()
        showMode(mode = "Code")
        assertEquals(expected = before, actual = codeText())
    }

    @Test
    fun `Show in Code switches to the Code tab`() = runArrearsWithCodeOnlyFilter {
        openCodeOnlyPart()

        onNodeWithText(text = SHOW_IN_CODE).performClick()
        waitForIdle()

        codeEditor().assertExists()
    }

    @Test
    fun `text that does not parse shows read-only as written, never as the last rule that parsed`() = runLoanSample {
        showMode(mode = "Visual")
        selectRule(rule = ARREARS)
        showMode(mode = "Code")
        typeInCode(old = "count($ORIGINAL_FILTER) > 0", new = AND_FILTER)
        showMode(mode = "Visual")

        onNodeWithText(text = "Read-only in Visual").assertExists()
        onNodeWithText(text = UNPARSABLE_REASON).assertExists()
        workspaceNode(text = AND_FILTER, substring = true).assertExists()
        assertTrue(actual = onAllNodesWithText(text = "where").fetchSemanticsNodes().isEmpty())

        // The reason points at Checks, so Checks must name the error once the debounced check has run.
        mainClock.advanceTimeBy(milliseconds = CHECK_DEBOUNCE_MS)
        waitForIdle()
        onNodeWithText(text = "Checks").performClick()
        waitForIdle()
        onNodeWithText(text = "Expected operator", substring = true).assertExists()
    }

    @Test
    fun `a rule changed in Code after the parse broke is read-only and keeps the typed text`() = runLoanSample {
        showMode(mode = "Visual")
        selectRule(rule = ARREARS)
        // A Visual edit first, so the block is the Builder's own text.
        onNode(matcher = hasContentDescription(value = "Edit Then outcome 2")).performScrollTo().performClick()
        waitForIdle()
        onNodeWithText(text = "Remove statement").performScrollTo().performClick()
        waitForIdle()
        showMode(mode = "Code")
        codeEditor().performTextInputSelection(selection = TextRange(index = codeText().length))
        codeEditor().performTextInput(text = "\nunfinished")
        waitForIdle()
        typeInCode(old = ORIGINAL_FILTER, new = "existingLoans[inArrears == false]")
        showMode(mode = "Visual")

        onNodeWithText(text = "Read-only in Visual").assertExists()
        onNodeWithText(text = "Remove stop").assertDoesNotExist()
        showMode(mode = "Code")
        assertTrue(actual = "existingLoans[inArrears == false]" in codeText())
    }

    @Test
    fun `mixed and-or shows the same groups whether the join was changed in Visual or in Code`() {
        var fromVisual = emptyList<String>()
        var textFromVisual = ""
        runLoanSample {
            showMode(mode = "Visual")
            selectRule(rule = AUTO_APPROVE)
            // Rows 2–5 each carry an AND; the second is row 3's, `creditScore`.
            onAllNodes(matcher = hasText(text = "AND") and inWorkspace())[1].performScrollTo().performClick()
            waitForIdle()
            fromVisual = whenSection()
            showMode(mode = "Code")
            textFromVisual = codeTextOf(rule = AUTO_APPROVE)
        }
        var fromCode = emptyList<String>()
        var textFromCode = ""
        runLoanSample {
            showMode(mode = "Visual")
            selectRule(rule = AUTO_APPROVE)
            showMode(mode = "Code")
            typeInCode(old = "and creditScore >= 700", new = "or creditScore >= 700")
            textFromCode = codeTextOf(rule = AUTO_APPROVE)
            showMode(mode = "Visual")
            fromCode = whenSection()
        }

        assertEquals(expected = fromCode, actual = fromVisual)
        assertTrue(actual = fromVisual.any { text -> text.startsWith(prefix = "Group") }, message = "$fromVisual")
        // The Visual switch writes the brackets Visual shows; typed text keeps its spelling; both mean the same.
        val bracketed = "( \$debtToIncomeRatio <= 0.35 and \$disposableIncome >= 600 ) or ( creditScore >= 700 and"
        assertTrue(actual = bracketed in normalised(text = textFromVisual), message = textFromVisual)
        assertTrue(actual = "600 or creditScore" in normalised(text = textFromCode), message = textFromCode)
        assertEquals(expected = canonical(text = textFromCode), actual = canonical(text = textFromVisual))
    }

    /** [text]'s auto-approve rule parsed and written again by the generator: equal for texts with one AST. */
    private fun canonical(text: String): String? {
        val ast = Parser(input = text).parseRules().single { rule -> rule.id == AUTO_APPROVE }
        val state = BuilderEditorState.fromBuilderRule(rule = RuleAstToBuilderMapper.map(rule = ast))
        return BuilderToRuleDsl.generate(state = state)
    }

    private fun normalised(text: String): String {
        return text.split(Regex(pattern = """\s+""")).filter { word -> word.isNotEmpty() }.joinToString(separator = " ")
    }

    /** The sample's arrears rule with a filter Visual cannot edit typed in Code, then shown in Visual. */
    private fun runArrearsWithCodeOnlyFilter(block: DesktopComposeUiTest.() -> Unit) {
        runLoanSample {
            showMode(mode = "Visual")
            selectRule(rule = ARREARS)
            showMode(mode = "Code")
            typeInCode(old = ORIGINAL_FILTER, new = CODE_ONLY_FILTER)
            showMode(mode = "Visual")
            block()
        }
    }

    private fun DesktopComposeUiTest.openCodeOnlyPart() {
        workspaceNode(text = CODE_ONLY_FILTER).performScrollTo().performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.codeEditor(): SemanticsNodeInteraction {
        return codeEditorOf(rule = ARREARS)
    }

    private fun DesktopComposeUiTest.codeText(): String {
        return codeTextOf(rule = ARREARS)
    }

    private fun DesktopComposeUiTest.typeInCode(old: String, new: String) {
        typeInCode(rule = ARREARS, old = old, new = new)
    }

    private fun DesktopComposeUiTest.codeField(text: String = CODE_ONLY_FILTER): SemanticsNodeInteraction {
        return onNode(matcher = hasSetTextAction() and hasText(text = text) and inWorkspace())
    }

    private fun DesktopComposeUiTest.workspaceNode(text: String, substring: Boolean = false): SemanticsNodeInteraction {
        // The first match: the row's token, or the locked view's block; an open editor below it may repeat the text.
        return onAllNodes(
            matcher = hasText(text = text, substring = substring) and inWorkspace() and !hasSetTextAction(),
            useUnmergedTree = true,
        )[0]
    }

    /** The visible texts of the When section, top to bottom: its rows, joins and group rails. */
    private fun DesktopComposeUiTest.whenSection(): List<String> {
        val texts = onNode(matcher = hasTestTag(testTag = WorkspaceLayout.WORKSPACE_TAG)).printToString(maxDepth = 100)
            .lines().mapNotNull { line -> TEXT.find(input = line)?.groupValues?.get(1) }
        return texts.dropWhile { text -> text != "WHEN" }.takeWhile { text -> text != "THEN" }
    }

    private fun inWorkspace() = hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.WORKSPACE_TAG))

    private companion object {
        const val ARREARS = "arrears-on-existing-commitment"
        const val AUTO_APPROVE = "auto-approve"
        const val ORIGINAL_FILTER = "existingLoans[inArrears == true]"
        const val AND_FILTER = "existingLoans[inArrears == false and remainingBalance > 0]"
        const val REASON = "Uses a nested list inside a filter"
        const val CODE_ONLY_FILTER = """existingLoans[lender in [["a"], "b"]]"""
        const val CHECK_DEBOUNCE_MS = 1_000L
        val TEXT = Regex(pattern = """Text = '\[(.*)]'""")
    }
}
