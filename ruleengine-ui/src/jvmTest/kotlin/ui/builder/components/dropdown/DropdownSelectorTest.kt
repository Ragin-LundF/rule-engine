package ui.builder.components.dropdown

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import ui.AppTheme
import ui.Bg
import ui.PrimaryBlue
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** C-03 select: a control-sized box announced as a dropdown, opening its options on click. */
@OptIn(ExperimentalTestApi::class)
class DropdownSelectorTest {

    @Test
    fun `the select is a border-box control-sized dropdown that offers its options and reports the choice`() {
        var chosen: String? = null
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                AppTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                        DropdownSelector(
                            selected = "equals",
                            options = listOf("equals", "contains"),
                            onSelected = { option -> chosen = option },
                        )
                    }
                }
            }
            val trigger = onNodeWithText(text = "equals")
            trigger.assert(matcher = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList))
            // Border-box content: the 17 dp chevron is the tallest item (the 1.3 em line is 16.9 dp).
            val content = maxOf(ControlDimens.ICON.value, WorkbenchType.button.fontSize.value * BUTTON_LINE)
            val expected = (ControlDimens.CONTROL_PADDING_V + ControlDimens.BORDER).value * 2 + content
            val height = trigger.getBoundsInRoot().run { bottom - top }
            assertEquals(expected = expected, actual = height.value, absoluteTolerance = HALF_DP)

            trigger.performClick()
            waitForIdle()
            onNodeWithText(text = "contains").performClick()
            waitForIdle()
        }
        assertEquals(expected = "contains", actual = chosen)
    }

    @Test
    fun `keyboard focus rings the select`() {
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                AppTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                        DropdownSelector(selected = "equals", options = listOf("equals"), onSelected = {})
                    }
                }
            }
            val trigger = onNodeWithText(text = "equals")
            assertTrue(actual = !edgeOf(node = trigger).isNear(other = PrimaryBlue), message = "ring before focus")

            onRoot().performKeyInput { pressKey(key = Key.Tab) }
            waitForIdle()

            trigger.assertIsFocused()
            val edge = edgeOf(node = trigger)
            assertTrue(actual = edge.isNear(other = PrimaryBlue), message = "expected the focus ring, was $edge")
        }
    }

    /** Just inside the 1 dp border, half-way down: the 2 dp ring covers it while focused. */
    private fun DesktopComposeUiTest.edgeOf(node: SemanticsNodeInteraction): Color {
        val pixels = node.captureToImage().toPixelMap()
        val x = with(density) { ControlDimens.BORDER.roundToPx() }
        return pixels[x, pixels.height / 2]
    }

    private fun Color.isNear(other: Color): Boolean {
        return abs(red - other.red) <= COLOR_TOLERANCE &&
            abs(green - other.green) <= COLOR_TOLERANCE &&
            abs(blue - other.blue) <= COLOR_TOLERANCE
    }

    private companion object {
        const val HALF_DP = 0.5f
        const val COLOR_TOLERANCE = 0.02f

        /** `WorkbenchType.button` line height in em; `TextUnit.value` of 1.3.em. */
        val BUTTON_LINE = WorkbenchType.button.lineHeight.value

        const val WIDTH = 400
        const val HEIGHT = 300
    }
}
