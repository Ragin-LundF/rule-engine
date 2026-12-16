package ui.builder.code

import ruleengine.dsl.parser.Parser
import ui.builder.BuilderToRuleDsl
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.mutable.BuilderEditorState
import ui.findRuleBlockRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The dock marks the row a selected condition generated. [RowTokenRanges] finds it by lexer tokens inside the
 * rule's block, so what the author did around the row — wrapped it over lines, commented in between, joined it
 * with `and` — does not matter, and an identical row in another rule is not marked.
 */
class RowTokenRangesTest {

    private val file = """
        rule "first" {
          when
            amount >= 300
          then
            label rent
        }

        rule "second" {
          when
            amount >= 300
          then
            label other
        }
    """.trimIndent()

    private fun blockOf(text: String, ruleId: String): IntRange =
        requireNotNull(findRuleBlockRange(fullText = text, ruleId = ruleId)) { "no block for $ruleId" }

    private fun textAt(text: String, ranges: List<IntRange>): List<String> =
        ranges.map { range -> text.substring(range.first, range.last + 1) }

    @Test
    fun `an identical row in another rule is not matched`() {
        val inFirst = RowTokenRanges.rowRanges(file, blockOf(file, "first"), "amount >= 300")
        val inSecond = RowTokenRanges.rowRanges(file, blockOf(file, "second"), "amount >= 300")

        assertEquals(expected = listOf("amount >= 300"), actual = textAt(text = file, ranges = inFirst))
        assertTrue(actual = inFirst.single().first < inSecond.single().first)
    }

    @Test
    fun `a row the author wrapped over lines and commented in between is still found`() {
        val wrapped = """
            rule "r" {
              when
                purpose contains "rent"
                and amount
                    # the threshold
                    >= 300
              then
                label rent
            }
        """.trimIndent()

        val ranges = RowTokenRanges.rowRanges(wrapped, blockOf(wrapped, "r"), "amount >= 300")

        val found = wrapped.substring(ranges.single().first, ranges.single().last + 1)
        assertTrue(actual = found.startsWith("amount") && found.endsWith(">= 300"), message = found)
        assertEquals(expected = 3, actual = found.count { it == '\n' } + 1)
    }

    @Test
    fun `duplicate rows inside one rule both match`() {
        val duplicated = """
            rule "r" {
              when
                amount >= 300
                and amount >= 300
            }
        """.trimIndent()

        val ranges = RowTokenRanges.rowRanges(duplicated, blockOf(duplicated, "r"), "amount >= 300")

        assertEquals(expected = 2, actual = ranges.size)
    }

    @Test
    fun `a row the block does not contain, a blank row and unlexable text resolve to nothing`() {
        assertTrue(actual = RowTokenRanges.rowRanges(file, blockOf(file, "first"), "label other").isEmpty())
        assertTrue(actual = RowTokenRanges.rowRanges(file, blockOf(file, "first"), "   ").isEmpty())
        assertTrue(actual = RowTokenRanges.rowRanges("", 0..10, "x").isEmpty())
        assertTrue(actual = RowTokenRanges.rowRanges(file, -5..9_999, "label rent").isNotEmpty())
    }

    /**
     * G9: the parser reads a bare predicate as `== true`. Writing that back would change the author's text and
     * leave the dock nothing to match, so the row is written bare — byte-identical, and found by its own text.
     * `default(…)` around a boolean stands bare too, by the parser's own rule.
     * The fixture is in the generator's own layout (a join line is indented one more), so equality means lossless.
     */
    @Test
    fun `a bare predicate is written as the author wrote it and its row is found`() {
        val authored = """
            rule "r" {
              when
                every(orders[paid == true])
                 and not isPresent(refund)
                 and default(isMissing(refund), false)
                 and count(orders) > 0
              then
                approve
            }
        """.trimIndent() + "\n"
        val state = BuilderEditorState.fromBuilderRule(
            rule = RuleAstToBuilderMapper.map(rule = Parser(input = authored).parseRules().single()),
        )

        val generated = BuilderToRuleDsl.generate(state = state)

        assertEquals(expected = authored, actual = generated)
        val block = requireNotNull(findRuleBlockRange(fullText = authored, ruleId = "r"))
        val rowText = requireNotNull(BuilderToRuleDsl.renderRow(node = state.conditionNodes.first()))
        val range = RowTokenRanges.rowRanges(fullText = authored, block = block, rowText = rowText).single()
        assertEquals(
            expected = "every(orders[paid == true])",
            actual = authored.substring(range.first, range.last + 1),
        )
    }

    /** An explicit `== false`, or a non-predicate call, keeps its comparison: only `== true` is the bare form. */
    @Test
    fun `only a predicate compared with true is written bare`() {
        val authored = """
            rule "r" {
              when
                isPresent(refund) == false
                 and abs(total) == 1
              then
                approve
            }
        """.trimIndent() + "\n"
        val state = BuilderEditorState.fromBuilderRule(
            rule = RuleAstToBuilderMapper.map(rule = Parser(input = authored).parseRules().single()),
        )

        assertEquals(expected = authored, actual = BuilderToRuleDsl.generate(state = state))
    }
}
