package ui.builder.board

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ruleengine.dsl.parser.Parser
import ui.AppTheme
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.mutable.BuilderEditorState
import ui.theme.LocalWindowSize
import kotlin.test.Test

/** The board draws the outline's C-14 group rail and header. */
@OptIn(ExperimentalTestApi::class)
class BoardGroupRailTest {

    private val dsl = """
        rule "r" {
          when
            score > 1
             and not (
                score > 4
                 or level > 5
            )
          then
            approve
        }
    """.trimIndent() + "\n"

    @Test
    fun `a board group shows its meaning and its number`() = runDesktopComposeUiTest {
        val state = BuilderEditorState.fromBuilderRule(
            rule = RuleAstToBuilderMapper.map(rule = Parser(input = dsl).parseRules().single()),
        )
        setContent {
            CompositionLocalProvider(LocalWindowSize provides DpSize(width = 1_536.dp, height = 864.dp)) {
                AppTheme {
                    BoardCanvas(
                        state = remember { state },
                        catalogActions = emptyList(),
                        files = emptyList(),
                        rules = emptyList(),
                        selectedNodeId = null,
                        selectedStatementId = null,
                        onSelectNode = { },
                        onSelectStatement = { _, _ -> },
                        onSelectRule = { _, _ -> },
                        onDslChange = { },
                        onMessage = { },
                    )
                }
            }
        }
        waitForIdle()

        onNodeWithText(text = "NOT · Any of these").assertExists()
        onNodeWithText(text = "Group 2").assertExists()
        onNodeWithText(text = "AND").assertExists()
    }
}
