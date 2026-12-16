package ui.builder.outline

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ruleengine.dsl.parser.Parser
import ui.AppTheme
import ui.builder.BuilderToRuleDsl
import ui.builder.RuleAstToBuilderMapper
import ui.builder.code.CodeSupport
import ui.builder.code.LocalCodeSupport
import ui.builder.model.BuilderRule
import ui.builder.model.mutable.BuilderEditorState
import ui.theme.LocalWindowSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * What the outline shows of text it cannot edit: a code-only part as a chip a screen reader explains (C-17),
 * and a locked rule as its whole block, read-only, with the way to Code (C-18, F2).
 */
@OptIn(ExperimentalTestApi::class)
class LockedRuleViewTest {

    private val block = """
        rule "locked" {
          when
            tally > 1
          then
            flag "hit"
        }
    """.trimIndent()

    private fun ComposeUiTest.render(state: BuilderEditorState, onOpenCode: () -> Unit = {}) {
        val support = CodeSupport(
            highlight = { text -> AnnotatedString(text = text) },
            readOperand = { Result.failure(exception = IllegalStateException("unused")) },
            readConditionValue = { _, _, _ -> Result.failure(exception = IllegalStateException("unused")) },
            readActionArgument = { _, _ -> Result.failure(exception = IllegalStateException("unused")) },
            ruleBlock = { ruleId -> block.takeIf { ruleId == "locked" } },
            openCode = onOpenCode,
        )
        setContent {
            CompositionLocalProvider(
                LocalWindowSize provides DpSize(width = 1_536.dp, height = 864.dp),
                LocalCodeSupport provides support,
            ) {
                AppTheme {
                    OutlineCanvas(
                        state = state,
                        catalogActions = emptyList(),
                        selectedNodeId = null,
                        selectedStatementId = null,
                        selectedSteps = null,
                        onSelectNode = { _, _ -> },
                        onSelectStatement = { _, _ -> },
                        onDslChange = {},
                        onMessage = {},
                    )
                }
            }
        }
    }

    @Test
    fun `a locked rule shows its whole block read-only and still generates nothing`() = runDesktopComposeUiTest {
        val state = BuilderEditorState.fromBuilderRule(
            rule = BuilderRule.Unsupported(
                id = "locked",
                reason = "Uses a clause the Builder does not know.",
                reads = emptyList(),
                writes = emptyList(),
                ownResolvedReads = emptyList(),
            ),
        )
        var opened = 0
        render(state = state, onOpenCode = { opened++ })

        onNodeWithText(text = "Read-only in Visual").assertExists()
        onNodeWithText(text = "Uses a clause the Builder does not know.").assertExists()
        onNodeWithText(text = block).assertExists()
        onNodeWithText(text = "Open Code").performClick()

        assertEquals(expected = 1, actual = opened)
        assertNull(actual = BuilderToRuleDsl.generate(state = state))
    }

    @Test
    fun `a code-only part tells a screen reader why it is code only`() = runDesktopComposeUiTest {
        val join = """joinByKey("week", buy: buys[tag in [["a"], "b"]].cost, back: backs.cost)[buy > back]"""
        val ast = Parser(input = """
            rule "r" {
              when
                count($join) > 1
              then
                flag "hit"
            }
        """.trimIndent())
            .parseRules()
            .single()
        render(state = BuilderEditorState.fromBuilderRule(rule = RuleAstToBuilderMapper.map(rule = ast)))

        onNodeWithContentDescription(
            label = "code only: Uses joinByKey with a nested list inside a filter, which the Builder cannot edit yet.",
        )
            .assertExists()
        onNodeWithText(text = "Code only").assertExists()
    }
}
