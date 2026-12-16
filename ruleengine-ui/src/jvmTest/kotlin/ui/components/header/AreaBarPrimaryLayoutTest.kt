package ui.components.header

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ui.AppTheme
import ui.Bg
import ui.components.ModeTabs
import ui.components.header.model.ActionEmphasis
import ui.components.header.model.BarDensity
import ui.components.header.model.BindingSpec
import ui.components.header.model.HeaderAction
import ui.theme.LocalWindowSize
import ui.theme.dimens.CanvasDimens
import ui.workbench.model.mode.SchemaMode
import ui.workbench.model.mode.displayName
import ui.workbench.model.mode.icon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The two-tab area bars with their primary action last (`+ Field`, `+ Action`, `+ Entry`): at the narrow end of
 * each label band the file name gives way, and the primary stays whole, after `•••`, inside the panel.
 */
@OptIn(ExperimentalTestApi::class)
class AreaBarPrimaryLayoutTest {

    @Test
    fun `at the compact threshold every primary action stays whole`() {
        PRIMARY_LABELS.forEach { label ->
            assertPrimaryWhole(label = label, panelWidth = CanvasDimens.AREA_BAR_COMPACT_MIN_WIDTH)
        }
    }

    @Test
    fun `in the minimal band every primary action stays whole`() {
        PRIMARY_LABELS.forEach { label ->
            assertPrimaryWhole(label = label, panelWidth = CanvasDimens.AREA_BAR_COMPACT_MIN_WIDTH - 1.dp)
        }
    }

    private fun assertPrimaryWhole(label: String, panelWidth: Dp) {
        runDesktopComposeUiTest(width = WINDOW.width.value.toInt(), height = HEIGHT) {
            setContent {
                CompositionLocalProvider(LocalWindowSize provides WINDOW) {
                    AppTheme {
                        Surface(color = Bg) {
                            Column {
                                // The bar under test, then the same bar at full width as the reference size.
                                AreaBar(primaryLabel = label, panelWidth = panelWidth)
                                AreaBar(primaryLabel = label, panelWidth = CanvasDimens.AREA_BAR_FULL_MIN_WIDTH)
                            }
                        }
                    }
                }
            }

            val primary = bounds(description = label)
            val natural = bounds(description = label, index = 1)
            val more = bounds(description = "More actions, opens menu")
            val lastTab = bounds(description = "Code")

            assertEquals(
                expected = natural.width,
                actual = primary.width,
                absoluteTolerance = 0.5f,
                message = "$label is squeezed at $panelWidth",
            )
            assertTrue(actual = primary.right <= panelWidth.value, message = "$label is cut at $panelWidth")
            assertTrue(actual = more.right <= primary.left, message = "••• runs into $label at $panelWidth")
            assertTrue(actual = lastTab.right <= more.left, message = "the tabs run into ••• at $panelWidth")
        }
    }

    private fun DesktopComposeUiTest.bounds(description: String, index: Int = 0): Rect {
        return onAllNodesWithContentDescription(label = description, useUnmergedTree = true)[index]
            .fetchSemanticsNode().boundsInRoot
    }

    @Suppress("FunctionNaming")
    @Composable
    private fun AreaBar(primaryLabel: String, panelWidth: Dp) {
        Box(modifier = Modifier.width(width = panelWidth)) {
            AreaHeader(
                title = "Manifest",
                binding = BindingSpec(path = LONG_PATH),
                tabs = { density ->
                    ModeTabs(
                        modes = SchemaMode.entries,
                        current = SchemaMode.VISUAL,
                        label = { mode -> mode.displayName },
                        onSelect = {},
                        icon = { mode -> mode.icon },
                        showLabels = density != BarDensity.MINIMAL,
                    )
                },
                actions = listOf(
                    HeaderAction(id = "export", label = "Save As…", emphasis = ActionEmphasis.OVERFLOW),
                    HeaderAction(id = "add", label = primaryLabel, emphasis = ActionEmphasis.PRIMARY),
                ),
            )
        }
    }

    private companion object {
        /** The tight spacing of ≤ 1400 dp windows, where the bar has the least room per control. */
        val WINDOW = DpSize(width = 1_400.dp, height = 864.dp)
        const val HEIGHT = 160
        const val LONG_PATH = "schemas/underwriting-and-pricing-decision-fields.yaml"
        val PRIMARY_LABELS = listOf("+ Field", "+ Action", "+ Entry")
    }
}
