package ui.components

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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import ui.AccentGreen
import ui.AccentGreenSoft
import ui.AccentOrange
import ui.AccentOrangeSoft
import ui.AccentRed
import ui.AccentRedSoft
import ui.AppTheme
import ui.Bg
import ui.BgSurface
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.TextSecondary
import ui.components.header.model.BadgeTone
import ui.theme.ThemeController
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** C-02: tags in the tone pairs of design-tokens §2.4, and the uppercase cap. */
@OptIn(ExperimentalTestApi::class)
class ChipsTest {

    @Test
    fun `every tone shows its label in the tone's text colour on the tone's background, in both themes`() {
        listOf(false, true).forEach { dark ->
            runChips(dark = dark, scaled = true) {
                BadgeTone.entries.forEach { tone ->
                    val (text, background) = expectedPair(tone = tone)
                    val pixels = onNodeWithTag(testTag = tone.name).captureToImage().toPixelMap()
                    val theme = if (dark) "dark" else "light"

                    val topPaddingMiddle = (ControlDimens.TAG_PADDING_V.value * DENSITY / 2).toInt()
                    val inTopPadding = pixels[pixels.width / 2, topPaddingMiddle]
                    assertTrue(
                        actual = inTopPadding.isNear(other = background),
                        message = "$tone background in $theme was $inTopPadding",
                    )
                    val hasTextColour = (0 until pixels.width).any { x ->
                        (0 until pixels.height).any { y -> pixels[x, y].isNear(other = text) }
                    }
                    assertTrue(actual = hasTextColour, message = "$tone text colour missing in $theme")
                }
            }
        }
    }

    @Test
    fun `a tag is its line plus the vertical padding, without a border`() {
        runChips(dark = false) {
            val height = onNodeWithTag(testTag = BadgeTone.INFO.name).getBoundsInRoot().run { bottom - top }

            val line = WorkbenchType.tag.fontSize.value * WorkbenchType.tag.lineHeight.value
            val expected = ControlDimens.TAG_PADDING_V.value * 2 + line
            assertEquals(expected = expected, actual = height.value, absoluteTolerance = HALF_DP)
        }
    }

    @Test
    fun `a tag inside a button takes the button's line height`() {
        runChips(dark = false) {
            val height = onNodeWithTag(testTag = IN_BUTTON).getBoundsInRoot().run { bottom - top }

            val line = WorkbenchType.tagInButton.fontSize.value * WorkbenchType.button.lineHeight.value
            val expected = ControlDimens.TAG_PADDING_V.value * 2 + line
            assertEquals(expected = expected, actual = height.value, absoluteTolerance = HALF_DP)
        }
    }

    @Test
    fun `a tag never wraps, even when its row is too narrow`() {
        runChips(dark = false) {
            val single = onNodeWithTag(testTag = BadgeTone.INFO.name).getBoundsInRoot().run { bottom - top }
            val squeezed = onNodeWithTag(testTag = LONG_LABEL).getBoundsInRoot().run { bottom - top }

            assertEquals(expected = single.value, actual = squeezed.value, absoluteTolerance = HALF_DP)
        }
    }

    @Test
    fun `a cap shows its text uppercase in the cap style and the secondary text colour`() {
        runChips(dark = false) {
            val layouts = mutableListOf<TextLayoutResult>()
            onNodeWithText(text = "EARLIER VARIABLES").fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val style = layouts.single().layoutInput.style

            assertEquals(expected = WorkbenchType.cap, actual = style.copy(color = Color.Unspecified))
            assertEquals(expected = TextSecondary, actual = style.color)
        }
    }

    private fun expectedPair(tone: BadgeTone): Pair<Color, Color> {
        return when (tone) {
            BadgeTone.INFO -> PrimaryBlue to PrimaryGlow
            BadgeTone.SUCCESS -> AccentGreen to AccentGreenSoft
            BadgeTone.NEUTRAL -> TextSecondary to Bg
            BadgeTone.WARNING -> AccentOrange to AccentOrangeSoft
            BadgeTone.ERROR -> AccentRed to AccentRedSoft
        }
    }

    private fun Color.isNear(other: Color): Boolean {
        return abs(red - other.red) <= COLOR_TOLERANCE &&
            abs(green - other.green) <= COLOR_TOLERANCE &&
            abs(blue - other.blue) <= COLOR_TOLERANCE
    }

    private fun runChips(dark: Boolean, scaled: Boolean = false, assertions: DesktopComposeUiTest.() -> Unit) {
        val wasDark = ThemeController.isDark
        try {
            ThemeController.isDark = dark
            runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
                setContent {
                    AppTheme {
                        Surface(modifier = Modifier.fillMaxSize(), color = BgSurface) {
                            Chips(scaled = scaled)
                        }
                    }
                }
                assertions()
            }
        } finally {
            ThemeController.isDark = wasDark
        }
    }

    /** [scaled] renders at [DENSITY]: glyph stems then have pixels in the exact text colour, not only soft edges. */
    @Suppress("FunctionNaming")
    @Composable
    private fun Chips(scaled: Boolean) {
        val density = if (scaled) Density(density = DENSITY) else LocalDensity.current
        CompositionLocalProvider(LocalDensity provides density) {
            Column {
                BadgeTone.entries.forEach { tone ->
                    StatusBadge(label = tone.name, tone = tone, modifier = Modifier.testTag(tag = tone.name))
                }
                InfoChip(
                    label = LONG_LABEL,
                    modifier = Modifier.testTag(tag = LONG_LABEL).width(width = ControlDimens.TAG_PADDING_H * 4),
                )
                StatusBadge(
                    label = "3",
                    tone = BadgeTone.WARNING,
                    inButton = true,
                    modifier = Modifier.testTag(tag = IN_BUTTON),
                )
                Cap(text = "Earlier variables")
            }
        }
    }

    private companion object {
        const val WIDTH = 900
        const val HEIGHT = 900
        const val DENSITY = 4f
        const val HALF_DP = 0.5f
        const val COLOR_TOLERANCE = 0.02f
        const val LONG_LABEL = "a label far wider than its row"
        const val IN_BUTTON = "in-button"
    }
}
