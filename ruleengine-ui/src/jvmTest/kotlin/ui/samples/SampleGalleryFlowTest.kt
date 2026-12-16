package ui.samples

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import ui.workbench.workspace.runLoanSample
import ui.workbench.workspace.showMode
import ui.workbench.workspace.typeInCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** T9.4: the Samples area on the real editor. */
@OptIn(ExperimentalTestApi::class)
class SampleGalleryFlowTest {

    @Test
    fun `the gallery shows all nine samples, each with a rule file count and a way to browse and load`() {
        runLoanSample {
            openSamples()
            assertEquals(expected = 9, actual = SampleRegistry.all.size)
            SampleRegistry.all.forEach { descriptor ->
                scrollToCard(name = descriptor.name)
                onNodeWithContentDescription(label = "Browse files of ${descriptor.name}").assertExists()
                onNodeWithContentDescription(label = "Load Sample ${descriptor.name}").assertExists()
                onAllNodesWithText(text = "${descriptor.ruleCount} rule files")[0].assertExists()
            }
        }
    }

    @Test
    fun `cancelling the replacement keeps the edits and confirming replaces them`() {
        runLoanSample {
            showMode(mode = "Code")
            typeInCode(rule = "affordability-basis", old = "affordability-basis", new = "z")
            assertTrue(actual = codeShows(rule = "z"))

            openSamples()
            askToLoad(name = OTHER_SAMPLE)
            onNodeWithText(text = "Load \"$OTHER_SAMPLE\"?").assertExists()
            onNodeWithText(text = "Cancel").performClick()
            waitForIdle()
            onAllNodesWithText(text = "Load \"$OTHER_SAMPLE\"?").assertCountEquals(expectedSize = 0)

            openArea(label = "Rules")
            assertTrue(actual = codeShows(rule = "z"), message = "Cancel must leave the edit in the editor")

            openSamples()
            askToLoad(name = OTHER_SAMPLE)
            onAllNodesWithText(text = "Load Sample").onLast().performClick()
            waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
                onAllNodesWithText(text = "Load \"$OTHER_SAMPLE\"?").fetchSemanticsNodes().isEmpty()
            }
            waitForIdle()
            assertTrue(actual = !codeShows(rule = "z"), message = "Confirm must replace the edited rules")
        }
    }

    @Test
    fun `browsing shows a sample's files read only and returns without loading anything`() {
        runLoanSample {
            showMode(mode = "Code")
            typeInCode(rule = "affordability-basis", old = "affordability-basis", new = "z")

            openSamples()
            scrollToCard(name = OTHER_SAMPLE)
            onNodeWithContentDescription(label = "Browse files of $OTHER_SAMPLE").performClick()
            waitForIdle()

            onNodeWithText(text = "← All samples").assertExists()
            onNodeWithContentDescription(label = "Browse source, read only", substring = true).assertExists()
            onAllNodes(matcher = hasSetTextAction()).assertCountEquals(expectedSize = 0)
            onNodeWithText(text = "← All samples").performClick()
            waitForIdle()
            scrollToCard(name = OTHER_SAMPLE)

            onNodeWithContentDescription(label = "Browse files of $OTHER_SAMPLE").performClick()
            waitForIdle()
            onNodeWithText(text = "Return to workspace").performClick()
            waitForIdle()
            assertTrue(actual = codeShows(rule = "z"), message = "browsing must not touch the editor")
        }
    }

    private fun DesktopComposeUiTest.openSamples() {
        openArea(label = "Samples")
    }

    private fun DesktopComposeUiTest.openArea(label: String) {
        onNode(matcher = hasText(text = label) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
            .performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.scrollToCard(name: String) {
        onNode(matcher = hasScrollToIndexAction())
            .performScrollToNode(matcher = hasContentDescription(value = "Load Sample $name"))
        waitForIdle()
    }

    private fun DesktopComposeUiTest.askToLoad(name: String) {
        scrollToCard(name = name)
        onNodeWithContentDescription(label = "Load Sample $name").performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.codeShows(rule: String): Boolean {
        return onAllNodes(matcher = hasSetTextAction() and hasText(text = "rule \"$rule\"", substring = true))
            .fetchSemanticsNodes().isNotEmpty()
    }

    private companion object {
        const val OTHER_SAMPLE = "Financial Transactions"
        const val LOAD_TIMEOUT_MS = 15_000L
    }
}
