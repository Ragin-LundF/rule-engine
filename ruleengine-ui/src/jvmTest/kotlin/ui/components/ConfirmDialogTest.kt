package ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import ui.AppTheme
import ui.Bg
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.SurfaceDimens
import kotlin.test.Test
import kotlin.test.assertEquals

/** C-27: how the dialog closes and how wide it is. */
@OptIn(ExperimentalTestApi::class)
class ConfirmDialogTest {

    @Test
    fun `Esc closes the dialog and never reaches the screen underneath`() {
        var dismissed = 0
        var escUnderneath = 0
        runDesktopComposeUiTest(width = WIDE_WINDOW, height = WINDOW_HEIGHT) {
            setContent {
                AppTheme {
                    val underneath = remember { FocusRequester() }
                    var open by remember { mutableStateOf(value = true) }
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .focusRequester(focusRequester = underneath)
                            .onKeyEvent { event ->
                                val esc = event.type == KeyEventType.KeyDown && event.key == Key.Escape
                                if (esc) escUnderneath++
                                esc
                            }
                            .focusable(),
                        color = Bg,
                    ) {}
                    LaunchedEffect(Unit) { underneath.requestFocus() }
                    if (open) {
                        TestDialog(
                            onDismiss = {
                                dismissed++
                                open = false
                            },
                        )
                    }
                }
            }
            waitForIdle()

            onNodeWithText(text = TITLE).performKeyInput { pressKey(key = Key.Escape) }
            waitForIdle()

            assertEquals(expected = 1, actual = dismissed)
            assertEquals(expected = 0, actual = escUnderneath)
            onAllNodesWithText(text = TITLE).assertCountEquals(expectedSize = 0)
        }
    }

    @Test
    fun `the close icon dismisses without confirming`() {
        var dismissed = 0
        var confirmed = 0
        runDialog(width = WIDE_WINDOW, onDismiss = { dismissed++ }, onConfirm = { confirmed++ }) {
            onNodeWithContentDescription(label = "Close").performClick()
            waitForIdle()

            assertEquals(expected = 1, actual = dismissed)
            assertEquals(expected = 0, actual = confirmed)
        }
    }

    @Test
    fun `a click on the backdrop dismisses without confirming`() {
        var dismissed = 0
        var confirmed = 0
        runDialog(width = WIDE_WINDOW, onDismiss = { dismissed++ }, onConfirm = { confirmed++ }) {
            // The dialog adds its own root above the window's; its backdrop covers the whole window.
            onAllNodes(matcher = isRoot()).onLast().performMouseInput { click(position = Offset(x = 20f, y = 20f)) }
            waitForIdle()

            assertEquals(expected = 1, actual = dismissed)
            assertEquals(expected = 0, actual = confirmed)
        }
    }

    @Test
    fun `the title is a heading and the dialog opens with focus on Close`() {
        runDialog(width = WIDE_WINDOW) {
            onNodeWithText(text = TITLE).assert(matcher = isHeading())
            onNodeWithContentDescription(label = "Close").assertIsFocused()
        }
    }

    @Test
    fun `the dialog is 480 wide, and never wider than 90 percent of the window`() {
        runDialog(width = WIDE_WINDOW) {
            assertEquals(
                expected = SurfaceDimens.DIALOG_WIDTH.value,
                actual = dialogWidth().value,
                absoluteTolerance = HALF_DP,
            )
        }
        runDialog(width = NARROW_WINDOW) {
            val expected = NARROW_WINDOW * SurfaceDimens.DIALOG_MAX_FRACTION
            assertEquals(expected = expected, actual = dialogWidth().value, absoluteTolerance = HALF_DP)
        }
    }

    /** The title starts and the close button ends one padding plus the border inside the dialog's edges. */
    private fun DesktopComposeUiTest.dialogWidth(): Dp {
        val title = onNodeWithText(text = TITLE).getBoundsInRoot()
        val close = onNodeWithContentDescription(label = "Close").getBoundsInRoot()
        val inset = SurfaceDimens.DIALOG_PADDING + ControlDimens.BORDER
        return close.right - title.left + inset * 2
    }

    private fun runDialog(
        width: Int,
        onDismiss: () -> Unit = {},
        onConfirm: () -> Unit = {},
        block: DesktopComposeUiTest.() -> Unit,
    ) {
        runDesktopComposeUiTest(width = width, height = WINDOW_HEIGHT) {
            setContent {
                AppTheme {
                    TestDialog(onDismiss = onDismiss, onConfirm = onConfirm)
                }
            }
            waitForIdle()
            block()
        }
    }

    @Composable
    private fun TestDialog(onDismiss: () -> Unit, onConfirm: () -> Unit = {}) {
        ConfirmDialog(
            title = TITLE,
            message = "Something to decide.",
            confirmLabel = "Proceed",
            onConfirm = onConfirm,
            onDismiss = onDismiss,
        )
    }

    private companion object {
        const val TITLE = "Pick an answer"
        const val WIDE_WINDOW = 1_280
        const val NARROW_WINDOW = 400
        const val WINDOW_HEIGHT = 720
        const val HALF_DP = 0.5f
    }
}
