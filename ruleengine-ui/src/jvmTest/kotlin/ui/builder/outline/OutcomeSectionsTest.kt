package ui.builder.outline

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ruleengine.dsl.parser.Parser
import ui.AppTheme
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.catalog.CatalogActionInfo
import ui.builder.model.mutable.BuilderEditorState
import ui.theme.LocalWindowSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** C-15: every outcome is a section — an empty one offers its first statement — and the stop is removed by its icon. */
@OptIn(ExperimentalTestApi::class)
class OutcomeSectionsTest {

    private class Rendered(val written: () -> String, val messages: List<String>)

    private fun ComposeUiTest.render(
        then: String,
        rest: String = "",
        actions: List<CatalogActionInfo> = listOf(CatalogActionInfo(name = "flag", argType = "string")),
    ): Rendered {
        // Line by line: [rest] spans lines, which a trimIndent would re-indent.
        val dsl = listOf("""rule "r" {""", "  when", """    grade == "a"""", "  then", "    $then", "$rest}", "")
            .joinToString(separator = "\n")
        val state = BuilderEditorState.fromBuilderRule(
            rule = RuleAstToBuilderMapper.map(rule = Parser(input = dsl).parseRules().single()),
        )
        val written = mutableStateOf(value = dsl)
        val messages = mutableListOf<String>()
        setContent {
            CompositionLocalProvider(LocalWindowSize provides DpSize(width = 1_536.dp, height = 864.dp)) {
                AppTheme {
                    OutlineCanvas(
                        state = state,
                        catalogActions = actions,
                        selectedNodeId = null,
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
        return Rendered(written = { written.value }, messages = messages)
    }

    private fun ComposeUiTest.add(link: String, item: String) {
        onNodeWithText(text = link).performClick()
        waitForIdle()
        onNodeWithText(text = item).performClick()
        waitForIdle()
    }

    @Test
    fun `empty else and not exists sections say what their absence means and add their first statement`() =
        runDesktopComposeUiTest {
            val rendered = render(then = "flag \"hit\"")
            onNodeWithText(text = "Without Else", substring = true).assertExists()
            onNodeWithText(text = "missing data goes to Else", substring = true).assertExists()

            add(link = "+ Else", item = "Action")
            add(link = "+ Not exists", item = "Set variable")

            val written = rendered.written()
            assertTrue(
                actual = written.contains(other = """
                      else
                        flag ""
                      not_exists
                        set value1 = ""
                    }
                """.trimIndent()),
                message = written,
            )
            val rule = Parser(input = written).parseRules().single()
            assertEquals(expected = listOf("flag"), actual = rule.elseActions.map { action -> action.name })
            assertEquals(expected = 1, actual = rule.notExistsAssignments.size, message = written)
            onNodeWithText(text = "Without Else", substring = true).assertDoesNotExist()
        }

    @Test
    fun `the add link is named after its section`() = runDesktopComposeUiTest {
        render(then = "flag \"hit\"")

        listOf("Then", "Else", "Not exists").forEach { name ->
            onNodeWithContentDescription(label = "Add to $name, opens menu").assertExists()
        }
    }

    @Test
    fun `an action without an actions schema is refused and nothing is written`() = runDesktopComposeUiTest {
        val rendered = render(then = "flag \"hit\"", actions = emptyList())
        val before = rendered.written()

        add(link = "+ Else", item = "Action")

        val refusal = "Link an actions schema first: an action needs a name from it."
        assertEquals(expected = listOf(refusal), actual = rendered.messages)
        assertEquals(expected = before, actual = rendered.written())
    }

    @Test
    fun `removing the stop that is all of an else block drops the block`() = runDesktopComposeUiTest {
        val rendered = render(then = "flag \"hit\"", rest = "  else\n    stop\n")

        onNodeWithContentDescription(label = "Remove stop").performClick()
        waitForIdle()

        assertTrue(actual = !rendered.written().contains(other = "else"), message = rendered.written())
        val written = rendered.written()
        assertEquals(expected = 1, actual = Parser(input = written).parseRules().size, message = written)
    }

    @Test
    fun `removing the stop that is all of a not exists block drops the block`() = runDesktopComposeUiTest {
        val rendered = render(then = "flag \"hit\"", rest = "  not_exists\n    stop\n")

        onNodeWithContentDescription(label = "Remove stop").performClick()
        waitForIdle()

        assertTrue(actual = !rendered.written().contains(other = "not_exists"), message = rendered.written())
        val written = rendered.written()
        assertEquals(expected = 1, actual = Parser(input = written).parseRules().size, message = written)
    }

    @Test
    fun `a stop is added from the menu and removed by its icon`() = runDesktopComposeUiTest {
        val rendered = render(then = "flag \"hit\"")

        add(link = "+ Add", item = "Stop")
        onNodeWithText(text = "Later rules will be skipped.").assertExists()
        val stopped = Parser(input = rendered.written()).parseRules().single().stopOnThen
        assertTrue(actual = stopped, message = rendered.written())

        onNodeWithContentDescription(label = "Remove stop").performClick()
        waitForIdle()

        assertTrue(actual = !rendered.written().contains(other = "stop"), message = rendered.written())
    }

    @Test
    fun `the stop of a then that holds nothing else is not removed, and says why`() = runDesktopComposeUiTest {
        val rendered = render(then = "stop")

        onNodeWithContentDescription(label = "Remove stop").performClick()
        waitForIdle()

        assertEquals(expected = 1, actual = rendered.messages.size)
        assertTrue(actual = rendered.written().contains(other = "stop"), message = rendered.written())
    }
}
