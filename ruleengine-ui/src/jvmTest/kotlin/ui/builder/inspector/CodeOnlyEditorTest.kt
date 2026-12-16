package ui.builder.inspector

import androidx.compose.material.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import ruleengine.core.domain.dto.RuleBranch
import ruleengine.dsl.parser.Parser
import ui.AppTheme
import ui.builder.FormulaParser
import ui.builder.RuleAstToBuilderMapper
import ui.builder.code.CodeSupport
import ui.builder.code.LocalCodeSupport
import ui.builder.model.BuilderOperand
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.selection.SelectionStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A code-only part edited as code in Visual (OQ-8): the edit reaches the file as typed, and text that does
 * not read as one value is refused with its reason while the file keeps the old text.
 */
@OptIn(ExperimentalTestApi::class)
class CodeOnlyEditorTest {

    private val join = """joinByKey("week", buy: buys[tag in [["a"], "b"]].cost, back: backs.cost)[buy > back]"""
    private val edited = """joinByKey("week", buy: buys[tag in [["a"], "c"]].cost, back: backs.cost)[buy > back]"""

    private fun ruleWith(part: String): String {
        return $$"""
            rule "r" {
              when
                count($$part) > $ceiling
              then
                flag "hit"
            }
        """.trimIndent()
    }

    private class Rendered(val state: BuilderEditorState, val written: () -> String?, val opened: () -> Int)

    private fun ComposeUiTest.render(
        rule: String = ruleWith(part = join),
        steps: List<SelectionStep> = listOf(SelectionStep.Left, SelectionStep.Argument(index = 0)),
        anchor: (BuilderEditorState) -> InspectorAnchor = { state ->
            InspectorAnchor.Condition(conditionId = state.conditionNodes.single().id)
        },
    ): Rendered {
        val ast = Parser(input = rule).parseRules().single()
        val state = BuilderEditorState.fromBuilderRule(rule = RuleAstToBuilderMapper.map(rule = ast))
        var written: String? = null
        var opened = 0
        val support = CodeSupport(
            highlight = { text -> AnnotatedString(text = text) },
            readOperand = FormulaParser::readOperand,
            readConditionValue = FormulaParser::readConditionValue,
            readActionArgument = FormulaParser::readActionArgument,
            ruleBlock = { null },
            openCode = { opened++ },
        )
        setContent {
            CompositionLocalProvider(LocalCodeSupport provides support) {
                AppTheme {
                    Surface {
                        BuilderInspector(
                            state = state,
                            anchor = anchor(state),
                            steps = steps,
                            fields = BuilderCatalog.of(fields = emptyList()),
                            actions = emptyList(),
                            onSelect = {},
                            onSelectNode = {},
                            onDslChange = { dsl -> written = dsl },
                            onMessage = {},
                        )
                    }
                }
            }
        }
        return Rendered(state = state, written = { written }, opened = { opened })
    }

    private fun codeOnlyPart(state: BuilderEditorState): BuilderOperand {
        val row = assertIs<MutableConditionNode.ComparisonLeaf>(value = state.conditionNodes.single())
        return assertIs<BuilderOperand.Call>(value = row.inner.left).args.single()
    }

    @Test
    fun `an edited code-only part is written to the file as typed`() = runDesktopComposeUiTest {
        val rendered = render()

        onNode(matcher = hasSetTextAction() and hasText(text = join)).performTextReplacement(text = edited)
        onNodeWithText(text = "Apply").performClick()
        waitForIdle()

        val written = rendered.written().orEmpty()
        assertEquals(
            expected = Parser(input = ruleWith(part = edited)).parseRules().single(),
            actual = Parser(input = written).parseRules().single(),
        )
        assertTrue(actual = written.contains(other = "count($edited) > \$ceiling"), message = written)
    }

    @Test
    fun `text that does not read is refused with the reason and the old text stays`() = runDesktopComposeUiTest {
        val rendered = render()

        onNode(matcher = hasSetTextAction() and hasText(text = join)).performTextReplacement(text = "buys[")
        onNodeWithText(text = "Apply").performClick()
        waitForIdle()

        onNodeWithText(text = "Not applied: Cannot read that", substring = true).assertExists()
        assertNull(actual = rendered.written())
        assertEquals(expected = join, actual = assertIs<BuilderOperand.Raw>(value = codeOnlyPart(rendered.state)).dsl)
    }

    @Test
    fun `Show in Code opens the Code tab`() = runDesktopComposeUiTest {
        val rendered = render()

        onNodeWithText(text = SHOW_IN_CODE).performClick()

        assertEquals(expected = 1, actual = rendered.opened())
    }

    /** `optional` is legal only on a keyed-sum source, so such a source reads back in that position. */
    @Test
    fun `an optional keyed-sum source is edited as code and stays optional`() = runDesktopComposeUiTest {
        val source = """optional backs[grade in [["a"], "b"]].cost"""
        val changed = """optional backs[grade in [["a"], "c"]].cost"""
        val rule = { part: String ->
            """
                rule "r" {
                  when
                    min(sumByKey("week", buys.cost, $part)) > 0
                  then
                    flag "hit"
                }
            """.trimIndent()
        }
        val rendered = render(
            rule = rule(source),
            steps = listOf(SelectionStep.Left, SelectionStep.Argument(index = 0), SelectionStep.Argument(index = 2)),
        )

        onNodeWithText(text = "Apply").performClick()
        waitForIdle()
        assertNull(actual = rendered.written(), message = "unchanged text is a no-op")

        onNode(matcher = hasSetTextAction() and hasText(text = source)).performTextReplacement(text = changed)
        onNodeWithText(text = "Apply").performClick()
        waitForIdle()

        assertEquals(
            expected = Parser(input = rule(changed)).parseRules().single(),
            actual = Parser(input = rendered.written().orEmpty()).parseRules().single(),
        )
    }

    @Test
    fun `optional is refused on a part that is not a keyed-sum source`() = runDesktopComposeUiTest {
        val rendered = render()

        onNode(matcher = hasSetTextAction() and hasText(text = join)).performTextReplacement(text = "optional $join")
        onNodeWithText(text = "Apply").performClick()
        waitForIdle()

        onNodeWithText(text = "Not applied: Only a keyed-sum source can be optional.").assertExists()
        assertNull(actual = rendered.written())
    }

    /** A plain row's list it cannot hold, and a list action argument: both edited as code (Q-595). */
    @Test
    fun `a code-only list in a plain row is edited as code`() = runDesktopComposeUiTest {
        val rendered = render(
            rule = """
                rule "r" {
                  when
                    grade == [["a"], "b"]
                  then
                    flag "hit"
                }
            """.trimIndent(),
            steps = emptyList(),
        )

        onNodeWithText(text = "Apply").performClick()
        waitForIdle()
        assertNull(actual = rendered.written(), message = "unchanged text is a no-op")

        replaceAndApply(old = """[["a"], "b"]""", new = """[["a"], "c"]""")

        val written = rendered.written().orEmpty()
        assertTrue(actual = written.contains(other = """grade == [["a"], "c"]"""), message = written)
        assertEquals(expected = 1, actual = Parser(input = written).parseRules().size, message = written)
    }

    @Test
    fun `a list action argument is edited as code, and text that does not read is refused`() =
        runDesktopComposeUiTest {
            val rendered = render(
                rule = """
                    rule "r" {
                      when
                        grade == "a"
                      then
                        mark ["a", 1]
                    }
                """.trimIndent(),
                steps = emptyList(),
                anchor = { state ->
                    InspectorAnchor.Statement(branch = RuleBranch.THEN, statementId = state.actions.single().id)
                },
            )

            replaceAndApply(old = """["a", 1]""", new = """["a", 1""")
            onNodeWithText(text = "Not applied: Cannot read that", substring = true).assertExists()
            assertNull(actual = rendered.written())
            assertEquals(expected = """["a", 1]""", actual = rendered.state.actions.single().arguments.single())

            replaceAndApply(old = """["a", 1""", new = """["a", 2, true]""")

            val written = rendered.written().orEmpty()
            assertTrue(actual = written.contains(other = """mark ["a", 2, true]"""), message = written)
            assertEquals(expected = 1, actual = Parser(input = written).parseRules().size, message = written)
        }

    private fun ComposeUiTest.replaceAndApply(old: String, new: String) {
        onNode(matcher = hasSetTextAction() and hasText(text = old)).performTextReplacement(text = new)
        onNodeWithText(text = "Apply").performClick()
        waitForIdle()
    }
}
