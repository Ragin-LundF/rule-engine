package ui.builder.keyed

import ui.builder.FormulaParser
import ui.builder.model.BuilderOperand
import ui.builder.model.filters
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class SourceSettingsTest {

    @Test
    fun `a filter joined by or is bracketed beside another filter, so the text keeps what the step applies`() {
        assertEquals(
            expected = "qty == 1 and (gross == 2 or paid == true)",
            actual = filtersTextOf(text = "orders[qty == 1][gross == 2 or paid == true].total"),
        )
        // On its own, or joined only by `and`, a filter needs no brackets.
        assertEquals(
            expected = "gross == 2 or paid == true",
            actual = filtersTextOf(text = "orders[gross == 2 or paid == true].total"),
        )
        assertEquals(
            expected = "qty == 1 and gross == 2 and paid == true",
            actual = filtersTextOf(text = "orders[qty == 1][gross == 2 and paid == true].total"),
        )
    }

    private fun filtersTextOf(text: String): String {
        val field = assertIs<BuilderOperand.FieldRef>(value = FormulaParser.readOperand(text = text).getOrThrow())
        return SourceSettings.filtersText(filters = field.path.first().filters)
    }
}
