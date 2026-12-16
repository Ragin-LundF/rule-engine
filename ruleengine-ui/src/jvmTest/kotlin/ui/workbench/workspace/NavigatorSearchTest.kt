package ui.workbench.workspace

import androidx.compose.material.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ui.AppTheme
import ui.Bg
import ui.builder.model.BuilderRule
import ui.theme.LocalWindowSize
import ui.workbench.model.catalog.CatalogRule
import ui.workbench.model.catalog.RuleTreeFile
import ui.workbench.model.mode.AppArea
import ui.workbench.workspace.filter.NavigatorFilter.NO_MATCH
import kotlin.test.Test
import kotlin.test.assertEquals

/** C-07 states: search only filters, and what it hides is said, not silently dropped. */
@OptIn(ExperimentalTestApi::class)
class NavigatorSearchTest {

    @Test
    fun `search opens folded files, and the search field states what it shows`() {
        runNavigator(selectedRuleId = "order-total") {
            onNodeWithText(text = "totals.rule").performClick()
            onAllNodesWithText(text = "refund-window").assertCountEquals(expectedSize = 0)

            val search = onNodeWithContentDescription(label = "Find a rule", substring = true)
            search.performTextInput(text = "refund")
            onNodeWithText(text = "refund-window").assertExists()
            onNodeWithText(text = "02").assertExists()
            search.assert(matcher = hasContentDescription(value = "Find a rule, 1 rule shown"))

            search.performTextReplacement(text = "\$nothingSetsThis")
            onNodeWithText(text = NO_MATCH).assertExists()
            search.assert(matcher = hasContentDescription(value = "Find a rule, $NO_MATCH"))
        }
    }

    @Test
    fun `a selected rule the search hides is named, and Clear search brings it back selected`() {
        runNavigator(selectedRuleId = "large-order") {
            onNodeWithContentDescription(label = "Find a rule").performTextInput(text = "refund")
            onNodeWithText(text = "Selected rule 03 · large-order is hidden by the filter").assertExists()

            onNodeWithText(text = "Clear search").performClick()
            onAllNodesWithText(text = "Selected rule", substring = true).assertCountEquals(expectedSize = 0)
            onNodeWithContentDescription(label = "Find a rule", substring = true).assertIsFocused()
            onNode(matcher = hasText(text = "large-order") and isSelectedNode).assertIsSelected()
            onNodeWithContentDescription(label = "reads \$orderTotal, reads \$bonusRate, nothing earlier sets it")
                .assertExists()
        }
    }

    @Test
    fun `a file header names its full path, rule count and fold state`() {
        runNavigator(selectedRuleId = null) {
            onNodeWithContentDescription(label = "rules/limits.rule, 1 rule, expanded").assertExists()
            onNodeWithContentDescription(label = "rules/totals.rule, 2 rules, expanded").performClick()
            onNodeWithContentDescription(label = "rules/totals.rule, 2 rules, collapsed").assertExists()
        }
    }

    @Test
    fun `Edit file order opens the manifest`() {
        val areas = mutableListOf<AppArea>()
        runNavigator(selectedRuleId = null, onShowArea = { area -> areas += area }) {
            onNodeWithText(text = "Edit file order →").performClick()
        }
        assertEquals(expected = listOf(AppArea.MANIFEST), actual = areas)
    }

    private val isSelectedNode = SemanticsMatcher.expectValue(key = SemanticsProperties.Selected, expectedValue = true)

    private fun runNavigator(
        selectedRuleId: String?,
        onShowArea: (AppArea) -> Unit = {},
        block: DesktopComposeUiTest.() -> Unit,
    ) {
        val files = listOf(
            RuleTreeFile(
                relativePath = "rules/totals.rule",
                rules = listOf(CatalogRule(id = "order-total"), CatalogRule(id = "refund-window")),
            ),
            RuleTreeFile(relativePath = "rules/limits.rule", rules = listOf(CatalogRule(id = "large-order"))),
        )
        val rules = listOf(
            rule(id = "order-total", writes = listOf("orderTotal")),
            rule(id = "refund-window"),
            rule(id = "large-order", reads = listOf("orderTotal", "bonusRate")),
        )
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                CompositionLocalProvider(LocalWindowSize provides DpSize(width = WIDTH.dp, height = HEIGHT.dp)) {
                    AppTheme {
                        Surface(color = Bg) {
                            RuleNavigator(
                                files = files,
                                rules = rules,
                                selectedRuleId = selectedRuleId,
                                onRuleSelected = { _, _ -> },
                                onAddRule = {},
                                onCollapse = {},
                                onShowArea = onShowArea,
                            )
                        }
                    }
                }
            }
            block()
        }
    }

    private fun rule(id: String, reads: List<String> = emptyList(), writes: List<String> = emptyList()): BuilderRule {
        return BuilderRule.Supported(
            id = id,
            conditionNodes = emptyList(),
            actions = emptyList(),
            reads = reads,
            writes = writes,
        )
    }

    private companion object {
        const val WIDTH = 1_536
        const val HEIGHT = 864
    }
}
