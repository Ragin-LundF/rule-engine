package ui.components.header

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import ui.AppTheme
import ui.theme.dimens.ControlDimens
import kotlin.test.Test
import kotlin.test.assertEquals

/** `menu()`: items are full-width bordered `fill left` buttons, and the selected one says so to assistive tech. */
@OptIn(ExperimentalTestApi::class)
class HeaderMenuTest {

    @Test
    fun `items fill the menu width and the selected one is marked selected`() {
        runDesktopComposeUiTest {
            setContent {
                AppTheme {
                    HeaderMenu(expanded = true, onDismissRequest = {}) {
                        HeaderMenuItem(label = SHORT, onClick = {}, selected = true)
                        HeaderMenuItem(label = LONG, onClick = {})
                    }
                }
            }
            waitForIdle()

            val short = onNodeWithText(text = SHORT).getBoundsInRoot()
            val long = onNodeWithText(text = LONG).getBoundsInRoot()
            assertEquals(expected = long.right - long.left, actual = short.right - short.left)
            assertEquals(expected = long.left, actual = short.left)
            val label = onNodeWithText(text = SHORT, useUnmergedTree = true).getBoundsInRoot()
            assertEquals(
                expected = (short.left + ControlDimens.CONTROL_PADDING_H + ControlDimens.BORDER).value,
                actual = label.left.value,
                absoluteTolerance = HALF_DP,
                message = "the label starts at the item's start padding, not centred",
            )
            onNodeWithText(text = SHORT).assertIsSelected()
            onNodeWithText(text = LONG).assertIsNotSelected()
        }
    }

    private companion object {
        const val SHORT = "Go"
        const val LONG = "A considerably longer menu label"
        const val HALF_DP = 0.5f
    }
}
