package ui.workbench

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import ui.theme.dimens.SurfaceDimens
import ui.workbench.workspace.runLoanSample
import ui.workbench.workspace.runOpenedProject
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Test plan 1.1–1.3 of the toast, on the shipped Loan sample: removing a schema field a rule reads is
 * refused, and the reason shows as a toast and in the status bar, which keeps it after the toast is gone.
 *
 * Each flow first opens a single rule file that does not read the field. The users who could delete a read
 * field did so because the guard only counted the rules of the open file.
 */
@OptIn(ExperimentalTestApi::class)
class RefusalToastTest {

    private val inToast = hasAnyAncestor(
        matcher = SemanticsMatcher.expectValue(
            key = SemanticsProperties.LiveRegion,
            expectedValue = LiveRegionMode.Polite,
        ),
    )
    private val reason = hasText(text = REFUSAL, substring = true)

    @Test
    fun `removing a field another file reads is refused with a toast and the same status`() {
        runLoanSample {
            selectReadFieldInSchema()
            val rowsBefore = productNodeCount()

            onAllNodesWithText(text = REMOVE).onFirst().performClick()
            waitForIdle()

            assertEquals(expected = rowsBefore, actual = productNodeCount(), message = "the field is still there")
            val toast = onAllNodes(matcher = reason and inToast).fetchSemanticsNodes().single()
            val status = onAllNodes(matcher = reason and !inToast).fetchSemanticsNodes().single()
            assertEquals(expected = textOf(node = toast), actual = textOf(node = status))
        }
    }

    @Test
    fun `the toast goes after its duration and the status bar keeps the reason`() {
        runLoanSample {
            selectReadFieldInSchema()
            // Opening the file started the debounced validation, which would overwrite the status line.
            mainClock.advanceTimeBy(milliseconds = VALIDATION_SETTLE_MS)
            mainClock.autoAdvance = false

            onAllNodesWithText(text = REMOVE).onFirst().performClick()
            mainClock.advanceTimeByFrame()
            assertEquals(expected = 1, actual = onAllNodes(matcher = reason and inToast).fetchSemanticsNodes().size)

            mainClock.advanceTimeBy(milliseconds = SurfaceDimens.TOAST_DURATION_MILLIS + FRAME_SLACK)
            assertEquals(expected = 0, actual = onAllNodes(matcher = reason and inToast).fetchSemanticsNodes().size)
            assertEquals(expected = 1, actual = onAllNodes(matcher = reason and !inToast).fetchSemanticsNodes().size)
        }
    }

    /** A rule file that stops parsing mid-edit still counts its readers, from its last good parse. */
    @Test
    fun `a field stays read while the file reading it does not parse`() {
        runLoanSample {
            openFile(name = FILE_READING)
            val editor = onNode(matcher = hasSetTextAction() and hasText(text = READING_RULE_HEADER, substring = true))
            val text = editor.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
            editor.performTextReplacement(text = BROKEN + text)
            waitForIdle()

            selectFieldInSchema()
            val rowsBefore = productNodeCount()
            onAllNodesWithText(text = REMOVE).onFirst().performClick()
            waitForIdle()

            assertEquals(expected = rowsBefore, actual = productNodeCount(), message = "the field is still there")
            assertEquals(expected = 1, actual = onAllNodes(matcher = reason and inToast).fetchSemanticsNodes().size)
        }
    }

    /**
     * The toast takes no focus: after typing in the Inspector and clicking ×, focus is where the click put
     * it, and the typed text is kept. (A clicked button takes focus everywhere in the app — Q-604.)
     */
    @Test
    fun `a toast takes no focus and the typed text is kept`() {
        runLoanSample {
            selectReadFieldInSchema()
            // The Inspector shows the selected field; its empty alias field is typed in.
            onNodeWithText(text = ALIAS_PLACEHOLDER).performClick()
            waitForIdle()
            onNode(matcher = isFocused()).performTextInput(text = TYPED)
            waitForIdle()

            onAllNodesWithText(text = REMOVE).onFirst().performClick()
            waitForIdle()

            assertEquals(expected = 1, actual = onAllNodes(matcher = reason and inToast).fetchSemanticsNodes().size)
            onNode(matcher = isFocused() and hasText(text = REMOVE)).assertExists()
            onNode(matcher = hasSetTextAction() and hasText(text = TYPED)).assertExists()
        }
    }

    /**
     * A rule may read a field through its alias. The reader count must still find it, or a field read only
     * through an alias counts as unread and its removal goes through.
     */
    @Test
    fun `removing a field read only through its alias is refused with a toast`() {
        runLoanSample {
            openFile(name = FILE_READING)
            val editor = onNode(matcher = hasSetTextAction() and hasText(text = READING_RULE_HEADER, substring = true))
            val text = editor.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
            editor.performTextReplacement(text = text.replace(oldValue = FIELD, newValue = ALIAS))
            waitForIdle()

            selectFieldInSchema()
            onNodeWithText(text = ALIAS_PLACEHOLDER).performClick()
            waitForIdle()
            onNode(matcher = isFocused()).performTextInput(text = ALIAS)
            waitForIdle()
            // Checklist 3: the row's tag and the Inspector's "Read by" count the alias reader too.
            onNode(matcher = hasText(text = FIELD) and hasText(text = ONE_READER)).assertExists()
            onNode(matcher = onlyText(text = ONE_READER)).assertExists()
            val rowsBefore = productNodeCount()

            onAllNodesWithText(text = REMOVE).onFirst().performClick()
            waitForIdle()

            assertEquals(expected = rowsBefore, actual = productNodeCount(), message = "the field is still there")
            assertEquals(expected = 1, actual = onAllNodes(matcher = reason and inToast).fetchSemanticsNodes().size)
        }
    }

    /**
     * A project whose rule file does not parse when it is opened has no good parse to fall back on: who
     * emits an action is unknown, so no action is removed until the file is fixed.
     */
    @Test
    fun `removing an action while a rule file does not parse is refused with a toast and the same status`() {
        val root = Files.createTempDirectory("unparsable-project")
        Path.of(SAMPLE_DIR).toFile().copyRecursively(target = root.toFile())
        val broken = root.resolve("rules").resolve(FILE_READING)
        Files.writeString(broken, BROKEN + Files.readString(broken))

        try {
            runOpenedProject(manifest = root.resolve("manifest.yaml")) {
                onNodeWithText(text = "Actions").performClick()
                waitForIdle()
                onAllNodesWithText(text = ACTION, substring = true).onFirst().performClick()
                waitForIdle()
                val rowsBefore = actionNodeCount()

                onAllNodesWithText(text = REMOVE).onFirst().performClick()
                waitForIdle()

                assertEquals(expected = rowsBefore, actual = actionNodeCount(), message = "the action is still there")
                val unparsable = hasText(text = "Fix the rule text first: rules/$FILE_READING does not parse.")
                val toast = onAllNodes(matcher = unparsable and inToast).fetchSemanticsNodes().single()
                val status = onAllNodes(matcher = unparsable and !inToast).fetchSemanticsNodes().single()
                assertEquals(expected = textOf(node = toast), actual = textOf(node = status))
            }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    /** The Inspector's Remove is refused for the canvas × reason: a rule file of the entry does not parse. */
    @Test
    fun `removing a field from the Inspector while a rule file does not parse is refused with the same toast`() {
        val root = Files.createTempDirectory("unparsable-project")
        Path.of(SAMPLE_DIR).toFile().copyRecursively(target = root.toFile())
        val broken = root.resolve("rules").resolve(FILE_READING)
        Files.writeString(broken, BROKEN + Files.readString(broken))

        try {
            runOpenedProject(manifest = root.resolve("manifest.yaml")) {
                selectFieldInSchema()
                val rowsBefore = productNodeCount()

                onNodeWithText(text = "Remove field").performScrollTo().performClick()
                waitForIdle()

                assertEquals(expected = rowsBefore, actual = productNodeCount(), message = "the field is still there")
                val unparsable = hasText(text = "Fix the rule text first: rules/$FILE_READING does not parse.")
                onAllNodes(matcher = unparsable and inToast).fetchSemanticsNodes().single()
            }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    /** A node whose whole text is [text]: the Inspector's count, not a schema row that also shows it. */
    private fun onlyText(text: String): SemanticsMatcher {
        return SemanticsMatcher(description = "text is exactly '$text'") { node ->
            node.config.getOrElseNullable(key = SemanticsProperties.Text) { null }?.map { part -> part.text } ==
                listOf(text)
        }
    }

    private fun DesktopComposeUiTest.actionNodeCount(): Int {
        return onAllNodesWithText(text = ACTION, substring = true).fetchSemanticsNodes().size
    }

    /** Opens a rule file that does not read `product`, then selects `product` in the Schema area. */
    private fun DesktopComposeUiTest.selectReadFieldInSchema() {
        openFile(name = FILE_NOT_READING)
        selectFieldInSchema()
    }

    private fun DesktopComposeUiTest.openFile(name: String) {
        onNodeWithContentDescription(label = "File: ", substring = true).performClick()
        waitForIdle()
        onNode(matcher = hasText(text = name) and hasAnyAncestor(matcher = isPopup())).performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.selectFieldInSchema() {
        onNodeWithText(text = "Schema").performClick()
        waitForIdle()
        // The × shows once the row is selected.
        onAllNodesWithText(text = FIELD).onFirst().performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.productNodeCount(): Int {
        return onAllNodesWithText(text = FIELD).fetchSemanticsNodes().size
    }

    private fun textOf(node: androidx.compose.ui.semantics.SemanticsNode): String {
        return node.config[SemanticsProperties.Text].joinToString(separator = "") { text -> text.text }
    }

    private companion object {
        const val FIELD = "product"
        const val ALIAS = "loanProduct"
        const val ONE_READER = "1 rule"
        const val ACTION = "marginBps"
        const val SAMPLE_DIR = "src/commonMain/composeResources/files/samples/loan-decisioning"
        const val REMOVE = "×"
        const val REFUSAL = "Not removed: product is read by"
        const val FILE_NOT_READING = "applicant-ratios.rule"
        const val FILE_READING = "underwriting-decision.rule"
        const val READING_RULE_HEADER = "rule \"auto-approve\""
        const val BROKEN = "%%% broken "
        const val ALIAS_PLACEHOLDER = "(optional)"
        const val TYPED = "q"
        const val FRAME_SLACK = 100L
        const val VALIDATION_SETTLE_MS = 1_000L
    }
}
