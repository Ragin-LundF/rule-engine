package ui.builder

import ui.builder.model.BuilderOperand
import ui.builder.model.LiteralKind
import kotlin.test.Test
import kotlin.test.assertEquals

class OperandTextTest {

    @Test
    fun `chip labels show literals the way the rule file writes them`() {
        val text = BuilderOperand.Literal(text = "100", kind = LiteralKind.TEXT)
        val list = BuilderOperand.ListLiteral(
            items = listOf("1", "2"),
            readItems = listOf(
                BuilderOperand.Literal(text = "1", kind = LiteralKind.TEXT),
                BuilderOperand.Literal(text = "2", kind = LiteralKind.NUMBER),
            ),
        )

        assertEquals(expected = "\"100\"", actual = OperandText.toLabel(operand = text))
        assertEquals(expected = "[\"1\", 2]", actual = OperandText.toLabel(operand = list))
        assertEquals(expected = "…", actual = OperandText.toLabel(operand = BuilderOperand.Literal(text = " ")))
    }

    @Test
    fun `a typed value is written by the schema type it is compared with`() {
        assertEquals(expected = "\"200\"", actual = written(typed = "200", type = "text"))
        assertEquals(expected = "200", actual = written(typed = "200", type = "decimal"))
        assertEquals(expected = "200", actual = written(typed = "200", type = "integer"))
        assertEquals(expected = "200", actual = written(typed = "200", type = null))
        assertEquals(expected = "\"true\"", actual = written(typed = "true", type = "text"))
        assertEquals(expected = "true", actual = written(typed = "true", type = "boolean"))
        assertEquals(expected = "\"abc\"", actual = written(typed = "abc", type = "decimal"))
        assertEquals(expected = "\"abc\"", actual = written(typed = "abc", type = null))
        assertEquals(expected = "\"2024-01-31\"", actual = written(typed = "2024-01-31", type = "date"))
        assertEquals(expected = "\"7\"", actual = written(typed = "7", type = "date_time"))
        assertEquals(expected = "\"7\"", actual = written(typed = "7", type = "string_set"))
        assertEquals(expected = "\"7\"", actual = written(typed = "7", type = "string"))
        assertEquals(expected = "7", actual = written(typed = "7", type = "variable"))
        assertEquals(expected = "\$total", actual = written(typed = "\$total", type = "text"))
        assertEquals(expected = "\"\$100\"", actual = written(typed = "\$100", type = "text"))
        assertEquals(expected = "\"a\"", actual = written(typed = "\"a\"", type = "text"))
        // A lone quote is text, not an already-quoted value: written bare it would open a string.
        assertEquals(expected = """"\""""", actual = written(typed = "\"", type = "text"))
        assertEquals(expected = """"\""""", actual = written(typed = "\"", type = null))
    }

    @Test
    fun `typed text is trimmed while read text stays exact`() {
        assertEquals(expected = "\"rent\"", actual = written(typed = " rent ", type = "text"))
        assertEquals(expected = "\"2024-01-31\"", actual = written(typed = "2024-01-31 ", type = "date"))
        assertEquals(
            expected = "\" rent \"",
            actual = OperandText.literalToDsl(text = " rent ", kind = LiteralKind.TEXT, type = "text"),
        )
    }

    private fun written(typed: String, type: String?): String {
        return OperandText.literalToDsl(text = typed, kind = null, type = type)
    }
}
