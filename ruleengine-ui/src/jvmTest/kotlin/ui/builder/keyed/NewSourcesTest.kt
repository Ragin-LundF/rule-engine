package ui.builder.keyed

import ui.builder.FormulaParser
import ui.builder.OperandText
import ui.builder.model.BuilderFilter
import ui.builder.model.BuilderOperand
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.CatalogFieldInfo
import ui.builder.model.keyed.KeyedSumView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NewSourcesTest {

    @Test
    fun `candidates are the sources' siblings that read the same leaf by the same key, minus those in the sum`() {
        val view = keyedSum(text = sumByWeek(source(name = "wages"), source(name = "tips")))

        val candidates = NewSources.candidates(view = view, fields = catalog)

        assertEquals(
            expected = listOf("gifts", "allowance", "totalPay"),
            actual = candidates.map { candidate -> candidate.name },
        )
        assertEquals(expected = "ledger.flows.gifts", actual = candidates.first().path)
        // `allowance` starts with "all" but is no total: only a capital, digit or underscore after it counts.
        assertEquals(
            expected = listOf(false, false, true),
            actual = candidates.map { candidate -> candidate.mayDoubleCount },
        )
    }

    @Test
    fun `a new source starts with the shared filter and guards a missing collection the way the sum does`() {
        val view = keyedSum(
            text = sumByWeek(
                "orEmpty(ledger.flows.wages.buckets)[week in ledger.openWeeks].value",
                source(name = "tips"),
                source(name = "gifts"),
            ),
        )

        val filters = NewSources.defaultFilters(view = view)
        assertFalse(actual = NewSources.defaultMissingAsEmpty(view = view))
        assertEquals(
            expected = "orEmpty(ledger.flows.totalPay.buckets)[week in ledger.openWeeks].value",
            actual = written(view = view, name = "totalPay", filters = filters, missingAsEmpty = true),
        )
        assertEquals(
            expected = "ledger.flows.totalPay.buckets.value",
            actual = written(view = view, name = "totalPay", filters = emptyList(), missingAsEmpty = false),
        )
    }

    @Test
    fun `a sum whose sources are optional adds optional sources`() {
        val view = keyedSum(
            text = sumByWeek("optional ${source(name = "wages")}", "optional ${source(name = "tips")}"),
        )

        assertTrue(actual = NewSources.defaultMissingAsEmpty(view = view))
        assertEquals(
            expected = "optional ${source(name = "gifts")}",
            actual = written(
                view = view,
                name = "gifts",
                filters = NewSources.defaultFilters(view = view),
                missingAsEmpty = true,
            ),
        )
    }

    private fun written(
        view: KeyedSumView,
        name: String,
        filters: List<BuilderFilter>,
        missingAsEmpty: Boolean,
    ): String {
        val field = NewSources.source(view = view, name = name, filters = filters, missingAsEmpty = missingAsEmpty)
        return OperandText.toDsl(operand = field)
    }

    private fun source(name: String): String {
        return "ledger.flows.$name.buckets[week in ledger.openWeeks].value"
    }

    private fun sumByWeek(vararg sources: String): String {
        return sources.joinToString(prefix = "sumByKey(\"week\", ", postfix = ")")
    }

    private fun keyedSum(text: String): KeyedSumView {
        val read = FormulaParser.readOperand(text = text).getOrThrow()
        return ExpressionShapes.keyedSums(left = read, right = BuilderOperand.Literal(text = "0")).single()
    }

    private companion object {

        fun bucketsOf(name: String, value: String = "decimal", withKey: Boolean = true): CatalogFieldInfo {
            val members = listOfNotNull(
                CatalogFieldInfo(id = "week", type = "text").takeIf { withKey },
                CatalogFieldInfo(id = "value", type = value),
            )
            return CatalogFieldInfo(
                id = name,
                type = "object",
                nestedFields = listOf(CatalogFieldInfo(id = "buckets", type = "collection", nestedFields = members)),
            )
        }

        /** Gifts and a total fit; notes read text, and loose buckets have no week to key by. */
        val catalog = BuilderCatalog(
            fields = listOf(
                CatalogFieldInfo(
                    id = "ledger",
                    type = "object",
                    nestedFields = listOf(
                        CatalogFieldInfo(id = "openWeeks", type = "string_set"),
                        CatalogFieldInfo(
                            id = "flows",
                            type = "object",
                            nestedFields = listOf(
                                bucketsOf(name = "wages"),
                                bucketsOf(name = "tips"),
                                bucketsOf(name = "gifts"),
                                bucketsOf(name = "allowance"),
                                bucketsOf(name = "notes", value = "text"),
                                bucketsOf(name = "loose", withKey = false),
                                bucketsOf(name = "totalPay"),
                            ),
                        ),
                    ),
                ),
            ),
        )
    }
}
