package ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import ui.AppTheme
import ui.theme.dimens.ResponsiveDimens
import ui.workbench.RightPanelController
import ui.workbench.RightPanelPersistence
import ui.workbench.RuleWorkbenchViewModel
import ui.workbench.model.RuleWorkbenchState
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Dragging the right panel's grip, end to end: the shell turns each drag step into a new absolute width
 * (`rightPanelWidth(window) + delta`), and `RightPanelController` clamps it. The panel starts unset, so the
 * first step also proves the window default (`asideWidth`) is where the drag begins.
 */
@OptIn(ExperimentalTestApi::class)
class WorkbenchShellTest {

    @Test
    fun `dragging the grip left by 100 widens the panel by 100`() {
        runShell {
            // One gesture: past the touch slop first, so the measured step is the drag itself.
            pressGrip()
            val before = moveBy(dx = -SLOP_STEP)
            val after = moveBy(dx = -DRAG)
            release()

            assertNear(expected = before + DRAG, actual = after, what = "panel width after a 100 dp drag")
        }
    }

    @Test
    fun `dragging past the maximum stops at the maximum`() {
        runShell {
            pressGrip()
            moveBy(dx = -SLOP_STEP)
            moveBy(dx = -FAR)
            release()

            assertNear(expected = RightPanelPersistence.MAX_WIDTH, actual = panelWidth(), what = "clamped width")
        }
    }

    private fun runShell(block: ShellScope.() -> Unit) {
        val width = mutableStateOf<Float?>(value = null)
        val controller = RightPanelController(
            expanded = mutableStateOf(value = true),
            width = width,
            viewModel = RuleWorkbenchViewModel(initialState = RuleWorkbenchState.Empty),
            saveExpanded = {},
            saveWidth = {},
            saveTab = {},
        )
        runDesktopComposeUiTest(width = WINDOW_WIDTH, height = WINDOW_HEIGHT) {
            setContent {
                AppTheme {
                    WorkbenchShell(
                        topBar = {},
                        bottomBar = {},
                        iconRail = {},
                        centerContent = {},
                        rightPanel = { Box(modifier = Modifier.fillMaxSize().testTag(PANEL_TAG)) },
                        rightPanelWidth = { window ->
                            width.value?.let { stored -> Dp(value = stored) } ?: ResponsiveDimens.asideWidth(window)
                        },
                        onRightPanelResize = { newWidth -> controller.setWidth(value = newWidth.value) },
                    )
                }
            }
            ShellScope(test = this).block()
        }
    }

    private class ShellScope(val test: DesktopComposeUiTest) {
        /** Width including the panel's 1 dp start line, as the shell counts it. */
        fun panelWidth(): Float {
            val root = test.onRoot().fetchSemanticsNode().boundsInRoot
            val panel = test.onNodeWithTag(testTag = PANEL_TAG).fetchSemanticsNode().boundsInRoot
            return root.right - panel.left + BORDER
        }

        /** Presses the mouse on the panel's start line, where the grip straddles it. */
        fun pressGrip() {
            val root = test.onRoot().fetchSemanticsNode().boundsInRoot
            val start = Offset(x = root.right - panelWidth(), y = root.height / 2)
            test.onRoot().performMouseInput {
                moveTo(position = start)
                press()
            }
        }

        /** Moves the pressed mouse sideways and returns the panel width afterwards. */
        fun moveBy(dx: Float): Float {
            test.onRoot().performMouseInput { moveBy(delta = Offset(x = dx, y = 0f)) }
            test.waitForIdle()
            return panelWidth()
        }

        fun release() {
            test.onRoot().performMouseInput { release() }
            test.waitForIdle()
        }
    }

    private fun assertNear(expected: Float, actual: Float, what: String) {
        assertTrue(actual = abs(expected - actual) <= TOLERANCE, message = "$what: expected $expected, was $actual")
    }

    private companion object {
        const val WINDOW_WIDTH = 1_600
        const val WINDOW_HEIGHT = 900
        const val PANEL_TAG = "shell-test-panel"
        const val BORDER = 1f
        const val SLOP_STEP = 40f
        const val DRAG = 100f
        const val FAR = 2_000f
        const val TOLERANCE = 1f
    }
}
