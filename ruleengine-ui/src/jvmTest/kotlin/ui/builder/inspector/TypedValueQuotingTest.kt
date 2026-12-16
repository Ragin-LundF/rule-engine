package ui.builder.inspector

import androidx.compose.material.Surface
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import ruleengine.core.domain.dto.RuleBranch
import ruleengine.dsl.parser.Parser
import ui.AppTheme
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.CatalogActionInfo
import ui.builder.model.catalog.CatalogFieldInfo
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.selection.SelectionStep
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A value typed into the inspector is quoted by the schema type it is compared with or passed as (OQ-7):
 * `200` on a text field is the text `"200"`, on a number field the number `200`, and on an undeclared
 * field it is guessed from the text as before.
 *
 * Each case types into the real inspector and reads the rule text it regenerates, so the type has to
 * travel the whole way: catalog lookup, editor, model, writer.
 */
@OptIn(ExperimentalTestApi::class)
class TypedValueQuotingTest {

    private val fields = BuilderCatalog.of(
        fields = listOf(
            CatalogFieldInfo(id = "purpose", type = "text"),
            CatalogFieldInfo(id = "amount", type = "decimal"),
            CatalogFieldInfo(
                id = "invoices",
                type = "collection",
                nestedFields = listOf(
                    CatalogFieldInfo(id = "status", type = "text"),
                    CatalogFieldInfo(id = "amount", type = "decimal"),
                ),
            ),
        ),
    )

    private val actions = listOf(
        CatalogActionInfo(name = "label", argType = "string"),
        CatalogActionInfo(name = "score", argType = "integer"),
    )

    // ── plain condition ───────────────────────────────────────────────────────

    @Test
    fun `a typed condition value is quoted on a text field only`() {
        assertEquals(
            expected = "purpose equals \"200\"",
            actual = whenAfterTyping(condition = "purpose equals \"x\"", shownAs = "x", typed = "200"),
        )
        assertEquals(
            expected = "amount equals 200",
            actual = whenAfterTyping(condition = "amount equals 1", shownAs = "1", typed = "200"),
        )
        assertEquals(
            expected = "note equals 200",
            actual = whenAfterTyping(condition = "note equals \"x\"", shownAs = "x", typed = "200"),
            message = "an undeclared field keeps the guess",
        )
    }

    @Test
    fun `a list item added to a text field is quoted while the read items keep their kinds`() {
        val dsl = typeAndGenerate(
            rule = ruleWith(condition = "purpose in [100, \"a\"]"),
            anchor = { state -> InspectorAnchor.Condition(conditionId = conditionId(state = state)) },
            steps = emptyList(),
            shownAs = "",
            typed = "200",
            confirm = "Add value",
        )

        assertEquals(expected = """purpose in [100, "a", "200"]""", actual = whenOf(dsl = dsl))
    }

    // ── comparison and filter ─────────────────────────────────────────────────

    @Test
    fun `a typed comparison value is quoted by the field on the other side`() {
        val dsl = typeAndGenerate(
            rule = ruleWith(condition = "invoices[amount > 1].status == \"open\""),
            anchor = { state -> InspectorAnchor.Condition(conditionId = conditionId(state = state)) },
            steps = listOf(SelectionStep.Right),
            shownAs = "open",
            typed = "200",
        )

        assertEquals(expected = "invoices[amount > 1].status == \"200\"", actual = whenOf(dsl = dsl))
    }

    @Test
    fun `a typed filter value is quoted by the element member it is compared with`() {
        val dsl = typeAndGenerate(
            rule = ruleWith(condition = "count(invoices[status == \"paid\"]) > 1"),
            anchor = { state -> InspectorAnchor.Condition(conditionId = conditionId(state = state)) },
            steps = FILTER_RIGHT,
            shownAs = "paid",
            typed = "200",
        )

        assertEquals(expected = "count(invoices[status == \"200\"]) > 1", actual = whenOf(dsl = dsl))
    }

    @Test
    fun `a typed number filter value stays a number`() {
        val dsl = typeAndGenerate(
            rule = ruleWith(condition = "count(invoices[amount > 5]) > 1"),
            anchor = { state -> InspectorAnchor.Condition(conditionId = conditionId(state = state)) },
            steps = FILTER_RIGHT,
            shownAs = "5",
            typed = "200",
        )

        assertEquals(expected = "count(invoices[amount > 200]) > 1", actual = whenOf(dsl = dsl))
    }

    @Test
    fun `an item typed into a filter list is quoted by the element member`() {
        val dsl = typeAndGenerate(
            rule = ruleWith(condition = "count(invoices[status in [\"paid\", 7]]) > 1"),
            anchor = { state -> InspectorAnchor.Condition(conditionId = conditionId(state = state)) },
            steps = FILTER_RIGHT,
            shownAs = "paid",
            typed = "200",
        )

        assertEquals(
            expected = "count(invoices[status in [\"200\", 7]]) > 1",
            actual = whenOf(dsl = dsl),
            message = "the edited item follows the member type, the untouched item keeps its read kind",
        )
    }

    @Test
    fun `a typed value that is not a canonical number is written quoted`() {
        listOf("10.", "1e5", "Infinity").forEach { typed ->
            val dsl = typeAndGenerate(
                rule = ruleWith(condition = "abs(amount) > 1"),
                anchor = { state -> InspectorAnchor.Condition(conditionId = conditionId(state = state)) },
                steps = listOf(SelectionStep.Right),
                shownAs = "1",
                typed = typed,
            )

            // Written bare, `Infinity` reads as a field and `1e5` does not parse.
            assertEquals(expected = "abs(amount) > \"$typed\"", actual = whenOf(dsl = dsl))
        }
    }

    // ── action argument ───────────────────────────────────────────────────────

    @Test
    fun `a typed action argument is quoted by the declared argument type`() {
        assertEquals(
            expected = "label \"200\"",
            actual = thenAfterTyping(action = "label \"x\"", shownAs = "x", typed = "200"),
        )
        assertEquals(
            expected = "score 200",
            actual = thenAfterTyping(action = "score 1", shownAs = "1", typed = "200"),
        )
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private fun whenAfterTyping(condition: String, shownAs: String, typed: String): String {
        val dsl = typeAndGenerate(
            rule = ruleWith(condition = condition),
            anchor = { state -> InspectorAnchor.Condition(conditionId = conditionId(state = state)) },
            steps = emptyList(),
            shownAs = shownAs,
            typed = typed,
        )
        return whenOf(dsl = dsl)
    }

    private fun thenAfterTyping(action: String, shownAs: String, typed: String): String {
        val dsl = typeAndGenerate(
            rule = ruleWith(condition = "amount > 1", action = action),
            anchor = { state ->
                InspectorAnchor.Statement(
                    branch = RuleBranch.THEN,
                    statementId = state.actionsOf(branch = RuleBranch.THEN).single().id,
                )
            },
            steps = emptyList(),
            shownAs = shownAs,
            typed = typed,
        )
        return dsl.substringAfter(delimiter = "then").substringBefore(delimiter = "}").trim()
    }

    private fun ruleWith(condition: String, action: String = "label \"x\""): String {
        return """
            rule "r" {
              when
                $condition
              then
                $action
            }
        """.trimIndent()
    }

    private fun conditionId(state: BuilderEditorState): String {
        return state.conditionNodes.single().id
    }

    private fun whenOf(dsl: String): String {
        return dsl.substringAfter(delimiter = "when").substringBefore(delimiter = "then").trim()
    }

    /**
     * Opens the inspector on [anchor] and [steps], replaces the text of the box showing [shownAs] with
     * [typed], clicks the button named [confirm] when given, and returns the last rule text the inspector generated.
     */
    @Suppress("LongParameterList")
    private fun typeAndGenerate(
        rule: String,
        anchor: (BuilderEditorState) -> InspectorAnchor,
        steps: List<SelectionStep>,
        shownAs: String,
        typed: String,
        confirm: String? = null,
    ): String {
        val ast = Parser(input = rule).parseRules().single()
        val state = BuilderEditorState.fromBuilderRule(rule = RuleAstToBuilderMapper.map(rule = ast))
        var generated = ""

        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                AppTheme {
                    Surface {
                        BuilderInspector(
                            state = state,
                            anchor = anchor(state),
                            steps = steps,
                            fields = fields,
                            actions = actions,
                            onSelect = {},
                            onSelectNode = {},
                            onDslChange = { dsl -> generated = dsl },
                            onMessage = {},
                        )
                    }
                }
            }

            onNode(matcher = hasSetTextAction() and hasText(text = shownAs)).performTextReplacement(text = typed)
            confirm?.let { name -> onNodeWithContentDescription(label = name).performClick() }
            waitForIdle()
        }

        return generated
    }

    private companion object {
        const val WIDTH = 520
        const val HEIGHT = 1400

        /** From a `count(invoices[…])` row to the right side of its filter. */
        val FILTER_RIGHT = listOf(
            SelectionStep.Left,
            SelectionStep.Segment(index = 0),
            SelectionStep.Filter(index = 0),
            SelectionStep.Right,
        )
    }
}
