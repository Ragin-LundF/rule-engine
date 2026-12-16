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
import ui.components.header.model.BindingMenuItem
import ui.components.header.model.BindingSpec
import ui.components.header.model.HeaderAction
import ui.components.icons.WorkbenchIcons
import ui.theme.LocalWindowSize
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.LongExpressionDimens
import ui.theme.dimens.ResponsiveDimens
import ui.workbench.model.mode.RuleMode
import ui.workbench.model.mode.displayName
import ui.workbench.model.mode.icon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The fullest area bar there is — `☰ Rules`, a long file name, five tabs, a sub-switch, `•••` and Validate —
 * at the narrowest panels of each label band. The file name must give way; nothing after it may be cut.
 */
@OptIn(ExperimentalTestApi::class)
class RulesAreaBarLayoutTest {

    @Test
    fun `at the compact threshold the file name truncates and every tab stays whole`() {
        assertNothingCut(panelWidth = CanvasDimens.RULES_BAR_COMPACT_MIN_WIDTH)
    }

    @Test
    fun `in the minimal band the file name truncates and every tab stays whole`() {
        assertNothingCut(panelWidth = CanvasDimens.RULES_BAR_COMPACT_MIN_WIDTH - 1.dp)
    }

    @Test
    fun `at the full threshold the labelled bar fits too`() {
        assertNothingCut(panelWidth = CanvasDimens.RULES_BAR_FULL_MIN_WIDTH)
    }

    @Test
    fun `the window the test runs at caps the chip at its smallest maximum`() {
        assertEquals(
            expected = LongExpressionDimens.PATH_FILE_MIN,
            actual = ResponsiveDimens.bindingChipMaxWidth(window = WINDOW),
        )
    }

    private fun assertNothingCut(panelWidth: Dp) {
        runDesktopComposeUiTest(width = WINDOW.width.value.toInt(), height = HEIGHT) {
            setContent { RulesBar(panelWidth = panelWidth) }

            val chip = bounds(description = "File: $LONG_PATH, opens file menu")
            // The bar's tab is the first match; the free-standing strip below the bar is the reference size.
            val lastTab = bounds(description = SUB_TABS.last())
            val natural = bounds(description = SUB_TABS.last(), index = 1)
            val more = bounds(description = "More actions, opens menu")
            val primary = bounds(description = "Validate entire entry")

            assertTrue(actual = chip.width > 0f, message = "the chip vanished at $panelWidth")
            assertTrue(actual = chip.right <= lastTab.left, message = "the chip overlaps the tabs at $panelWidth")
            assertEquals(
                expected = natural.width,
                actual = lastTab.width,
                absoluteTolerance = 0.5f,
                message = "the last tab is clipped at $panelWidth",
            )
            assertTrue(
                actual = lastTab.right <= more.left,
                message = "the last tab (${lastTab.right}) runs into ••• (${more.left}) at $panelWidth",
            )
            assertTrue(actual = primary.right <= panelWidth.value, message = "Validate is cut at $panelWidth")
        }
    }

    private fun DesktopComposeUiTest.bounds(description: String, index: Int = 0): Rect {
        return onAllNodesWithContentDescription(label = description, useUnmergedTree = true)[index]
            .fetchSemanticsNode().boundsInRoot
    }

    @Suppress("FunctionNaming")
    @Composable
    private fun RulesBar(panelWidth: Dp) {
        CompositionLocalProvider(LocalWindowSize provides WINDOW) {
            AppTheme {
                Surface(color = Bg) {
                    Column {
                        Box(modifier = Modifier.width(width = panelWidth)) {
                            AreaHeader(
                                title = "Rules",
                                binding = BindingSpec(path = LONG_PATH, items = MENU),
                                onShowNavigator = {},
                                tabs = { density ->
                                    ModeTabs(
                                        modes = RULE_TABS,
                                        current = RuleMode.BUILDER,
                                        label = { mode -> mode.displayName },
                                        onSelect = {},
                                        icon = { mode -> mode.icon },
                                        showIcons = density == BarDensity.FULL,
                                        showLabels = density != BarDensity.MINIMAL,
                                    )
                                },
                                subTabs = { _ -> SubTabs() },
                                actions = ACTIONS,
                                fullWidth = CanvasDimens.RULES_BAR_FULL_MIN_WIDTH,
                                compactWidth = CanvasDimens.RULES_BAR_COMPACT_MIN_WIDTH,
                            )
                        }
                        SubTabs()
                    }
                }
            }
        }
    }

    @Suppress("FunctionNaming")
    @Composable
    private fun SubTabs() {
        ModeTabs(
            modes = SUB_TABS,
            current = SUB_TABS.first(),
            label = { tab -> tab },
            onSelect = {},
            subordinate = true,
        )
    }

    private companion object {
        /** ≤ 1406 dp keeps `bindingChipMaxWidth` at its 225 dp floor and the area bar in its tight spacing. */
        val WINDOW = DpSize(width = 1_400.dp, height = 864.dp)
        const val HEIGHT = 120
        const val LONG_PATH = "rules/underwriting-and-pricing-decisions.rule"
        val RULE_TABS = listOf(RuleMode.BUILDER, RuleMode.CODE, RuleMode.DIAGRAM, RuleMode.TEST, RuleMode.TABLE)
        val SUB_TABS = listOf("Outline", "Board")
        val MENU = listOf(BindingMenuItem(id = "a", label = "a.rule"))
        val ACTIONS = listOf(
            HeaderAction(id = "export", label = "Export overview", emphasis = ActionEmphasis.OVERFLOW),
            HeaderAction(
                id = "validate",
                label = "Validate",
                icon = WorkbenchIcons.Check,
                emphasis = ActionEmphasis.PRIMARY,
                tooltip = "Validate entire entry",
            ),
        )
    }
}
