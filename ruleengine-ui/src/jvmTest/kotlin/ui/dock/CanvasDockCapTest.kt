package ui.dock

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ui.AppTheme
import ui.dock.model.DockBadge
import ui.dock.model.DockBadgeKind
import ui.dock.model.DockTab
import ui.theme.LocalWindowSize
import ui.theme.dimens.DockDimens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What [CanvasDockScaffold] lets the preview be, however tall the saved height is: the smallest of the
 * request, the viewport cap and what the canvas leaves. Each test makes exactly one limit the binding one.
 */
@OptIn(ExperimentalTestApi::class)
class CanvasDockCapTest {

    @Test
    fun `the preview stops at 34 percent of the window though more is saved and room is left`() {
        val preview = previewHeight(window = 1000, layout = 1000, requested = 600f)

        assertEquals(expected = 340f, actual = preview)
    }

    @Test
    fun `a long-expression rule on a short window caps the preview at 22 percent`() {
        assertEquals(expected = 154f, actual = previewHeight(window = 700, layout = 700, requested = 400f, long = true))
        assertEquals(expected = 238f, actual = previewHeight(window = 700, layout = 700, requested = 400f))
    }

    @Test
    fun `the canvas keeps its floor when the cap alone would leave it less`() {
        val floor = MIN_CANVAS_HEIGHT.value + DockDimens.COLLAPSED_HEIGHT.value

        assertEquals(expected = 500f - floor, actual = previewHeight(window = 2000, layout = 500, requested = 600f))
    }

    @Test
    fun `a collapsed bar carrying a tag is no taller than the floor reserves for it`() {
        var barPx = 0
        runDesktopComposeUiTest(width = 900, height = 700) {
            setContent {
                AppTheme {
                    CompositionLocalProvider(LocalWindowSize provides DpSize(width = 900.dp, height = 700.dp)) {
                        CanvasDockScaffold(
                            expanded = false,
                            dockHeight = 116.dp,
                            dock = { TaggedBarDock() },
                            canvas = {},
                        )
                    }
                }
            }
            barPx = onNodeWithTag(testTag = "dock").fetchSemanticsNode().size.height
        }

        assertTrue(actual = barPx <= DockDimens.COLLAPSED_HEIGHT.value, message = "bar is $barPx dp")
    }

    @Composable
    private fun TaggedBarDock() {
        EditorDock(
            tabs = listOf(
                DockTab(
                    id = "checks",
                    title = "Checks",
                    badge = DockBadge(text = "2", kind = DockBadgeKind.WARNING),
                ) { Text(text = "body") },
            ),
            selectedTabId = "checks",
            onSelectTab = {},
            expanded = false,
            onToggleExpanded = {},
            modifier = Modifier.testTag(tag = "dock"),
        )
    }

    private fun previewHeight(window: Int, layout: Int, requested: Float, long: Boolean = false): Float {
        var height = 0f
        runDesktopComposeUiTest(width = 900, height = layout) {
            setContent {
                AppTheme {
                    CompositionLocalProvider(LocalWindowSize provides DpSize(width = 900.dp, height = window.dp)) {
                        CanvasDockScaffold(
                            expanded = true,
                            dockHeight = requested.dp,
                            longExpression = long,
                            dock = {
                                Box(
                                    modifier = Modifier.height(height = LocalDockPreviewHeight.current)
                                        .testTag(tag = "preview"),
                                )
                            },
                            canvas = { Box(modifier = Modifier.fillMaxSize()) },
                        )
                    }
                }
            }
            waitForIdle()
            height = onNodeWithTag(testTag = "preview").fetchSemanticsNode().size.height / density.density
        }
        return height
    }
}
