package ui.builder.inspector

import androidx.compose.material.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import ruleengine.core.domain.dto.RuleBranch
import ruleengine.dsl.parser.Parser
import ui.AppTheme
import ui.builder.FormulaParser
import ui.builder.RuleAstToBuilderMapper
import ui.builder.code.CodeSupport
import ui.builder.code.LocalCodeSupport
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.CatalogActionInfo
import ui.builder.model.mutable.BuilderEditorState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** C-16 for a statement: "Remove statement" removes it, or refuses with the reason where `then` would be empty. */
@OptIn(ExperimentalTestApi::class)
class StatementEditorTest {

    private val note = CatalogActionInfo(name = "note", argType = "string")

    private fun ruleWith(then: String, otherwise: String? = null): String {
        val elseBlock = otherwise?.let { statement -> "\n  else\n    $statement" }.orEmpty()
        // Line by line: the else block spans lines, which a trimIndent would re-indent.
        return listOf("""rule "r" {""", "  when", """    grade == "a"""", "  then", "    $then$elseBlock", "}")
            .joinToString(separator = "\n")
    }

    private class Rendered(val written: () -> String?, val messages: List<String>)

    private fun ComposeUiTest.render(rule: String, branch: RuleBranch = RuleBranch.THEN): Rendered {
        val state = BuilderEditorState.fromBuilderRule(
            rule = RuleAstToBuilderMapper.map(rule = Parser(input = rule).parseRules().single()),
        )
        val statementId = state.actionsOf(branch = branch).single().id
        val anchor = InspectorAnchor.Statement(branch = branch, statementId = statementId)
        var written: String? = null
        val messages = mutableListOf<String>()
        val support = CodeSupport(
            highlight = { text -> AnnotatedString(text = text) },
            readOperand = FormulaParser::readOperand,
            readConditionValue = FormulaParser::readConditionValue,
            readActionArgument = FormulaParser::readActionArgument,
            ruleBlock = { null },
            openCode = {},
        )
        setContent {
            CompositionLocalProvider(LocalCodeSupport provides support) {
                AppTheme {
                    Surface {
                        BuilderInspector(
                            state = state,
                            anchor = anchor,
                            steps = emptyList(),
                            fields = BuilderCatalog.of(fields = emptyList()),
                            actions = listOf(note),
                            onSelect = {},
                            onSelectNode = {},
                            onDslChange = { dsl -> written = dsl },
                            onMessage = { message -> messages += message },
                        )
                    }
                }
            }
        }
        return Rendered(written = { written }, messages = messages)
    }

    @Test
    fun `removing the last then statement is refused with the reason`() = runDesktopComposeUiTest {
        val rendered = render(rule = ruleWith(then = "note \"a\""))

        onNodeWithText(text = "Remove statement").performClick()
        waitForIdle()

        assertEquals(expected = 1, actual = rendered.messages.size)
        assertNull(actual = rendered.written())
    }

    @Test
    fun `removing the only else statement drops the else block`() = runDesktopComposeUiTest {
        val rule = ruleWith(then = "note \"a\"", otherwise = "note \"b\"")
        val rendered = render(rule = rule, branch = RuleBranch.ELSE)

        onNodeWithText(text = "Remove statement").performClick()
        waitForIdle()

        val written = rendered.written().orEmpty()
        assertTrue(actual = !written.contains(other = "else"), message = written)
        assertEquals(expected = 1, actual = Parser(input = written).parseRules().single().actions.size)
    }

    @Test
    fun `removing the only not exists statement drops the not exists block`() = runDesktopComposeUiTest {
        val rule = """
            rule "r" {
              when
                grade == "a"
              then
                note "a"
              not_exists
                note "c"
            }
        """.trimIndent()
        val rendered = render(rule = rule, branch = RuleBranch.NOT_EXISTS)

        onNodeWithText(text = "Remove statement").performClick()
        waitForIdle()

        val written = rendered.written().orEmpty()
        assertTrue(actual = !written.contains(other = "not_exists"), message = written)
        assertEquals(expected = 1, actual = Parser(input = written).parseRules().single().actions.size)
    }
}
