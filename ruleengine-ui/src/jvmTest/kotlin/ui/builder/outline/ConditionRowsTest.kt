package ui.builder.outline

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ruleengine.dsl.parser.Parser
import ui.AppTheme
import ui.builder.RuleAstToBuilderMapper
import ui.builder.components.row.PICK_BOX_FILL
import ui.builder.components.row.pickBoxCheck
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.theme.LocalWindowSize
import ui.theme.ThemeController
import ui.workbench.model.InspectorItem
import ui.workbench.workspace.WorkspaceCrumbs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** C-13 rows on screen: the bare predicate, the row number the trail repeats, the join, and grouping by pick. */
@OptIn(ExperimentalTestApi::class)
class ConditionRowsTest {

    private val dsl = """
        rule "r" {
          when
            every(orders[paid == true])
             and (
                total > 1
                 or count(orders) > 2
            )
             and total < 9
             and total != 5
          then
            approve
        }
    """.trimIndent() + "\n"

    private class Rendered(val state: BuilderEditorState, val written: () -> String, val messages: List<String>)

    private fun ComposeUiTest.render(selected: (BuilderEditorState) -> String? = { null }): Rendered {
        val state = BuilderEditorState.fromBuilderRule(
            rule = RuleAstToBuilderMapper.map(rule = Parser(input = dsl).parseRules().single()),
        )
        val written = mutableStateOf(value = dsl)
        val messages = mutableListOf<String>()
        setContent {
            CompositionLocalProvider(LocalWindowSize provides DpSize(width = 1_536.dp, height = 864.dp)) {
                AppTheme {
                    OutlineCanvas(
                        state = remember { state },
                        catalogActions = emptyList(),
                        selectedNodeId = selected(state),
                        selectedStatementId = null,
                        selectedSteps = null,
                        onSelectNode = { _, _ -> },
                        onSelectStatement = { _, _ -> },
                        onDslChange = { text -> written.value = text },
                        onMessage = { message -> messages += message },
                    )
                }
            }
        }
        waitForIdle()
        return Rendered(state = state, written = { written.value }, messages = messages)
    }

    @Test
    fun `a bare predicate shows only its call, as it is written`() = runDesktopComposeUiTest {
        render()

        onNodeWithText(text = "every(").assertExists()
        onAllNodesWithText(text = "==").assertCountEquals(expectedSize = 0)
        onAllNodesWithText(text = "true").assertCountEquals(expectedSize = 0)
    }

    /** The row, its controls and the trail all say "2.1" for the first row inside the group. */
    @Test
    fun `a nested row carries the number the trail names`() = runDesktopComposeUiTest {
        val rendered = render()
        val nested = (rendered.state.conditionNodes[1] as MutableConditionNode.Group).nodes[0]

        val crumbs = WorkspaceCrumbs.of(
            fileName = "r.rule",
            ruleOrdinal = 1,
            state = rendered.state,
            item = InspectorItem.Condition(conditionId = nested.id),
        )

        assertEquals(expected = "Condition 2.1", actual = crumbs.last().label)
        onNodeWithText(text = "2.1").assertExists()
        onNodeWithContentDescription(label = "Select row 2.1 for grouping").assertExists()
        onNodeWithContentDescription(label = "Edit condition 2.1").assertExists()
    }

    @Test
    fun `the join button switches the join in the file`() = runDesktopComposeUiTest {
        val rendered = render()

        onAllNodesWithText(text = "AND")[1].performClick()
        waitForIdle()

        // `a and b or c and d` is written with the brackets the parser reads into it, as Visual shows it.
        val written = rendered.written()
        assertTrue(actual = written.contains("""
            |    )
            |     or (
            |        total < 9
            |
        """.trimMargin()), message = written)
    }

    @Test
    fun `picked rows next to each other are grouped, rows apart are refused with a reason`() =
        runDesktopComposeUiTest {
            val rendered = render()

            onNodeWithContentDescription(label = "Select row 1 for grouping").performClick()
            onNodeWithContentDescription(label = "Select row 3 for grouping").performClick()
            waitForIdle()
            onNodeWithContentDescription(label = "Select row 3 for grouping").assertIsOn()
            onNodeWithText(text = "Group 2 rows").performClick()
            waitForIdle()

            assertEquals(expected = dsl, actual = rendered.written())
            assertEquals(expected = 1, actual = rendered.messages.size)

            onNodeWithText(text = "Clear").performClick()
            onNodeWithContentDescription(label = "Select row 3 for grouping").performClick()
            onNodeWithContentDescription(label = "Select row 4 for grouping").performClick()
            waitForIdle()
            onNodeWithText(text = "Group 2 rows").performClick()
            waitForIdle()

            val grouped = rendered.written()
            assertTrue(actual = grouped.contains(other = "     and (\n        total < 9\n"), message = grouped)
            onNodeWithText(text = "+ Condition").assertExists()
        }

    /** A ticked box must read as ticked in both themes: tick against fill at least 3:1 (WCAG non-text contrast). */
    @Test
    fun `the tick on a picked row's box keeps 3 to 1 contrast in both themes`() {
        val wasDark = ThemeController.isDark
        try {
            listOf(false, true).forEach { dark ->
                ThemeController.isDark = dark
                val ratio = contrast(first = PICK_BOX_FILL, second = pickBoxCheck)
                assertTrue(actual = ratio >= MIN_NON_TEXT_CONTRAST, message = "dark=$dark: $ratio")
            }
        } finally {
            ThemeController.isDark = wasDark
        }
    }

    private fun contrast(first: Color, second: Color): Float {
        val (light, dark) = listOf(first.luminance(), second.luminance()).sortedDescending()
        return (light + LUMINANCE_OFFSET) / (dark + LUMINANCE_OFFSET)
    }

    private companion object {
        const val MIN_NON_TEXT_CONTRAST = 3f
        const val LUMINANCE_OFFSET = 0.05f
    }
}
