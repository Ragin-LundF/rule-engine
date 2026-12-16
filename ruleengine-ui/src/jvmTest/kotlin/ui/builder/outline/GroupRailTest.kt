package ui.builder.outline

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ruleengine.dsl.parser.Parser
import ui.AppTheme
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.theme.LocalWindowSize
import kotlin.test.Test
import kotlin.test.assertTrue

/** C-14 group headers: what each group means, its number, and its join on the rail header. */
@OptIn(ExperimentalTestApi::class)
class GroupRailTest {

    private val dsl = """
        rule "r" {
          when
            (
                score > 1
                 and level > 2
                 and score > 3
            )
             and not (
                score > 4
                 or level > 5
            )
             and (
                score > 6
                 and level > 7
            )
          then
            approve
        }
    """.trimIndent() + "\n"

    @Test
    fun `a mixed group shows its joins, uniform groups say any or all, NOT is a prefix`() = runDesktopComposeUiTest {
        val state = BuilderEditorState.fromBuilderRule(
            rule = RuleAstToBuilderMapper.map(rule = Parser(input = dsl).parseRules().single()),
        )
        // The parser nests `a and b or c` as `(a and b) or c`, so a mixed group is made in the model, as a join
        // switch inside a group does.
        (state.conditionNodes.first() as MutableConditionNode.Group).nodes[2].joinToPrevious = "or"
        val written = mutableStateOf(value = dsl)
        setContent {
            CompositionLocalProvider(LocalWindowSize provides DpSize(width = 1_536.dp, height = 864.dp)) {
                AppTheme {
                    OutlineCanvas(
                        state = remember { state },
                        catalogActions = emptyList(),
                        selectedNodeId = null,
                        selectedStatementId = null,
                        selectedSteps = null,
                        onSelectNode = { _, _ -> },
                        onSelectStatement = { _, _ -> },
                        onDslChange = { text -> written.value = text },
                        onMessage = { },
                    )
                }
            }
        }
        waitForIdle()

        onNodeWithText(text = "(1.1 AND 1.2) OR 1.3").assertExists()
        onAllNodesWithText(text = "Any of these").assertCountEquals(expectedSize = 0)
        onNodeWithText(text = "NOT · Any of these").assertExists()
        onNodeWithText(text = "All of these").assertExists()
        onNodeWithText(text = "Group 3").assertExists()
        onNodeWithText(text = "GROUP").assertExists()

        // The second group's own join: the AND on its header's line (the semantics tree is flat).
        val header = onNodeWithText(text = "NOT · Any of these").fetchSemanticsNode().boundsInRoot
        onAllNodesWithText(text = "AND").filterToOne(
            matcher = SemanticsMatcher(description = "on the second group's header line") { node ->
                node.boundsInRoot.center.y in header.top..header.bottom
            },
        ).performClick()
        waitForIdle()

        // The switch mixes `or` into an `and` list: the text gets the brackets the parser reads, as Visual shows.
        assertTrue(actual = written.value.contains(other = "     or (\n        not (\n"), message = written.value)
    }
}
