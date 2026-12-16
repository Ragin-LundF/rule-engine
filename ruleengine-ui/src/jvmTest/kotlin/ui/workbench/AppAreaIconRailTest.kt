package ui.workbench

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ui.AppTheme
import ui.Bg
import ui.theme.LocalWindowSize
import ui.theme.dimens.ResponsiveDimens
import ui.theme.dimens.ShellDimens
import ui.workbench.model.mode.AppArea
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AppAreaIconRailTest {

    @Test
    fun `the rail narrows at the compact breakpoint, inclusive`() {
        mapOf(
            ResponsiveDimens.COMPACT_MAX + ONE_DP to ShellDimens.RAIL_WIDTH,
            ResponsiveDimens.COMPACT_MAX to ShellDimens.RAIL_WIDTH_COMPACT,
        ).forEach { (windowWidth, railWidth) ->
            runRail(windowWidth = windowWidth) {
                val rail = onNodeWithTag(testTag = RAIL).getBoundsInRoot()
                assertEquals(expected = railWidth, actual = rail.right - rail.left, message = "window $windowWidth")
            }
        }
    }

    @Test
    fun `samples and settings sit at the bottom, the working areas at the top`() {
        runRail(windowWidth = ResponsiveDimens.COMPACT_MAX) {
            val rail = onNodeWithTag(testTag = RAIL).getBoundsInRoot()
            val manifest = boundsOf(label = "Manifest")
            val samples = boundsOf(label = "Samples")
            val settings = boundsOf(label = "Settings")

            assertEquals(
                expected = (rail.bottom - ShellDimens.RAIL_PADDING_V).value,
                actual = settings.bottom.value,
                absoluteTolerance = HALF_DP,
            )
            assertEquals(
                expected = (settings.top - ShellDimens.RAIL_GAP).value,
                actual = samples.bottom.value,
                absoluteTolerance = HALF_DP,
            )
            assertTrue(
                actual = samples.top - manifest.bottom > ShellDimens.RAIL_GAP,
                message = "no spacer above Samples",
            )
        }
    }

    @Test
    fun `the current area is marked selected for assistive tech`() {
        runRail(windowWidth = ResponsiveDimens.COMPACT_MAX) {
            onNodeWithText(text = "Rules").assertIsSelected()
            onNodeWithText(text = "Settings").assertIsNotSelected()
        }
    }

    @Test
    fun `clicking an area by its label reports it`() {
        var selected: AppArea? = null
        runRail(windowWidth = ResponsiveDimens.COMPACT_MAX, onAreaSelected = { area -> selected = area }) {
            onNodeWithText(text = "Settings").performClick()
            waitForIdle()
        }
        assertEquals(expected = AppArea.SETTINGS, actual = selected)
    }

    private fun DesktopComposeUiTest.boundsOf(label: String): DpRect {
        return onNodeWithText(text = label).getBoundsInRoot()
    }

    private fun runRail(
        windowWidth: Dp,
        onAreaSelected: (AppArea) -> Unit = {},
        assertions: DesktopComposeUiTest.() -> Unit,
    ) {
        runDesktopComposeUiTest(width = TEST_WIDTH, height = TEST_HEIGHT) {
            setContent {
                CompositionLocalProvider(LocalWindowSize provides DpSize(width = windowWidth, height = WINDOW_H)) {
                    AppTheme {
                        // A Box, not the Surface directly: a Surface passes its full size on as the minimum.
                        Box(modifier = Modifier.fillMaxSize().background(color = Bg)) {
                            AppAreaIconRail(
                                selectedArea = AppArea.RULES,
                                onAreaSelected = onAreaSelected,
                                modifier = Modifier.testTag(tag = RAIL),
                            )
                        }
                    }
                }
            }
            assertions()
        }
    }

    private companion object {
        const val RAIL = "rail"
        const val TEST_WIDTH = 200
        const val TEST_HEIGHT = 720
        const val HALF_DP = 0.5f
        val WINDOW_H = 720.dp
        val ONE_DP = 1.dp
    }
}
