package ui.builder

import ruleengine.dsl.ast.condition.ComparisonExpressionAst
import ruleengine.dsl.ast.condition.ExpressionAst
import ruleengine.dsl.ast.path.FilterSegmentAst
import ruleengine.dsl.ast.value.FieldAccessAst
import ruleengine.dsl.ast.value.FunctionCallValueAst
import ruleengine.dsl.parser.Parser
import ui.builder.components.filter.FilterPartEdits
import ui.builder.model.BuilderConditionNode
import ui.builder.model.BuilderFilter
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderRule
import ui.builder.model.containsRaw
import ui.builder.model.filters
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A filter with `and`/`or`/`not` maps to parts, writes back as the parser reads it, and edits part by part. */
class FilterMapperTest {

    @Test
    fun `a filter with and, or and not maps to parts and writes back as written`() {
        val text = "qty == 1 and (gross == 2 or not paid == true)"

        val filter = filterOf(predicate = text)

        val parts = filter.parts
        assertEquals(expected = 2, actual = parts.size)
        assertIs<BuilderConditionNode.Comparison>(value = parts[0])
        val group = assertIs<BuilderConditionNode.Group>(value = parts[1])
        assertEquals(expected = "and", actual = group.joinToPrevious)
        assertEquals(expected = listOf(false, true), actual = group.nodes.map { node -> node.negated })
        assertEquals(expected = "or", actual = group.nodes[1].joinToPrevious)
        assertEquals(expected = text, actual = OperandText.filterToDsl(filter = filter))
    }

    @Test
    fun `and binds tighter than or, so a mixed filter is written with the brackets the parser reads`() {
        val text = "qty == 1 or gross == 2 and paid == true"

        val written = OperandText.filterToDsl(filter = filterOf(predicate = text))

        assertEquals(expected = "qty == 1 or (gross == 2 and paid == true)", actual = written)
        assertEquals(expected = predicateAst(predicate = text), actual = predicateAst(predicate = written))
    }

    @Test
    fun `quoting, escapes, ignoreCase and the legacy spelling survive inside parts`() {
        val text = """status == "a\"b\\c" ignoreCase and not (status contains "x" or qty in [1, 2])"""

        val written = OperandText.filterToDsl(filter = filterOf(predicate = text))

        assertEquals(expected = text, actual = written)
        assertEquals(expected = predicateAst(predicate = text), actual = predicateAst(predicate = written))
    }

    @Test
    fun `switching a join keeps and before or`() {
        val filter = filterOf(predicate = "qty == 1 and gross == 2 and paid == true")

        val switched = FilterPartEdits.toggleJoin(filter = filter, id = filter.parts[1].nodeId)

        // The AND run becomes a group at once, as the parser reads the text, so the drawer shows what Code opens.
        val written = OperandText.filterToDsl(filter = switched)
        assertEquals(expected = "qty == 1 or (gross == 2 and paid == true)", actual = written)
        assertEquals(expected = filterOf(predicate = written), actual = switched)
    }

    @Test
    fun `NOT on a group writes the group's brackets after it`() {
        val filter = filterOf(predicate = "qty == 1 or (gross == 2 and paid == true)")

        val negated = FilterPartEdits.toggleNot(filter = filter, id = filter.parts[1].nodeId)

        assertEquals(
            expected = "qty == 1 or not (gross == 2 and paid == true)",
            actual = OperandText.filterToDsl(filter = negated),
        )
    }

    @Test
    fun `ungrouping is refused where the brackets carry the meaning and done where they do not`() {
        val needed = filterOf(predicate = "qty == 1 and (gross == 2 or paid == true)")
        var written: BuilderFilter? = null

        val refusal = FilterPartEdits.ungroup(filter = needed, id = needed.parts[1].nodeId) { value -> written = value }

        assertNotNull(actual = refusal)
        assertNull(actual = written)

        val loose = filterOf(predicate = "qty == 1 and gross == 3 or (gross == 2 or paid == true)")
        val group = loose.parts.last()
        assertNull(actual = FilterPartEdits.ungroup(filter = loose, id = group.nodeId) { value -> written = value })
        assertEquals(
            expected = "(qty == 1 and gross == 3) or gross == 2 or paid == true",
            actual = OperandText.filterToDsl(filter = assertNotNull(actual = written)),
        )
    }

    @Test
    fun `adding a part and removing it again gives back the simple filter`() {
        val simple = filterOf(predicate = "qty == 1")

        val added = FilterPartEdits.addPart(filter = simple, join = "or")

        assertEquals(expected = 2, actual = added.parts.size)
        assertEquals(expected = "or", actual = added.parts[1].joinToPrevious)
        val back = FilterPartEdits.removePart(filter = added, id = added.parts[1].nodeId)
        assertTrue(actual = back.parts.isEmpty())
        assertEquals(expected = "qty == 1", actual = OperandText.filterToDsl(filter = back))
    }

    @Test
    fun `removing a part keeps what the rest means`() {
        val mixed = filterOf(predicate = "qty == 1 or gross == 2 and paid == true")
        val group = assertIs<BuilderConditionNode.Group>(value = mixed.parts[1])

        // Without `gross == 2` the group has one part left and loses its brackets, still joined by `or`.
        val withoutGross = FilterPartEdits.removePart(filter = mixed, id = group.nodes[0].nodeId)
        assertEquals(expected = "qty == 1 or paid == true", actual = OperandText.filterToDsl(filter = withoutGross))

        // A NOT on a group keeps its brackets, so it still negates what is left.
        val negated = filterOf(predicate = "qty == 1 and not (gross == 2 or paid == true)")
        val negatedGroup = assertIs<BuilderConditionNode.Group>(value = negated.parts[1])
        val shrunk = FilterPartEdits.removePart(filter = negated, id = negatedGroup.nodes[1].nodeId)
        val written = OperandText.filterToDsl(filter = shrunk)
        assertEquals(expected = "qty == 1 and not (gross == 2)", actual = written)
        assertEquals(
            expected = predicateAst(predicate = "qty == 1 and not gross == 2"),
            actual = predicateAst(predicate = written),
        )

        // A NOT on the only part left keeps the filter compound, so the `not` is still written.
        val two = filterOf(predicate = "qty == 1 and not paid == true")
        val onlyNot = FilterPartEdits.removePart(filter = two, id = two.parts[0].nodeId)
        assertEquals(expected = "not paid == true", actual = OperandText.filterToDsl(filter = onlyNot))
    }

    @Test
    fun `not not keeps both negations as a negated group`() {
        val text = "qty == 1 and not not paid == true"

        val written = OperandText.filterToDsl(filter = filterOf(predicate = text))

        assertEquals(expected = "qty == 1 and not (not paid == true)", actual = written)
        assertEquals(expected = predicateAst(predicate = text), actual = predicateAst(predicate = written))
    }

    @Test
    fun `a filter part with no Builder form keeps the whole path as code, with the reason`() {
        listOf(
            """qty == 1 or status in [["a"], "b"]""" to "a nested list inside a filter",
        ).forEach { (predicate, reason) ->
            val raw = assertIs<BuilderOperand.Raw>(value = countArgument(predicate = predicate), message = predicate)
            assertEquals(expected = "orders[$predicate]", actual = raw.dsl)
            assertTrue(actual = reason in raw.reason, message = raw.reason)
        }
    }

    @Test
    fun `every filter in the compound-filter corpus opens without code-only parts`() {
        val text = Path.of("src/jvmTest/resources/corpus/08-compound-filters.rule").readText()
        val rules = Parser(input = text).parseRules().map { ast -> RuleAstToBuilderMapper.map(rule = ast) }

        rules.forEach { rule ->
            val supported = assertIs<BuilderRule.Supported>(value = rule)
            val operands = supported.conditionNodes.flatMap { node -> operandsOf(node = node) } +
                supported.variables.map { variable -> variable.expression }
            assertFalse(actual = operands.any { operand -> operand.containsRaw }, message = supported.id)
        }
    }

    private fun filterOf(predicate: String): BuilderFilter {
        val operand = assertIs<BuilderOperand.Aggregate>(value = countArgument(predicate = predicate))
        return operand.path.single().filters.single()
    }

    private fun countArgument(predicate: String): BuilderOperand {
        val rule = RuleAstToBuilderMapper.map(rule = Parser(input = wrap(predicate = predicate)).parseRules().single())
        val row = (rule as BuilderRule.Supported).conditionNodes.single()
        val left = assertIs<BuilderConditionNode.Comparison>(value = row).left
        return (left as? BuilderOperand.Call)?.args?.single() ?: left
    }

    private fun predicateAst(predicate: String): ExpressionAst {
        val condition = Parser(input = wrap(predicate = predicate)).parseRules().single().condition
        val count = (condition as ComparisonExpressionAst).left as FunctionCallValueAst
        val path = (count.arguments.single() as FieldAccessAst).path
        return path.filterIsInstance<FilterSegmentAst>().single().expression
    }

    private fun operandsOf(node: BuilderConditionNode): List<BuilderOperand> {
        return when (node) {
            is BuilderConditionNode.Comparison -> listOf(node.left, node.right)
            is BuilderConditionNode.Group -> node.nodes.flatMap { child -> operandsOf(node = child) }
            is BuilderConditionNode.Condition -> emptyList()
        }
    }

    private fun wrap(predicate: String): String {
        return """
            rule "filtered" {
              when
                count(orders[$predicate]) > 0
              then
                flag "hit"
            }
        """.trimIndent()
    }
}
