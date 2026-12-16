package ui.builder.keyed

import androidx.compose.ui.text.AnnotatedString
import ruleengine.dsl.parser.Parser
import ui.builder.BuilderToRuleDsl
import ui.builder.RuleAstToBuilderMapper
import ui.builder.code.CodeSupport
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.selection.SelectionStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A removal moves selections only once its write landed in the file (Walter F3). */
class SourceEditsTest {

    private val state = BuilderEditorState.fromBuilderRule(
        rule = RuleAstToBuilderMapper.map(rule = Parser(input = RULE).parseRules().single()),
    )
    private val row = state.conditionNodes.single() as MutableConditionNode.ComparisonLeaf
    private val view = ExpressionShapes.keyedSums(left = row.inner.left, right = row.inner.right).single()
    private var file = RULE
    private val remapped = mutableListOf<List<SelectionStep>>()
    private val selected = mutableListOf<List<SelectionStep>>()

    @Test
    fun `a refused write leaves the selection and the history where they were`() {
        edits(lands = false).remove(view = view, source = view.sources.first())

        assertTrue(actual = selected.isEmpty())
        assertTrue(actual = remapped.isEmpty())
    }

    @Test
    fun `a landed removal moves the selection and the history with the source`() {
        edits(lands = true).remove(view = view, source = view.sources.first())

        val second = view.location + SelectionStep.Argument(index = 2)
        assertEquals(expected = listOf(second), actual = selected)
        assertEquals(expected = listOf(second), actual = remapped)
    }

    private fun edits(lands: Boolean): SourceEdits {
        val support = CodeSupport(
            highlight = { text -> AnnotatedString(text = text) },
            readOperand = { error("not read") },
            readConditionValue = { _, _, _ -> error("not read") },
            readActionArgument = { _, _ -> error("not read") },
            ruleBlock = { file },
            openCode = {},
            remapRecordedSteps = { _, _, remap ->
                remapped += remap(view.location + SelectionStep.Argument(index = 3))
            },
        )
        return SourceEdits(
            state = state,
            conditionId = row.id,
            support = support,
            selectedSteps = view.location + SelectionStep.Argument(index = 3),
            onSelect = { steps -> selected += steps },
            onEdited = { if (lands) file = requireNotNull(BuilderToRuleDsl.generate(state = state)) },
            onMessage = {},
        )
    }

    private companion object {
        const val RULE = """
            rule "r" {
              when
                min(sumByKey("week", a.buckets.value, b.buckets.value, c.buckets.value)) > 0
              then
                flag "hit"
            }
        """.trimIndent()
    }
}
