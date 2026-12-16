package ui.builder.components.row

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import ui.AppTheme
import ui.Bg
import ui.BgSurface
import ui.PrimaryBlue
import ui.TextPrimary
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** C-03 input: border-box size and the focus ring a browser shows on a clicked text input too. */
@OptIn(ExperimentalTestApi::class)
class PlainTextFieldTest {

    @Test
    fun `a field is its line plus the control padding and border, as in the border-box prototype`() {
        runField {
            val bounds = onNodeWithTag(testTag = FIELD).getBoundsInRoot()

            // A text field rounds its line up to a whole pixel: 19.24 dp becomes 20 at density 1.
            val line = ceil(x = WorkbenchType.input.fontSize.value * WorkbenchType.input.lineHeight.value)
            val expected = (ControlDimens.CONTROL_PADDING_V + ControlDimens.BORDER).value * 2 + line
            assertEquals(expected = expected, actual = (bounds.bottom - bounds.top).value, absoluteTolerance = HALF_DP)
        }
    }

    @Test
    fun `a click focuses the field and draws the primary ring inside its edge`() {
        runField {
            val field = onNodeWithTag(testTag = FIELD)
            assertTrue(actual = insideBorderOf(node = field).isNear(other = BgSurface), message = "ring before focus")

            val editable = hasSetTextAction() and hasAnyAncestor(matcher = hasTestTag(testTag = FIELD))
            onNode(matcher = editable).performClick()
            waitForIdle()

            val ring = insideBorderOf(node = field)
            assertTrue(actual = ring.isNear(other = PrimaryBlue), message = "expected the focus ring, was $ring")
        }
    }

    @Test
    fun `a read-only field keeps its text at full contrast, a disabled one fades`() {
        runField(scaled = true) {
            assertTrue(
                actual = onNodeWithTag(testTag = READ_ONLY).hasPixel(color = TextPrimary),
                message = "read-only text lost its full text colour",
            )
            assertTrue(
                actual = !onNodeWithTag(testTag = DISABLED).hasPixel(color = TextPrimary),
                message = "disabled text should fade to the disabled alpha",
            )
        }
    }

    private fun SemanticsNodeInteraction.hasPixel(color: Color): Boolean {
        val pixels = captureToImage().toPixelMap()
        return (0 until pixels.width).any { x ->
            (0 until pixels.height).any { y -> pixels[x, y].isNear(other = color) }
        }
    }

    /** Just inside the 1 dp border, half-way down: the fill at rest, the 2 dp ring while focused. */
    private fun DesktopComposeUiTest.insideBorderOf(node: SemanticsNodeInteraction): Color {
        val pixels = node.captureToImage().toPixelMap()
        val x = with(density) { ControlDimens.BORDER.roundToPx() }
        return pixels[x, pixels.height / 2]
    }

    private fun Color.isNear(other: Color): Boolean {
        return abs(red - other.red) <= COLOR_TOLERANCE &&
            abs(green - other.green) <= COLOR_TOLERANCE &&
            abs(blue - other.blue) <= COLOR_TOLERANCE
    }

    /** [scaled] renders at [DENSITY]: glyph stems then have pixels in the exact text colour, not only soft edges. */
    private fun runField(scaled: Boolean = false, assertions: DesktopComposeUiTest.() -> Unit) {
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                val density = if (scaled) Density(density = DENSITY) else LocalDensity.current
                CompositionLocalProvider(LocalDensity provides density) {
                    AppTheme {
                        Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                            Fields()
                        }
                    }
                }
            }
            assertions()
        }
    }

    @Suppress("FunctionNaming")
    @Composable
    private fun Fields() {
        val width = Modifier.width(width = ControlDimens.PAD * 10)
        Column {
            // Tagged on wrappers: a text field's own semantics bounds leave out its padding.
            Box(modifier = Modifier.testTag(tag = FIELD)) {
                PlainTextField(value = "", placeholder = "path", onValueChange = {}, modifier = width)
            }
            Box(modifier = Modifier.testTag(tag = READ_ONLY)) {
                PlainTextField(value = "HHHH", placeholder = "", onValueChange = {}, modifier = width, readOnly = true)
            }
            Box(modifier = Modifier.testTag(tag = DISABLED)) {
                PlainTextField(value = "HHHH", placeholder = "", onValueChange = {}, modifier = width, enabled = false)
            }
        }
    }

    private companion object {
        const val WIDTH = 900
        const val HEIGHT = 900
        const val FIELD = "field"
        const val READ_ONLY = "read-only"
        const val DISABLED = "disabled"
        const val DENSITY = 4f
        const val HALF_DP = 0.5f
        const val COLOR_TOLERANCE = 0.02f
    }
}
