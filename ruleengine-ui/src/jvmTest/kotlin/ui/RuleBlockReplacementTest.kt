package ui

import ruleengine.dsl.parser.Parser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Covers the brace-counting rule-block locator. The regex it replaced could not match a rule body
 * containing `}` — most often inside a regex pattern — and a failed match silently appended a
 * duplicate rule instead of replacing the original.
 */
class RuleBlockReplacementTest {

    private fun ruleText(id: String, condition: String): String = """
        rule "$id" {
          when
            $condition
          then
            flag "hit"
        }
    """.trimIndent()

    @Test
    fun `replaces a rule with a comment between its header and the opening brace and keeps it above`() {
        val original = """
            rule "a" # note
            {
              when
                amount >= 5
              then
                flag "hit"
            }
        """.trimIndent()
        val replacement = ruleText(id = "a", condition = """amount >= 10""")

        val result = replaceRuleDslBlock(fullText = original, ruleId = "a", newRuleDsl = replacement)

        assertEquals(expected = "# note\n$replacement", actual = result)
    }

    @Test
    fun `inner and trailing comments move above the new block once and the rule keeps its meaning`() {
        val original = """
            # file note
            rule "a" {
              # why the threshold is 5
              when
                code == "#5" and amount >= 5   # inline note
              then
                flag "hit"
            }
        """.trimIndent()
        val replacement = ruleText(id = "a", condition = """amount >= 10""")
        val expected = listOf("# file note", "# why the threshold is 5", "# inline note", replacement)
            .joinToString(separator = "\n")

        val firstEdit = replaceRuleDslBlock(fullText = original, ruleId = "a", newRuleDsl = replacement)
        val secondEdit = replaceRuleDslBlock(fullText = firstEdit, ruleId = "a", newRuleDsl = replacement)

        assertEquals(expected = expected, actual = firstEdit)
        assertEquals(expected = expected, actual = secondEdit, message = "A second edit must not duplicate comments")
        assertEquals(
            expected = Parser(input = replacement).parseRules(),
            actual = Parser(input = firstEdit).parseRules(),
        )
    }

    @Test
    fun `a hash after an escaped quote stays in the string and CRLF comments move without their carriage return`() {
        val original = """
            rule "a" {
              when
                code == "a\"#b"   # tail
              then
                flag "hit"
            }
        """.trimIndent().replace(oldValue = "\n", newValue = "\r\n")
        val replacement = ruleText(id = "a", condition = """amount >= 10""")

        val result = replaceRuleDslBlock(fullText = original, ruleId = "a", newRuleDsl = replacement)

        assertEquals(expected = "# tail\n$replacement", actual = result)
    }

    @Test
    fun `kept comments take the indentation of an indented rule header`() {
        val original = """
            |  rule "a" {
            |    # note
            |    when
            |      amount >= 5
            |    then
            |      flag "hit"
            |  }
        """.trimMargin()
        val replacement = ruleText(id = "a", condition = """amount >= 6""")

        val result = replaceRuleDslBlock(fullText = original, ruleId = "a", newRuleDsl = replacement)

        assertEquals(expected = "  # note\n  $replacement", actual = result)
    }

    /** The generator ends its text with a line break; the file keeps its own, so edits add no blank lines. */
    @Test
    fun `repeated edits with generated text keep the line break after the rule as it was`() {
        val original = ruleText(id = "a", condition = """amount >= 5""") + "\n"
        val generated = ruleText(id = "a", condition = """amount >= 10""") + "\n"

        val firstEdit = replaceRuleDslBlock(fullText = original, ruleId = "a", newRuleDsl = generated)
        val secondEdit = replaceRuleDslBlock(fullText = firstEdit, ruleId = "a", newRuleDsl = generated)

        assertEquals(expected = generated, actual = secondEdit)
    }

    @Test
    fun `replaces a plain rule body`() {
        val original = ruleText(id = "a", condition = """amount >= 5""")
        val replacement = ruleText(id = "a", condition = """amount >= 10""")

        val result = replaceRuleDslBlock(fullText = original, ruleId = "a", newRuleDsl = replacement)

        assertEquals(expected = replacement, actual = result)
    }

    @Test
    fun `replaces a rule whose body contains braces inside a regex literal`() {
        val original = ruleText(id = "iban", condition = """iban regex "^DE\d{18}$"""")
        val replacement = ruleText(id = "iban", condition = """iban regex "^AT\d{16}$"""")

        val result = replaceRuleDslBlock(fullText = original, ruleId = "iban", newRuleDsl = replacement)

        assertEquals(expected = replacement, actual = result)
        assertEquals(
            expected = 1,
            actual = Regex(pattern = """rule\s+"iban"""").findAll(input = result).count(),
            message = "The rule must be replaced, not duplicated",
        )
    }

    @Test
    fun `replaces only the targeted rule when several are present`() {
        val first = ruleText(id = "first", condition = """amount >= 1""")
        val second = ruleText(id = "second", condition = """iban regex "^DE\d{18}$"""")
        val third = ruleText(id = "third", condition = """amount >= 3""")
        val original = listOf(first, second, third).joinToString(separator = "\n\n")
        val replacement = ruleText(id = "second", condition = """amount >= 99""")

        val result = replaceRuleDslBlock(fullText = original, ruleId = "second", newRuleDsl = replacement)

        assertTrue(actual = result.contains(other = replacement))
        assertTrue(actual = result.contains(other = first), message = "First rule must be untouched")
        assertTrue(actual = result.contains(other = third), message = "Third rule must be untouched")
        assertTrue(actual = !result.contains(other = """^DE\d{18}$"""), message = "Old body must be gone")
    }

    @Test
    fun `ignores braces inside comments`() {
        val original = """
            rule "commented" {
              when
                amount >= 5   # note: not a } brace
              then
                flag "hit"
            }
        """.trimIndent()
        val replacement = ruleText(id = "commented", condition = """amount >= 6""")

        val result = replaceRuleDslBlock(fullText = original, ruleId = "commented", newRuleDsl = replacement)

        assertEquals(expected = "# note: not a } brace\n$replacement", actual = result)
    }

    @Test
    fun `appends when the rule is absent`() {
        val original = ruleText(id = "a", condition = """amount >= 5""")
        val addition = ruleText(id = "b", condition = """amount >= 6""")

        val result = replaceRuleDslBlock(fullText = original, ruleId = "b", newRuleDsl = addition)

        assertEquals(expected = "$original\n$addition", actual = result)
    }

    @Test
    fun `a header quoted in a comment before the rule is not taken for the rule`() {
        val comment = "# replaces the old rule \"a\" { which checked amount }"
        val original = comment + "\n" + ruleText(id = "a", condition = """amount >= 5""")
        val replacement = ruleText(id = "a", condition = """amount >= 6""")

        val result = replaceRuleDslBlock(fullText = original, ruleId = "a", newRuleDsl = replacement)

        assertEquals(expected = comment + "\n" + replacement, actual = result)
    }

    @Test
    fun `replaces a rule whose header spreads over tabs and newlines`() {
        val original = "rule\t\n" + """
            "a"
            {
              when
                amount >= 5
              then
                flag "hit"
            }
        """.trimIndent()
        val replacement = ruleText(id = "a", condition = """amount >= 6""")

        val result = replaceRuleDslBlock(fullText = original, ruleId = "a", newRuleDsl = replacement)

        assertEquals(expected = replacement, actual = result)
    }

    @Test
    fun `a rule whose block cannot be delimited is left alone rather than appended a second time`() {
        val broken = """
            rule "broken" {
              when
                amount >= 5
        """.trimIndent()

        val result = replaceRuleDslBlock(
            fullText = broken,
            ruleId = "broken",
            newRuleDsl = ruleText(id = "broken", condition = """amount >= 6"""),
        )

        assertEquals(expected = broken, actual = result)
    }

    @Test
    fun `unbalanced braces are reported as not found rather than corrupting text`() {
        val broken = """
            rule "broken" {
              when
                amount >= 5
        """.trimIndent()

        assertNull(actual = findRuleBlockRange(fullText = broken, ruleId = "broken"))
    }
}
