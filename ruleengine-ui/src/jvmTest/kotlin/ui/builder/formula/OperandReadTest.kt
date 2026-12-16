package ui.builder.formula

import ui.builder.FormulaParser
import ui.builder.OperandText
import ui.builder.model.BuilderOperand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Code-only text read back as one value (OQ-8): what a code-only part's edit is allowed to become. */
class OperandReadTest {

    @Test
    fun `text the Builder cannot show stays code-only, written as typed`() {
        val join = """joinByKey("week", buy: buys[tag in [["a"], "b"]].cost, back: backs.cost)[buy > back]"""

        val raw = assertIs<BuilderOperand.Raw>(value = FormulaParser.readOperand(text = " $join ").getOrThrow())

        assertEquals(expected = join, actual = raw.dsl)
        assertTrue(actual = raw.reason.contains(other = "joinByKey"), message = raw.reason)
    }

    @Test
    fun `text the Builder can show becomes a normal operand`() {
        val operand = FormulaParser.readOperand(text = "buys[cost > 5].cost").getOrThrow()

        assertIs<BuilderOperand.FieldRef>(value = operand)
        assertEquals(expected = "buys[cost > 5].cost", actual = OperandText.toDsl(operand = operand))
    }

    /** The part may be a term of a calculation; unbracketed, `b + c` would bind to its neighbours there. */
    @Test
    fun `a calculation comes back bracketed`() {
        val calc = assertIs<BuilderOperand.Calc>(value = FormulaParser.readOperand(text = "buy + back").getOrThrow())

        assertTrue(actual = calc.parenthesized)
    }

    @Test
    fun `text that is not exactly one value is refused with the reason`() {
        val refusals = mapOf(
            "buys[" to "Cannot read that",
            "" to "Type the code",
            "1 else set other = 2" to "more than one value",
            "1 } rule \"x\" { when a == 1 then set b = 2" to "more than one value",
        )

        refusals.forEach { (text, reason) ->
            val message = FormulaParser.readOperand(text = text).exceptionOrNull()?.message.orEmpty()
            assertTrue(actual = message.contains(other = reason), message = "'$text' gave '$message'")
        }
    }

    @Test
    fun `the example shown for an empty field reads`() {
        val hint = FormulaParser.readOperand(text = "").exceptionOrNull()?.message.orEmpty()

        assertTrue(actual = hint.contains(other = FormulaParser.CODE_EXAMPLE), message = hint)
        assertTrue(actual = FormulaParser.readOperand(text = FormulaParser.CODE_EXAMPLE).isSuccess)
    }

    /** The part is written as the parser read it, so a comment would vanish without a word. */
    @Test
    fun `a comment is refused, a hash inside a string is not`() {
        val commented = FormulaParser.readOperand(text = "buys[grade == \"a\" or cost > 1].cost # keep")

        assertTrue(actual = commented.exceptionOrNull()?.message.orEmpty().contains(other = "# comment"))
        assertTrue(actual = FormulaParser.readOperand(text = "buys[grade == \"#a\" or cost > 1].cost").isSuccess)
    }

    @Test
    fun `an optional keyed-sum source reads as written`() {
        val source = """optional backs[grade in [["a"], "c"]].cost"""

        val raw = assertIs<BuilderOperand.Raw>(value = FormulaParser.readOperand(text = source).getOrThrow())

        assertEquals(expected = source, actual = raw.dsl)
    }
}
