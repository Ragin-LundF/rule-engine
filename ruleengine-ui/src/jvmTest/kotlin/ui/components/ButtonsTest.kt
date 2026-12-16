package ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.Dp
import ui.AppTheme
import ui.Bg
import ui.BorderColor
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.TextOnPrimary
import ui.components.icons.WorkbenchIcons
import ui.theme.BrandColors
import ui.theme.ThemeController
import ui.theme.dimens.ControlDimens
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** C-01: the states every button shares, checked on the rendered pixels. */
@OptIn(ExperimentalTestApi::class)
class ButtonsTest {

    @Test
    fun `every variant is at least the control height`() {
        runButtons(dark = false) {
            listOf("Primary", "Secondary", "Link").forEach { text ->
                assertAtLeastControlHeight(node = onNodeWithText(text = text), name = text)
            }
            assertAtLeastControlHeight(node = onNodeWithContentDescription(label = ICON_NAME), name = ICON_NAME)
        }
    }

    @Test
    fun `an icon button is the icon plus its padding and border, as in the border-box prototype`() {
        runButtons(dark = false) {
            val width = onNodeWithContentDescription(label = ICON_NAME).getBoundsInRoot().run { right - left }

            val expected = ControlDimens.ICON + (ControlDimens.ICON_BUTTON_PADDING + ControlDimens.BORDER) * 2
            assertEquals(expected = expected.value, actual = width.value, absoluteTolerance = HALF_DP)
        }
    }

    @Test
    fun `keyboard focus draws the ring, a mouse click does not`() {
        runButtons(dark = false) {
            val button = onNodeWithText(text = "Secondary")
            assertTrue(actual = edgeOf(node = button).isNear(other = BorderColor.compositeOver(background = Bg)))

            button.performClick()
            waitForIdle()
            assertTrue(
                actual = !edgeOf(node = button).isNear(other = PrimaryBlue),
                message = "a click should not show the keyboard focus ring",
            )

            // The click left the focus on the button: Tab away and Shift+Tab back reach it by keyboard.
            refocusByKeyboard(node = button)
            assertTrue(actual = edgeOf(node = button).isNear(other = PrimaryBlue), message = "focus ring missing")
        }
    }

    @Test
    fun `a focused primary button rings in the text colour, which stays visible on its fill`() {
        runButtons(dark = false) {
            val button = onNodeWithText(text = "Primary")
            button.performClick()
            refocusByKeyboard(node = button)

            assertTrue(actual = edgeOf(node = button).isNear(other = TextOnPrimary), message = "focus ring missing")
        }
    }

    // Dark only: the light wash is within the colour tolerance of the light background.
    @Test
    fun `hover washes a button, a disabled one stays as it is`() {
        runButtons(dark = true) {
            val enabled = onNodeWithText(text = "Secondary")
            enabled.performMouseInput { moveTo(position = center) }
            waitForIdle()
            assertTrue(actual = fillOf(node = enabled).isNear(other = PrimaryGlow), message = "no hover wash")

            val disabled = onNodeWithText(text = "Disabled secondary")
            disabled.performMouseInput { moveTo(position = center) }
            waitForIdle()
            assertTrue(
                actual = fillOf(node = disabled).isNear(other = Bg),
                message = "a disabled button reacted to hover",
            )
        }
    }

    @Test
    fun `a switched-on button shows the wash without hover`() {
        runButtons(dark = true) {
            assertTrue(actual = fillOf(node = onNodeWithText(text = "Switched on")).isNear(other = PrimaryGlow))
        }
    }

    @Test
    fun `hover brightens a primary fill`() {
        runButtons(dark = false) {
            val button = onNodeWithText(text = "Primary")
            assertTrue(actual = fillOf(node = button).isNear(other = BrandColors.PRIMARY_FILL))

            button.performMouseInput { moveTo(position = center) }
            waitForIdle()
            assertTrue(actual = fillOf(node = button).isNear(other = BrandColors.PRIMARY_FILL_HOVER))
        }
    }

    @Test
    fun `a disabled button fades to the disabled alpha`() {
        runButtons(dark = false) {
            val fill = fillOf(node = onNodeWithText(text = "Disabled primary"))

            val faded = BrandColors.PRIMARY_FILL.copy(alpha = ControlDimens.DISABLED_ALPHA)
            val expected = faded.compositeOver(background = Bg)
            assertTrue(actual = fill.isNear(other = expected), message = "expected $expected, was $fill")
        }
    }

    @Test
    fun `an icon button names itself for screen readers and shows the name as a tooltip`() {
        var clicks = 0
        runButtons(dark = false, onIconClick = { clicks++ }) {
            val icon = onNodeWithContentDescription(label = ICON_NAME)
            icon.performMouseInput { moveTo(position = center) }
            mainClock.advanceTimeBy(milliseconds = TOOLTIP_WAIT_MILLIS)
            waitForIdle()
            onNodeWithText(text = ICON_NAME).assertExists()

            icon.performClick()
        }
        assertEquals(expected = 1, actual = clicks)
    }

    private fun DesktopComposeUiTest.assertAtLeastControlHeight(node: SemanticsNodeInteraction, name: String) {
        val height = node.getBoundsInRoot().run { bottom - top }
        assertTrue(actual = height >= ControlDimens.CONTROL_MIN_HEIGHT, message = "$name is $height high")
    }

    /**
     * Tab away and Shift+Tab back: the clicked [node] keeps focus, now reached by keyboard. The mouse leaves
     * first, so no hover hides the border the ring has to cover.
     */
    private fun DesktopComposeUiTest.refocusByKeyboard(node: SemanticsNodeInteraction) {
        onRoot().performMouseInput { moveTo(position = bottomRight) }
        onRoot().performKeyInput { pressKey(key = Key.Tab) }
        onRoot().performKeyInput { withKeyDown(key = Key.ShiftLeft) { pressKey(key = Key.Tab) } }
        waitForIdle()
        node.assertIsFocused()
    }

    /** Middle of the start edge: where the border and the focus ring are drawn. */
    private fun DesktopComposeUiTest.edgeOf(node: SemanticsNodeInteraction): Color {
        val pixels = node.captureToImage().toPixelMap()
        return pixels[px(dp = ControlDimens.BORDER) / 2, pixels.height / 2]
    }

    /** Inside the top padding, half-way across: only the fill shows there. */
    private fun DesktopComposeUiTest.fillOf(node: SemanticsNodeInteraction): Color {
        val pixels: PixelMap = node.captureToImage().toPixelMap()
        return pixels[pixels.width / 2, px(dp = ControlDimens.CONTROL_PADDING_V) / 2]
    }

    private fun DesktopComposeUiTest.px(dp: Dp): Int {
        return with(density) { dp.roundToPx() }.coerceAtLeast(minimumValue = 1)
    }

    private fun Color.isNear(other: Color): Boolean {
        return abs(red - other.red) <= COLOR_TOLERANCE &&
            abs(green - other.green) <= COLOR_TOLERANCE &&
            abs(blue - other.blue) <= COLOR_TOLERANCE
    }

    private fun runButtons(
        dark: Boolean,
        onIconClick: () -> Unit = {},
        assertions: DesktopComposeUiTest.() -> Unit,
    ) {
        val wasDark = ThemeController.isDark
        try {
            ThemeController.isDark = dark
            runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
                setContent {
                    AppTheme {
                        Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                            Buttons(onIconClick = onIconClick)
                        }
                    }
                }
                assertions()
            }
        } finally {
            ThemeController.isDark = wasDark
        }
    }

    @Suppress("FunctionNaming")
    @Composable
    private fun Buttons(onIconClick: () -> Unit) {
        Row(horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP)) {
            PrimaryButton(text = "Primary", onClick = {})
            SecondaryButton(text = "Secondary", onClick = {})
            TinyButton(text = "Link", onClick = {})
            TinyButton(text = "Switched on", onClick = {}, primary = true)
            TinyButton(text = ICON_NAME, onClick = onIconClick, icon = WorkbenchIcons.Close)
            PrimaryButton(text = "Disabled primary", onClick = {}, enabled = false)
            SecondaryButton(text = "Disabled secondary", onClick = {}, enabled = false)
        }
    }

    private companion object {
        const val WIDTH = 900
        const val HEIGHT = 120
        const val ICON_NAME = "Close inspector"
        const val HALF_DP = 0.5f
        const val COLOR_TOLERANCE = 0.02f
        const val TOOLTIP_WAIT_MILLIS = 1000L
    }
}
