package ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ui.AppTheme
import ui.Bg
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.TextSecondary
import ui.theme.LocalWindowSize
import ui.theme.ThemeController
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ResponsiveDimens
import ui.workbench.model.mode.SchemaMode
import ui.workbench.model.mode.displayName
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The one mode switch, and the three things the areas need from it.
 *
 * Driven with [SchemaMode] rather than a fixture enum: the strip and the display names have to work
 * together, and a private test enum would prove only that the composable compiles.
 */
class ModeTabsTest {

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `a tab shows its icon beside its label`() {
        runTabs(icon = ::iconOf) {
            assertPresent(text = "⊞ ${SchemaMode.VISUAL.displayName}")
            assertPresent(text = "{ } ${SchemaMode.YAML.displayName}")
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `dropping the labels leaves the icons alone on the tab`() {
        runTabs(icon = ::iconOf, showLabels = false) {
            assertPresent(text = "⊞")
            assertPresent(text = "{ }")

            val labelled = onAllNodesWithText(text = "⊞ ${SchemaMode.VISUAL.displayName}")
            assertTrue(
                actual = labelled.fetchSemanticsNodes().isEmpty(),
                message = "the label should be gone, not merely narrower",
            )
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `a strip with no icons keeps its labels however narrow it is told to be`() {
        // Otherwise the caller that asks for icon-only tabs on a strip that has none gets a row of
        // blank, unlabelled click targets.
        runTabs(icon = null, showLabels = false) {
            assertPresent(text = SchemaMode.VISUAL.displayName)
            assertPresent(text = SchemaMode.YAML.displayName)
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `clicking a tab reports that mode`() {
        var selected: SchemaMode? = null

        runTabs(icon = ::iconOf, onSelect = { mode -> selected = mode }) {
            onNodeWithText(text = "{ } ${SchemaMode.YAML.displayName}").performClick()
            waitForIdle()
        }

        assertEquals(expected = SchemaMode.YAML, actual = selected)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `a subordinate strip is still a working switch`() {
        var selected: SchemaMode? = null

        runTabs(icon = null, subordinate = true, onSelect = { mode -> selected = mode }) {
            onNodeWithText(text = SchemaMode.YAML.displayName).performClick()
            waitForIdle()
        }

        assertEquals(expected = SchemaMode.YAML, actual = selected)
    }

    // Dark only: the light wash is within the colour tolerance of the light background (see ButtonsTest).
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `the selected tab is primary on the wash and reported selected, in either strip`() {
        listOf(false, true).forEach { subordinate ->
            runTabs(icon = null, subordinate = subordinate, dark = true) {
                val selected = onNodeWithContentDescription(label = SchemaMode.VISUAL.displayName)
                val other = onNodeWithContentDescription(label = SchemaMode.YAML.displayName)

                selected.assertIsSelected()
                other.assertIsNotSelected()
                assertTrue(actual = fillOf(node = selected).isNear(other = PrimaryGlow), message = "no wash")
                assertTrue(actual = fillOf(node = other).isNear(other = Bg), message = "no container, no fill")
                assertTrue(actual = selected.hasPixel(color = PrimaryBlue), message = "selected text colour")
                assertTrue(actual = other.hasPixel(color = TextSecondary), message = "resting text colour")
                assertTrue(actual = !other.hasPixel(color = PrimaryBlue), message = "only the selected tab is blue")
            }
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `a tab is its label plus the tab padding and the transparent border`() {
        runTabs(icon = null) {
            assertEquals(
                expected = ((CanvasDimens.TAB_PADDING_H + ControlDimens.BORDER) * 2).value,
                actual = horizontalInset(),
                absoluteTolerance = HALF_DP,
            )
            val tab = onNodeWithContentDescription(label = SchemaMode.YAML.displayName).getBoundsInRoot()
            val line = WorkbenchType.button.fontSize.value * WorkbenchType.button.lineHeight.value
            val height = (CanvasDimens.TAB_PADDING_V + ControlDimens.BORDER).value * 2 + line
            assertEquals(expected = height, actual = (tab.bottom - tab.top).value, absoluteTolerance = HALF_DP)
        }
    }

    // The area bar tightens first (≤ 1400), the trail's strip only at ≤ 1350; both limits are inclusive.
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `tab padding narrows at the window breakpoints`() {
        val cases = listOf(
            Triple(first = ResponsiveDimens.WIDE_MAX + ONE_DP, second = false, third = CanvasDimens.TAB_PADDING_H),
            Triple(first = ResponsiveDimens.WIDE_MAX, second = false, third = CanvasDimens.AREA_TAB_PADDING_H_WIDE),
            Triple(first = ResponsiveDimens.NARROW_MAX, second = false, third = CanvasDimens.AREA_TAB_PADDING_H_WIDE),
            Triple(first = ResponsiveDimens.WIDE_MAX, second = true, third = CanvasDimens.TRAIL_BUTTON_PADDING_H),
            Triple(first = ResponsiveDimens.COMPACT_MAX, second = true, third = CanvasDimens.TAB_PADDING_H_COMPACT),
        )
        cases.forEach { (windowWidth, subordinate, padding) ->
            runTabs(icon = null, subordinate = subordinate, window = DpSize(width = windowWidth, height = WINDOW_H)) {
                assertEquals(
                    expected = ((padding + ControlDimens.BORDER) * 2).value,
                    actual = horizontalInset(),
                    absoluteTolerance = HALF_DP,
                    message = "window $windowWidth, subordinate $subordinate",
                )
            }
        }
    }

    @OptIn(ExperimentalTestApi::class)
    private fun DesktopComposeUiTest.horizontalInset(): Float {
        val tab = onNodeWithContentDescription(label = SchemaMode.YAML.displayName).getBoundsInRoot()
        val label = onNodeWithText(text = SchemaMode.YAML.displayName, useUnmergedTree = true).getBoundsInRoot()
        return ((tab.right - tab.left) - (label.right - label.left)).value
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `a glyph-only tab shows its name as a tooltip`() {
        runTabs(icon = ::iconOf, showLabels = false) {
            onNodeWithContentDescription(label = SchemaMode.YAML.displayName)
                .performMouseInput { moveTo(position = center) }
            mainClock.advanceTimeBy(milliseconds = TOOLTIP_WAIT_MILLIS)
            waitForIdle()

            assertPresent(text = SchemaMode.YAML.displayName)
        }
    }

    @OptIn(ExperimentalTestApi::class)
    private fun DesktopComposeUiTest.fillOf(node: SemanticsNodeInteraction): Color {
        val pixels = node.captureToImage().toPixelMap()
        val padding = with(density) { CanvasDimens.TAB_PADDING_V.roundToPx() }
        return pixels[pixels.width / 2, padding / 2]
    }

    private fun SemanticsNodeInteraction.hasPixel(color: Color): Boolean {
        val pixels = captureToImage().toPixelMap()
        return (0 until pixels.width).any { x ->
            (0 until pixels.height).any { y -> pixels[x, y].isNear(other = color) }
        }
    }

    private fun Color.isNear(other: Color): Boolean {
        return abs(red - other.red) <= COLOR_TOLERANCE &&
            abs(green - other.green) <= COLOR_TOLERANCE &&
            abs(blue - other.blue) <= COLOR_TOLERANCE
    }

    @OptIn(ExperimentalTestApi::class)
    private fun DesktopComposeUiTest.assertPresent(text: String) {
        assertTrue(
            actual = onAllNodesWithText(text = text).fetchSemanticsNodes().isNotEmpty(),
            message = "expected \"$text\" on a tab",
        )
    }

    private fun iconOf(mode: SchemaMode): String {
        return when (mode) {
            SchemaMode.VISUAL -> "⊞"
            SchemaMode.YAML -> "{ }"
        }
    }

    @OptIn(ExperimentalTestApi::class)
    private fun runTabs(
        icon: ((SchemaMode) -> String)?,
        showLabels: Boolean = true,
        subordinate: Boolean = false,
        dark: Boolean = false,
        window: DpSize = WIDE_WINDOW,
        onSelect: (SchemaMode) -> Unit = {},
        assertions: DesktopComposeUiTest.() -> Unit,
    ) {
        val wasDark = ThemeController.isDark
        ThemeController.isDark = dark
        try {
            renderTabs(
                icon = icon,
                showLabels = showLabels,
                subordinate = subordinate,
                window = window,
                onSelect = onSelect,
                assertions = assertions,
            )
        } finally {
            ThemeController.isDark = wasDark
        }
    }

    @OptIn(ExperimentalTestApi::class)
    private fun renderTabs(
        icon: ((SchemaMode) -> String)?,
        showLabels: Boolean,
        subordinate: Boolean,
        window: DpSize,
        onSelect: (SchemaMode) -> Unit,
        assertions: DesktopComposeUiTest.() -> Unit,
    ) {
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                CompositionLocalProvider(LocalWindowSize provides window) {
                    AppTheme {
                        Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                            var current by remember { mutableStateOf(value = SchemaMode.VISUAL) }
                            ModeTabs(
                                modes = SchemaMode.entries,
                                current = current,
                                label = { mode -> mode.displayName },
                                onSelect = { mode ->
                                    current = mode
                                    onSelect(mode)
                                },
                                icon = icon,
                                showLabels = showLabels,
                                subordinate = subordinate,
                            )
                        }
                    }
                }
            }
            assertions()
        }
    }

    private companion object {
        const val WIDTH = 600
        const val HEIGHT = 120
        const val HALF_DP = 0.5f
        const val COLOR_TOLERANCE = 0.02f
        const val TOOLTIP_WAIT_MILLIS = 1000L
        val WIDE_WINDOW = DpSize(width = 1920.dp, height = 1080.dp)
        val WINDOW_H = 720.dp
        val ONE_DP = 1.dp
    }
}
