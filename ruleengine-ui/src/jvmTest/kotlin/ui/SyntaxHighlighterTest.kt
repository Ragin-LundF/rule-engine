package ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import ruleengine.core.errors.Severity
import ruleengine.core.errors.ValidationDiagnostic
import ruleengine.schema.ActionSchemaLoader
import ruleengine.schema.FieldSchemaLoader
import ui.dsl.annotateRule
import ui.theme.ThemeController
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val SCHEMA_TEXT = """
schema: transaction-v1
fields:
  purpose:
    type: text
    operators: [contains, equals]
  amount:
    type: decimal
    operators: [gte, lte]
""".trimIndent()

private val ACTIONS_TEXT = """
actions:
  label:
    argTypes: [string]
""".trimIndent()

/**
 * Characterization tests for the rule-DSL highlighter, which had none.
 *
 * They assert on the spans the builder emits rather than on colours by name, so they pin *which
 * token got which treatment* — the thing a refactor of the token loop could silently change.
 */
class SyntaxHighlighterTest {

    private val schema = FieldSchemaLoader.loadFromString(content = SCHEMA_TEXT, nameHint = "transaction-v1")
    private val actions = ActionSchemaLoader.loadFromString(content = ACTIONS_TEXT)

    private fun annotate(text: String, diagnostics: List<ValidationDiagnostic> = emptyList()): AnnotatedString {
        return annotateRule(text = text, schema = schema, actions = actions, diagnostics = diagnostics)
    }

    /** Every style whose range covers the first occurrence of [token]. */
    private fun stylesOn(annotated: AnnotatedString, token: String): List<SpanStyle> {
        val at = annotated.text.indexOf(token)
        require(at >= 0) { "'$token' not in ${annotated.text}" }
        return annotated.spanStyles.filter { at >= it.start && at < it.end }.map { it.item }
    }

    private fun colorOf(annotated: AnnotatedString, token: String): Color? {
        return stylesOn(annotated = annotated, token = token)
            .firstNotNullOfOrNull { it.color.takeIf { c -> c.alpha > 0f } }
    }

    @Test
    fun `empty text is returned unstyled`() {
        val result = annotateRule(text = "", schema = schema, actions = actions)

        assertEquals(expected = "", actual = result.text)
        assertTrue(actual = result.spanStyles.isEmpty())
    }

    @Test
    fun `the text is never altered, only annotated`() {
        val src = """
            rule "r" {
              when
                purpose contains "rent"
              then
                label "x"
            }
        """.trimIndent()

        assertEquals(expected = src, actual = annotate(text = src).text)
    }

    @Test
    fun `structure keywords, fields and actions each get their own colour`() {
        val result = annotate(text = """
            rule "r" {
              when
                purpose contains "rent"
              then
                label "x"
            }
        """.trimIndent())

        val keyword = colorOf(annotated = result, token = "rule")
        val field = colorOf(annotated = result, token = "purpose")
        val action = colorOf(annotated = result, token = "label")

        assertEquals(
            expected = keyword,
            actual = colorOf(annotated = result, token = "when"),
            message = "when is structure",
        )
        assertTrue(actual = keyword != field, message = "a keyword must not look like a field")
        assertTrue(actual = field != action, message = "a field must not look like an action")
    }

    @Test
    fun `else is coloured as structure, not as an action name`() {
        val result = annotate(
            text = """
                rule "r" {
                  when
                    purpose contains "rent"
                  then
                    label "x"
                  else
                    label "y"
                }
            """.trimIndent(),
        )

        assertEquals(
            expected = colorOf(annotated = result, token = "then"),
            actual = colorOf(annotated = result, token = "else"),
            message = "else is structure, like then",
        )
    }

    /**
     * `not_exists` starts with `not`, which is a logic word — so this checks it is read as one token and
     * coloured as the structure keyword it is, not as a negation followed by an identifier.
     */
    @Test
    fun `not_exists is coloured as structure, not as the logic word not`() {
        val result = annotate(
            text = """
                rule "r" {
                  when
                    purpose contains "rent"
                  then
                    label "x"
                  not_exists
                    label "y"
                }
            """.trimIndent(),
        )

        assertEquals(
            expected = colorOf(annotated = result, token = "then"),
            actual = colorOf(annotated = result, token = "not_exists"),
            message = "not_exists is structure, like then",
        )
    }

    @Test
    fun `named operators and logic words are distinguished from plain identifiers`() {
        val result = annotate(
            text = """
                rule "r" {
                  when
                    purpose contains "a"
                    and amount >= 5
                  then
                    label "x"
                }
            """.trimIndent(),
        )

        assertTrue(actual = colorOf(annotated = result, token = "contains") != null)
        assertTrue(
            actual = colorOf(annotated = result, token = "and") != colorOf(annotated = result, token = "contains"),
            message = "logic words are their own category",
        )
    }

    @Test
    fun `numbers share the value colour of strings`() {
        val result = annotate(text = """
            rule "r" {
              when
                amount >= 500
              then
                label "x"
            }
        """.trimIndent())

        assertEquals(
            expected = assertNotNull(actual = colorOf(annotated = result, token = "\"r\"")),
            actual = colorOf(annotated = result, token = "500"),
            message = "a number is a value, coloured like a string (design decision D-5)",
        )
    }

    /** The token holds the decoded value; the colour has to cover what was typed, quotes and escapes included. */
    @Test
    fun `a string with escapes is coloured up to its closing quote`() {
        val literal = """"a\"b\\""""
        val src = """
            rule "r" {
              when
                purpose equals $literal
              then
                label "x"
            }
        """.trimIndent()
        val result = annotate(text = src)

        val start = src.indexOf(literal)
        val stringSpan = result.spanStyles.single { span -> span.start == start }
        assertEquals(expected = start + literal.length, actual = stringSpan.end)
    }

    @Test
    fun `a comment is italic and muted to the end of its line`() {
        val src = """
            # a note
            rule "r" {
            }
        """.trimIndent()
        val result = annotate(text = src)

        val onComment = stylesOn(annotated = result, token = "# a note")
        assertTrue(actual = onComment.any { it.fontStyle == FontStyle.Italic }, message = "got: $onComment")
        // The rule keyword on the next line must be untouched by the comment span.
        assertTrue(actual = stylesOn(annotated = result, token = "rule").none { it.fontStyle == FontStyle.Italic })
    }

    /** A keyword inside a comment stays comment-coloured — the token pass skips commented offsets. */
    @Test
    fun `keywords inside a comment are not highlighted as keywords`() {
        val result = annotate(text = """
            # rule when then
            rule "r" {
            }
        """.trimIndent())

        val onCommented = stylesOn(annotated = result, token = "rule")
        assertTrue(actual = onCommented.all { it.fontStyle == FontStyle.Italic }, message = "got: $onCommented")
    }

    @Test
    fun `an unterminated comment runs to the end of the text`() {
        val src = """
            rule "r" {
            } # trailing
        """.trimIndent()
        val result = annotate(text = src)

        assertTrue(actual = stylesOn(annotated = result, token = "# trailing").any { it.fontStyle == FontStyle.Italic })
    }

    /** Half-written text is the normal state while typing, so a lexer failure must not escape. */
    @Test
    fun `text the lexer cannot read is returned rather than thrown`() {
        val result = annotate(text = "rule \"unterminated {{{ @@@")

        assertEquals(expected = "rule \"unterminated {{{ @@@", actual = result.text)
    }

    // ── diagnostic underlines ─────────────────────────────────────────────────

    @Test
    fun `a diagnostic with a position underlines from that column to end of line`() {
        val src = """
            rule "r" {
              when
                bad_field equals "x"
            }
        """.trimIndent()
        val result = annotate(
            text = src,
            diagnostics = listOf(
                ValidationDiagnostic(severity = Severity.ERROR, message = "unknown", line = 3, column = 5),
            ),
        )

        val underlines = result.spanStyles.filter { it.item.textDecoration == TextDecoration.Underline }
        assertEquals(expected = 1, actual = underlines.size)
        assertEquals(expected = src.indexOf("bad_field"), actual = underlines.single().start)
        assertEquals(expected = src.indexOf("\n}"), actual = underlines.single().end)
    }

    @Test
    fun `errors and warnings underline in different colours`() {
        val src = """
            rule "r" {
              when
                a equals "x"
            }
        """.trimIndent()
        val result = annotate(
            text = src,
            diagnostics = listOf(
                ValidationDiagnostic(severity = Severity.ERROR, message = "e", line = 1, column = 1),
                ValidationDiagnostic(severity = Severity.WARNING, message = "w", line = 2, column = 1),
            ),
        )

        val colors = result.spanStyles
            .filter { it.item.textDecoration == TextDecoration.Underline }
            .map { it.item.color }
        assertEquals(expected = 2, actual = colors.size)
        assertEquals(expected = 2, actual = colors.toSet().size, message = "severity must be visible in the colour")
    }

    @Test
    fun `a diagnostic with no line is skipped`() {
        val result = annotate(
            text = """
                rule "r" {
                }
            """.trimIndent(),
            diagnostics = listOf(ValidationDiagnostic(severity = Severity.ERROR, message = "no position")),
        )

        assertTrue(actual = result.spanStyles.none { it.item.textDecoration == TextDecoration.Underline })
    }

    /**
     * The highlighter bakes palette colours into its spans, so its output is theme-dependent.
     *
     * That is what makes it wrong to cache without the theme as a key: both editors `remember` this
     * result, and a snapshot read inside a remember block does not invalidate it. Switching theme
     * used to leave dark-mode token colours on a light background.
     */
    @Test
    fun `identifier colours differ between the light and dark palettes`() {
        val src = """
            rule "r" {
              when
                unknown_ident equals "x"
              then
                label "y"
            }
        """.trimIndent()
        val wasDark = ThemeController.isDark
        try {
            ThemeController.isDark = true
            val dark = colorOf(annotated = annotate(text = src), token = "unknown_ident")
            ThemeController.isDark = false
            val light = colorOf(annotated = annotate(text = src), token = "unknown_ident")

            assertTrue(actual = dark != light, message = "both were $dark — the cache key would not matter")
        } finally {
            ThemeController.isDark = wasDark
        }
    }

    @Test
    fun `a diagnostic pointing past the end of the text is skipped`() {
        val result = annotate(
            text = """
                rule "r" {
                }
            """.trimIndent(),
            diagnostics = listOf(
                ValidationDiagnostic(severity = Severity.ERROR, message = "e", line = 99, column = 1),
            ),
        )

        assertTrue(actual = result.spanStyles.none { it.item.textDecoration == TextDecoration.Underline })
    }

    @Test
    fun `every path segment, member, join alias and variable is coloured`() {
        val nested = FieldSchemaLoader.loadFromString(
            content = """
                schema: nested
                fields:
                  report:
                    type: object
                    fields:
                      income:
                        type: object
                        fields:
                          total:
                            type: decimal
                            operators: [gte]
                  items:
                    type: collection
                    fields:
                      qty:
                        type: integer
                        operators: [gte]
            """.trimIndent(),
            nameHint = "nested",
        )
        val result = annotateRule(
            text = $$"""
                report.income.total >= $min
                sum(items[qty > 1])
                joinByKey("k", sale: items.qty)
            """.trimIndent(),
            schema = nested,
            actions = actions,
        )

        val field = ui.ColorField
        listOf("report", "income", "total", "qty", "sale").forEach { name ->
            assertEquals(expected = field, actual = colorOf(annotated = result, token = name), message = name)
        }
        assertEquals(expected = ui.ColorKeyword, actual = colorOf(annotated = result, token = "\$min"))
        assertEquals(
            expected = FontWeight(650),
            actual = stylesOn(annotated = result, token = "\$min").firstNotNullOf { it.fontWeight },
        )
    }

    private val countSchema = FieldSchemaLoader.loadFromString(
        content = """
            schema: counts
            fields:
              items:
                type: collection
                fields:
                  count:
                    type: integer
                    operators: [gte]
        """.trimIndent(),
        nameHint = "counts",
    )

    private fun annotateCounts(text: String): AnnotatedString {
        return annotateRule(text = text, schema = countSchema, actions = actions)
    }

    private fun colourAt(annotated: AnnotatedString, offset: Int): Color? {
        return annotated.spanStyles
            .filter { offset >= it.start && offset < it.end }
            .firstNotNullOfOrNull { it.item.color.takeIf { c -> c.alpha > 0f } }
    }

    @Test
    fun `a member named like a function is a field in a path and a function when called`() {
        val text = "items.count >= 1 and count(items) >= 1"
        val result = annotateCounts(text = text)

        assertEquals(expected = ui.ColorField, actual = colourAt(annotated = result, offset = text.indexOf("count")))
        assertEquals(
            expected = ui.ColorOp,
            actual = colourAt(annotated = result, offset = text.lastIndexOf("count")),
        )
    }

    @Test
    fun `a field name inside a string or a comment is not coloured as a field`() {
        val text = """
            label "purpose" # purpose
            purpose contains "x"
        """.trimIndent()
        val result = annotate(text = text)

        val inString = text.indexOf("purpose")
        val inComment = text.indexOf("# purpose") + 2
        val asField = text.lastIndexOf("purpose")
        assertEquals(expected = ui.ColorString, actual = colourAt(annotated = result, offset = inString))
        assertEquals(expected = ui.TextMuted, actual = colourAt(annotated = result, offset = inComment))
        assertEquals(expected = ui.ColorField, actual = colourAt(annotated = result, offset = asField))
    }
}
