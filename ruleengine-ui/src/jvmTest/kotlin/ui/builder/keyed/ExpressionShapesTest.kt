package ui.builder.keyed

import ui.builder.FormulaParser
import ui.builder.OperandText
import ui.builder.model.BuilderFilter
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathStep
import ui.builder.model.keyed.KeyedSumView
import ui.builder.model.names
import ui.builder.model.pathStep
import ui.builder.model.selection.SelectionStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExpressionShapesTest {

    private val none = BuilderOperand.Literal(text = "0")

    @Test
    fun `a keyed sum shows the shared prefix and suffix once and keeps each source's own name`() {
        val view = keyedSum(
            text = "max(${sumByWeek(source(name = "wages"), source(name = "tips"), source(name = "gifts"))})"
        )

        assertEquals(expected = listOf(SelectionStep.Left, SelectionStep.Argument(index = 0)), actual = view.location)
        assertEquals(expected = "week", actual = view.key)
        assertEquals(expected = listOf("ledger", "flows"), actual = view.prefix.map { part -> part.step.name })
        assertEquals(expected = listOf("buckets", "value"), actual = view.suffix.map { part -> part.step.name })
        assertEquals(expected = 1, actual = view.suffix.first().step.decorations.size)
        assertEquals(
            expected = listOf(listOf("wages"), listOf("tips"), listOf("gifts")),
            actual = view.sources.map { source -> source.own.names },
        )
        assertEquals(expected = listOf(1, 2, 3), actual = view.sources.map { source -> source.argument })
        assertTrue(actual = view.sources.all { source -> source.differences.isEmpty() })
    }

    @Test
    fun `changing one source's week filter changes only that source`() {
        val before = keyedSum(
            text = sumByWeek(source(name = "wages"), source(name = "tips"), source(name = "gifts"))
        )
        val after = keyedSum(
            text = sumByWeek(
                source(name = "wages"),
                source(name = "tips", weeks = "ledger.paidWeeks"),
                source(name = "gifts"),
            )
        )

        assertEquals(expected = before.prefix, actual = after.prefix)
        assertEquals(expected = before.suffix, actual = after.suffix)
        assertEquals(expected = before.sources[0], actual = after.sources[0])
        assertEquals(expected = before.sources[2], actual = after.sources[2])
        assertEquals(expected = listOf(3), actual = after.sources[1].differences)
    }

    @Test
    fun `missing policy, quoting and case flags are differences of the source that writes them`() {
        val view = keyedSum(
            text = sumByWeek(
                """ledger.wages.buckets[kind == "a"].value""",
                """ledger.tips.buckets[kind == "a"].value""",
                """ledger.loans.buckets[kind == "a"].value""",
                """ledger.rents.buckets[kind == "a"].value""",
                """ledger.gifts.buckets[kind == "a" ignoreCase].value""",
                """orEmpty(ledger.bonus.buckets)[kind == "a"].value""",
                "ledger.fees.buckets[kind == a].value",
            )
        )

        assertEquals(
            expected = listOf(emptyList(), emptyList(), emptyList(), emptyList(), listOf(2), listOf(2), listOf(2)),
            actual = view.sources.map { source -> source.differences },
        )
    }

    @Test
    fun `two sources with different filters share no filter, and both show their own`() {
        val view = keyedSum(
            text = sumByWeek(source(name = "wages"), source(name = "tips", weeks = "ledger.paidWeeks")),
        )

        assertTrue(actual = view.suffix.first().step.decorations.isEmpty())
        assertEquals(
            expected = listOf(listOf(3), listOf(3)),
            actual = view.sources.map { source -> source.differences },
        )
    }

    @Test
    fun `three sources with three different filters share no filter`() {
        val view = keyedSum(
            text = sumByWeek(
                source(name = "wages", weeks = "ledger.openWeeks"),
                source(name = "tips", weeks = "ledger.paidWeeks"),
                source(name = "gifts", weeks = "ledger.lateWeeks"),
            ),
        )

        assertTrue(actual = view.suffix.first().step.decorations.isEmpty())
        assertEquals(
            expected = listOf(listOf(3), listOf(3), listOf(3)),
            actual = view.sources.map { source -> source.differences },
        )
    }

    @Test
    fun `an optional marker is a missing-policy difference of the source that writes it`() {
        val two = keyedSum(text = sumByWeek("ledger.wages.value", "optional ledger.tips.value"))
        val three = keyedSum(
            text = sumByWeek("optional ledger.wages.value", "optional ledger.tips.value", "ledger.gifts.value"),
        )

        assertEquals(expected = false, actual = two.optional)
        assertEquals(expected = listOf(false, true), actual = two.sources.map { source -> source.optionalDiffers })
        assertTrue(actual = two.sources.all { source -> source.differences.isEmpty() })
        assertEquals(expected = true, actual = three.optional)
        assertEquals(
            expected = listOf(false, false, true),
            actual = three.sources.map { source -> source.optionalDiffers },
        )
    }

    @Test
    fun `a matching leaf at another depth is not folded`() {
        val view = keyedSum(text = """sumByKey("week", ledger.wages.value, ledger.extra.tips.value)""")

        assertEquals(expected = listOf("ledger"), actual = view.prefix.map { part -> part.step.name })
        assertTrue(actual = view.suffix.isEmpty())
        assertEquals(
            expected = listOf(listOf("wages", "value"), listOf("extra", "tips", "value")),
            actual = view.sources.map { source -> source.own.names },
        )
    }

    @Test
    fun `a keyed sum inside a ratio is found where it sits`() {
        val ratio = read(text = "abs(sum(ledger.costs.value)) / sum(${sumByWeek("ledger.a.value", "ledger.b.value")})")

        val views = ExpressionShapes.keyedSums(left = ratio, right = none)

        assertEquals(
            expected = listOf(SelectionStep.Left, SelectionStep.Term(index = 1), SelectionStep.Argument(index = 0)),
            actual = views.single().location,
        )
    }

    @Test
    fun `a source keeps its identity when another source is removed, and identical sources stay apart`() {
        val three = keyedSum(text = """sumByKey("week", ledger.a.value, ledger.b.value, ledger.b.value)""")
        val two = keyedSum(text = """sumByKey("week", ledger.b.value, ledger.b.value)""")

        assertEquals(
            expected = three.sources.drop(n = 1).map { source -> source.identity },
            actual = two.sources.map { source -> source.identity },
        )
        assertEquals(expected = listOf(0, 1), actual = two.sources.map { source -> source.identity.occurrence })
    }

    @Test
    fun `a keyed sum with a code-only source is left to the generic call editor`() {
        val operand = read(text = """sumByKey("week", ledger.a.value, ledger.b[kind in [[1], 2]].value)""")

        assertTrue(actual = ExpressionShapes.keyedSums(left = operand, right = none).isEmpty())
    }

    @Test
    fun `compound filters fold only when their trees are equal`() {
        val shared = """buckets[(kind == 1 or not kind == 2) and note == "a" ignoreCase]"""
        val view = keyedSum(
            text = sumByWeek(
                "ledger.wages.$shared.value",
                "ledger.tips.$shared.value",
                "ledger.gifts.$shared.value",
                """ledger.loans.buckets[(kind == 1 or kind == 2) and note == "a" ignoreCase].value""",
            )
        )

        assertEquals(expected = 1, actual = view.suffix.first().step.decorations.size)
        assertEquals(
            expected = listOf(emptyList(), emptyList(), emptyList(), listOf(2)),
            actual = view.sources.map { source -> source.differences },
        )
    }

    @Test
    fun `two identical joins in one row are one proven repetition`() {
        val join = """joinByKey("week", paid: ledger.wages.value, owed: ledger.bills.value)"""
        val left = read(text = """count($join[week in ledger.openWeeks and paid > owed])""")
        val right = read(text = """count($join[week in ledger.openWeeks]) * 0.5""")

        val views = ExpressionShapes.joins(left = left, right = right)

        assertEquals(expected = listOf(join), actual = views.map { view -> OperandText.joinToDsl(join = view.join) })
        assertEquals(
            expected = listOf(
                listOf(SelectionStep.Left),
                listOf(SelectionStep.Right, SelectionStep.Term(index = 0)),
            ),
            actual = views.single().occurrences,
        )
    }

    @Test
    fun `joins that differ only in one input's optional marker are not folded`() {
        val left = read(text = """count(joinByKey("week", paid: l.wages.value, owed: l.bills.value)[paid > 0])""")
        val right = read(text = """count(joinByKey("week", paid: l.wages.value, optional owed: l.bills.value))""")

        val views = ExpressionShapes.joins(left = left, right = right)

        assertEquals(expected = listOf(1, 1), actual = views.map { view -> view.occurrences.size })
    }

    @Test
    fun `joins that differ in one input are not folded`() {
        val left = read(text = """count(joinByKey("week", paid: l.wages.value, owed: l.bills.value)[paid > 0])""")
        val right = read(text = """count(joinByKey("week", paid: l.wages.value, owed: l.rent.value)[paid > 0])""")

        val views = ExpressionShapes.joins(left = left, right = right)

        assertEquals(expected = listOf(1, 1), actual = views.map { view -> view.occurrences.size })
    }

    @Test
    fun `the same join read inside another collection's filter is another scope`() {
        val join = read(text = """count(joinByKey("week", paid: a.value, owed: b.value))""")
        val inFilter = BuilderOperand.FieldRef(
            path = listOf(
                pathStep(
                    name = "accounts",
                    filters = listOf(BuilderFilter(left = join, operator = ">", right = none)),
                ),
                BuilderPathStep(name = "id"),
            )
        )

        val views = ExpressionShapes.joins(left = join, right = inFilter)

        assertEquals(expected = listOf(1, 1), actual = views.map { view -> view.occurrences.size })
    }

    @Test
    fun `a source that only adds orEmpty still shares the filter`() {
        val view = keyedSum(
            text = sumByWeek(
                source(name = "wages"),
                "orEmpty(ledger.flows.tips.buckets)[week in ledger.openWeeks].value",
            ),
        )

        assertEquals(expected = "week in ledger.openWeeks", actual = KeyedSumText.sharedFilterText(view = view))
        assertEquals(expected = listOf("orEmpty differs"), actual = KeyedSumText.differenceTags(view = view))
        assertEquals(
            expected = listOf(emptyList(), listOf(3)),
            actual = view.sources.map { source -> source.differences },
        )
    }

    private fun source(name: String, weeks: String = "ledger.openWeeks"): String {
        return "ledger.flows.$name.buckets[week in $weeks].value"
    }

    private fun sumByWeek(vararg sources: String): String {
        return sources.joinToString(prefix = "sumByKey(\"week\", ", postfix = ")")
    }

    private fun keyedSum(text: String): KeyedSumView {
        return ExpressionShapes.keyedSums(left = read(text = text), right = none).single()
    }

    private fun read(text: String): BuilderOperand {
        return FormulaParser.readOperand(text = text).getOrThrow()
    }
}
