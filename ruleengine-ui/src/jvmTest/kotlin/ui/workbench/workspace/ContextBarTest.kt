package ui.workbench.workspace

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ui.AppTheme
import ui.Bg
import ui.theme.LocalWindowSize
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ResponsiveDimens
import ui.workbench.model.InspectorItem
import ui.workbench.model.mode.RuleMode
import ui.workbench.model.workspace.Crumb
import kotlin.test.Test
import kotlin.test.assertEquals

/** C-10: the trail's crumbs select what they name, and its end offers what the mode needs next. */
@OptIn(ExperimentalTestApi::class)
class ContextBarTest {

    @Test
    fun `Visual ends in the Outline and Board switch, which reports and changes the canvas`() {
        val picked = mutableListOf<RuleMode>()
        runBar(ruleMode = RuleMode.BOARD, onRuleModeChange = { mode -> picked += mode }) {
            onNodeWithContentDescription(label = "Board").assertIsSelected()
            onNodeWithContentDescription(label = "Outline").assertIsNotSelected().performClick()

            assertEquals(expected = listOf(RuleMode.BUILDER), actual = picked)
            onAllNodesWithText(text = "Edit in Visual →").assertCountEquals(expectedSize = 0)
        }
    }

    @Test
    fun `Test points at the target below and offers no switch`() {
        runBar(ruleMode = RuleMode.TEST) {
            onNodeWithText(text = "Test target is set below").assertExists()
            onAllNodesWithContentDescription(label = "Board").assertCountEquals(expectedSize = 0)
            onAllNodesWithText(text = "Edit in Visual →").assertCountEquals(expectedSize = 0)
        }
    }

    @Test
    fun `Code, Diagram and Table end in a link back to Visual`() {
        listOf(RuleMode.CODE, RuleMode.DIAGRAM, RuleMode.TABLE).forEach { mode ->
            val picked = mutableListOf<RuleMode>()
            runBar(ruleMode = mode, onRuleModeChange = { next -> picked += next }) {
                onAllNodesWithContentDescription(label = "Board").assertCountEquals(expectedSize = 0)
                onNode(matcher = hasText(text = "Edit in Visual →") and isButton).performClick()

                assertEquals(expected = listOf(RuleMode.BUILDER), actual = picked, message = "from $mode")
            }
        }
    }

    @Test
    fun `every crumb before the last is a button that selects its target`() {
        val selected = mutableListOf<InspectorItem>()
        runBar(ruleMode = RuleMode.BUILDER, onCrumb = { item -> selected += item }) {
            onNode(matcher = hasText(text = RULE_LABEL) and isButton).performClick()
            onNode(matcher = hasText(text = ROW_LABEL) and isButton).performClick()

            assertEquals(expected = listOf(RULE, ROW), actual = selected)
            onAllNodes(matcher = hasText(text = PART_LABEL, substring = true) and isButton)
                .assertCountEquals(expectedSize = 0)
        }
    }

    @Test
    fun `the Esc hint shows only where Esc goes up`() {
        runBar(ruleMode = RuleMode.BUILDER) {
            onNodeWithText(text = "$PART_LABEL · Esc to go up").assertExists()
        }
        runBar(ruleMode = RuleMode.CODE) {
            onNodeWithText(text = PART_LABEL).assertExists()
        }
        runBar(ruleMode = RuleMode.BUILDER, canGoUp = false) {
            onNodeWithText(text = PART_LABEL).assertExists()
        }
    }

    @Test
    fun `the trail is one 34 dp line in every mode, rule-only or deep`() {
        val ruleOnly = listOf(Crumb(label = RULE_LABEL, target = RULE))
        listOf(RuleMode.BUILDER, RuleMode.TEST, RuleMode.CODE).forEach { mode ->
            listOf(CRUMBS, ruleOnly).forEach { crumbs ->
                runBar(ruleMode = mode, crumbs = crumbs) {
                    val bar = onNodeWithTag(testTag = BAR_TAG).getBoundsInRoot()
                    val expected = CanvasDimens.TRAIL_BUTTON_MIN_HEIGHT + CanvasDimens.TRAIL_PADDING_V * 2
                    assertEquals(
                        expected = expected.value,
                        actual = (bar.bottom - bar.top).value,
                        absoluteTolerance = HALF_DP,
                        message = "$mode with ${crumbs.size} crumbs",
                    )
                }
            }
        }
    }

    @Test
    fun `the rule is a link even when it is the last crumb`() {
        val selected = mutableListOf<InspectorItem>()
        val ruleOnly = listOf(Crumb(label = RULE_LABEL, target = RULE))
        runBar(ruleMode = RuleMode.TEST, crumbs = ruleOnly, onCrumb = { item -> selected += item }) {
            onNode(matcher = hasText(text = RULE_LABEL) and isButton).performClick()

            assertEquals(expected = listOf<InspectorItem>(RULE), actual = selected)
        }
    }

    @Test
    fun `the file named with all files is plain text and never carries the Esc hint`() {
        val withFile = listOf(Crumb(label = "orders.rule", target = null)) + CRUMBS
        runBar(ruleMode = RuleMode.BUILDER, crumbs = withFile) {
            onNodeWithText(text = "orders.rule").assertExists()
            onAllNodes(matcher = hasText(text = "orders.rule", substring = true) and isButton)
                .assertCountEquals(expectedSize = 0)
            onAllNodesWithText(text = "Esc to go up", substring = true).assertCountEquals(expectedSize = 1)
        }
    }

    @Test
    fun `the separators are drawn, not read`() {
        runBar(ruleMode = RuleMode.BUILDER) {
            onAllNodesWithText(text = "›").assertCountEquals(expectedSize = 0)
            onAllNodesWithText(text = "›", useUnmergedTree = true).assertCountEquals(expectedSize = 0)
        }
    }

    @Test
    fun `the inline padding narrows at 1350 and not above`() {
        val cases = mapOf(
            ResponsiveDimens.COMPACT_MAX to CanvasDimens.BAR_PADDING_H_COMPACT,
            ResponsiveDimens.COMPACT_MAX + ONE_DP to CanvasDimens.TRAIL_PADDING_H,
        )
        cases.forEach { (width, padding) ->
            runBar(ruleMode = RuleMode.CODE, window = DpSize(width = width, height = WINDOW.height)) {
                val bar = onNodeWithTag(testTag = BAR_TAG).getBoundsInRoot()
                val first = onNode(matcher = hasText(text = RULE_LABEL) and isButton).getBoundsInRoot()
                assertEquals(
                    expected = padding.value,
                    actual = (first.left - bar.left).value,
                    absoluteTolerance = HALF_DP,
                    message = "window $width",
                )
            }
        }
    }

    private fun runBar(
        ruleMode: RuleMode,
        crumbs: List<Crumb> = CRUMBS,
        window: DpSize = WINDOW,
        canGoUp: Boolean = true,
        onCrumb: (InspectorItem) -> Unit = {},
        onRuleModeChange: (RuleMode) -> Unit = {},
        assertions: DesktopComposeUiTest.() -> Unit,
    ) {
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                CompositionLocalProvider(LocalWindowSize provides window) {
                    AppTheme {
                        // A Surface hands its size on as min constraints; the Column lets the bar take its own height.
                        Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                            Column {
                                ContextBar(
                                    crumbs = crumbs,
                                    canGoUp = canGoUp,
                                    ruleMode = ruleMode,
                                    onCrumb = onCrumb,
                                    onRuleModeChange = onRuleModeChange,
                                    modifier = Modifier.testTag(tag = BAR_TAG),
                                )
                            }
                        }
                    }
                }
            }
            assertions()
        }
    }

    private companion object {
        const val WIDTH = 900
        const val HEIGHT = 120
        val WINDOW = DpSize(width = 1920.dp, height = 1080.dp)
        const val RULE_LABEL = "Rule 2 · late-fee"
        const val ROW_LABEL = "Condition 1"
        const val PART_LABEL = "Left value"
        const val BAR_TAG = "trail"
        const val HALF_DP = 0.5f
        val ONE_DP = 1.dp
        val RULE = InspectorItem.Rule(id = "late-fee")
        val ROW = InspectorItem.Condition(conditionId = "c1")
        val CRUMBS = listOf(
            Crumb(label = RULE_LABEL, target = RULE),
            Crumb(label = ROW_LABEL, target = ROW),
            Crumb(label = PART_LABEL, target = ROW.copy(steps = emptyList())),
        )
        val isButton = SemanticsMatcher.expectValue(key = SemanticsProperties.Role, expectedValue = Role.Button)
    }
}
