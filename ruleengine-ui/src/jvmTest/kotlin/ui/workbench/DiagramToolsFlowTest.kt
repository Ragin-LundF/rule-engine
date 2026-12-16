package ui.workbench

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import ruleengine.dsl.parser.Parser
import ui.AppTheme
import ui.Bg
import ui.diagrams.model.DiagramData
import ui.editor.rules.RuleEditorState
import ui.theme.LocalWindowSize
import ui.workbench.diagram.DiagramModeHost
import ui.workbench.workspace.COMPLEX_RULE_NAME
import ui.workbench.workspace.runLoanSample
import ui.workbench.workspace.showMode
import java.io.File
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** C-28 on the Loan Decisioning sample: the stage draws the diagram and the scale group clamps and resets. */
@OptIn(ExperimentalTestApi::class)
class DiagramToolsFlowTest {

    @Test
    fun `stage shows the diagram under the tools`() {
        runLoanSample {
            showMode(mode = "Diagram")

            onNodeWithText(text = "Export PNG").assertExists()
            onNodeWithText(text = "Expand").assertExists()
            onNodeWithText(text = "100%").assertExists()
            onNodeWithText(text = "Rule trees").assertExists()
            onNodeWithText(text = COMPLEX_RULE_NAME).assertExists()
        }
    }

    @Test
    fun `zoom in stops at 170 percent, zoom out at 70 percent, and reset returns to 100`() {
        runLoanSample {
            showMode(mode = "Diagram")

            repeat(times = 7) { onNodeWithContentDescription(label = "Zoom in").performClick() }
            onNodeWithText(text = "170%").assertExists()
            onNodeWithContentDescription(label = "Zoom in").assertIsNotEnabled()

            onNodeWithContentDescription(label = "Reset zoom", substring = true).performClick()
            onNodeWithText(text = "100%").assertExists()
            onNodeWithContentDescription(label = "Zoom in").assertIsEnabled()

            repeat(times = 3) { onNodeWithContentDescription(label = "Zoom out").performClick() }
            onNodeWithText(text = "70%").assertExists()
            onNodeWithContentDescription(label = "Zoom out").assertIsNotEnabled()
            onNodeWithText(text = COMPLEX_RULE_NAME).assertExists()
        }
    }

    @Test
    fun `reset announces the current percentage`() {
        runLoanSample {
            showMode(mode = "Diagram")

            onNodeWithContentDescription(label = "Reset zoom, 100%").assertExists()
            onNodeWithContentDescription(label = "Zoom in").performClick()
            onNodeWithContentDescription(label = "Reset zoom, 110%").assertExists()
        }
    }

    @Test
    fun `zoom in keeps keyboard focus at the limit`() {
        runLoanSample {
            showMode(mode = "Diagram")
            repeat(times = 7) { onNodeWithContentDescription(label = "Zoom in").performClick() }

            onNodeWithContentDescription(label = "Zoom in").requestFocus().assertIsFocused().performClick()

            onNodeWithContentDescription(label = "Zoom in").assertIsFocused()
            onNodeWithText(text = "170%").assertExists()
        }
    }

    @Test
    fun `view tabs switch the diagram that is shown`() {
        runLoanSample {
            showMode(mode = "Diagram")
            onAllNodesWithContentDescription(label = "Edit condition ", substring = true)[0].assertExists()

            onNodeWithText(text = "Outcome map").performClick()

            onAllNodesWithContentDescription(label = "Edit condition ", substring = true)
                .assertCountEquals(expectedSize = 0)
            onNodeWithText(text = "OUTCOMES BY VALUE").assertExists()
        }
    }

    @Test
    fun `expand opens a window with the same bar, restore is its toggle`() {
        runLoanSample {
            showMode(mode = "Diagram")
            onNodeWithText(text = "Restore").assertDoesNotExist()

            onNodeWithText(text = "Expand").performClick()
            waitForIdle()

            onNodeWithText(text = "Restore").assertExists()
            assertEquals(expected = 2, actual = onAllNodesWithText(text = "Export PNG").fetchSemanticsNodes().size)
        }
        // A click cannot be dispatched into the second real window from the test thread, so Restore is
        // checked on the host the window shows: the bar offers Restore and its click runs the window's close.
        var restored = false
        runHost(width = WIDE, expanded = true, onToggleExpanded = { restored = true }) {
            onNodeWithText(text = "Expand").assertDoesNotExist()
            onNodeWithText(text = "Restore").performClick()
        }
        assertTrue(actual = restored)
    }

    @Test
    fun `png capture is the unzoomed diagram while the stage is zoomed`() {
        runHost(width = WIDE) { layer ->
            val unzoomed = runBlocking { layer().toImageBitmap() }

            repeat(times = 7) { onNodeWithContentDescription(label = "Zoom in").performClick() }
            waitForIdle()
            onNodeWithText(text = "170%").assertExists()
            val zoomed = runBlocking { layer().toImageBitmap() }

            assertEquals(expected = unzoomed.width, actual = zoomed.width)
            assertEquals(expected = unzoomed.height, actual = zoomed.height)
            assertTrue(actual = unzoomed.width > 0 && unzoomed.height > 0)
        }
    }

    @Test
    fun `the toolbar wraps onto a second row when the panel is narrow`() {
        runHost(width = NARROW) {
            val tabTop = onNodeWithText(text = "Rule trees").fetchSemanticsNode().boundsInRoot.top
            val exportTop = onNodeWithText(text = "Export PNG").fetchSemanticsNode().boundsInRoot.top
            assertTrue(actual = exportTop > tabTop)
        }
        runHost(width = WIDE) {
            val tabTop = onNodeWithText(text = "Rule trees").fetchSemanticsNode().boundsInRoot.top
            val exportTop = onNodeWithText(text = "Export PNG").fetchSemanticsNode().boundsInRoot.top
            assertEquals(expected = tabTop, actual = exportTop, absoluteTolerance = TOLERANCE)
        }
    }

    /** The host on its own with the Loan Decisioning rule files, so the capture layer can be read. */
    private fun runHost(
        width: Int,
        expanded: Boolean = false,
        onToggleExpanded: () -> Unit = {},
        block: DesktopComposeUiTest.(() -> GraphicsLayer) -> Unit,
    ) {
        val rules = File("src/commonMain/composeResources/files/samples/loan-decisioning/rules")
            .listFiles { file -> file.extension == "rule" }
            .orEmpty()
            .sortedBy { file -> file.name }
            .flatMap { file -> Parser(input = file.readText()).parseRules() }
        val state = RuleEditorState(scope = CoroutineScope(context = EmptyCoroutineContext))
        var captured: GraphicsLayer? = null
        runDesktopComposeUiTest(width = width, height = HEIGHT) {
            setContent {
                AppTheme {
                    CompositionLocalProvider(LocalWindowSize provides DpSize(width = width.dp, height = HEIGHT.dp)) {
                        Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                            val layer = rememberGraphicsLayer()
                            captured = layer
                            DiagramModeHost(
                                state = state,
                                data = DiagramData(rules = rules),
                                expanded = expanded,
                                onToggleExpanded = onToggleExpanded,
                                onExportPng = {},
                                captureLayer = layer,
                            )
                        }
                    }
                }
            }
            waitForIdle()
            block { checkNotNull(captured) }
        }
    }

    private companion object {
        const val WIDE = 1_400
        const val NARROW = 420
        const val HEIGHT = 900
        const val TOLERANCE = 2f
    }
}
