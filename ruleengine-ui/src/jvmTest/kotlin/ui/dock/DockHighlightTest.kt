package ui.dock

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The occurrence mark is the only coloured run of text in the dock: it stacks with the syntax colours, and
 * the lines around it are marked by [activeLines] instead.
 */
class DockHighlightTest {

    private val mark = Color(color = 0xFF112233)
    private val ink = Color(color = 0xFF445566)

    private fun marked(source: AnnotatedString, vararg highlights: DockHighlight): AnnotatedString {
        return source.withDockHighlights(highlights = highlights.toList(), markColor = mark, inkColor = ink)
    }

    private fun markSpan(text: AnnotatedString) = text.spanStyles.first { span -> span.item.background == mark }

    private fun occurrence(range: IntRange) = DockHighlight(range = range, kind = DockHighlightKind.OCCURRENCE)

    @Test
    fun `a mark gets its background and its ink over a syntax colour`() {
        val source = buildAnnotatedString {
            withStyle(style = SpanStyle(color = Color.Red)) { append("rule") }
            append(" x")
        }

        val result = marked(source, occurrence(range = 0..3))

        val backgrounds = result.spanStyles.filter { span -> span.item.background == mark }
        assertEquals(expected = listOf(0 to 4), actual = backgrounds.map { span -> span.start to span.end })
        // The syntax span is kept, and the ink is laid over it: a span that starts later wins its characters.
        val inks = result.spanStyles.filter { span -> span.item.color == ink }
        assertTrue(actual = inks.any { span -> span.start == 0 && span.end == 4 })
        assertEquals(expected = source.text, actual = result.text)
    }

    @Test
    fun `context and focus add no coloured run, they are lines`() {
        val source = AnnotatedString(text = "abcdef")

        val result = marked(
            source,
            DockHighlight(range = 0..5, kind = DockHighlightKind.CONTEXT),
            DockHighlight(range = 1..2, kind = DockHighlightKind.FOCUS),
        )

        assertEquals(expected = source, actual = result)
    }

    @Test
    fun `a range past the end is clamped, a negative start too, and an empty range marks nothing`() {
        val source = AnnotatedString(text = "short")

        val past = markSpan(marked(source, occurrence(range = 2..9_999)))
        assertEquals(expected = 2 to source.text.length, actual = past.start to past.end)

        val before = markSpan(marked(source, occurrence(range = -20..2)))
        assertEquals(expected = 0 to 3, actual = before.start to before.end)

        val empty = marked(source, occurrence(range = IntRange(start = 2, endInclusive = 1)))
        assertTrue(actual = empty.spanStyles.isEmpty())
    }

    private val file = """
        rule a {
          when
            x > 1
              and y
          then
        }
    """.trimIndent()
    private val starts = lineStartsOf(text = file)

    @Test
    fun `the focus row's lines are active, however many it spans`() {
        val row = file.indexOf(string = "x > 1")..file.indexOf(string = "y")

        val active = activeLines(
            lineStarts = starts,
            highlights = listOf(
                DockHighlight(range = 0..file.lastIndex, kind = DockHighlightKind.CONTEXT),
                DockHighlight(range = row, kind = DockHighlightKind.FOCUS),
            ),
        )

        assertEquals(expected = setOf(2, 3), actual = active)
    }

    @Test
    fun `with no row selected the open rule's first line is active`() {
        val active = activeLines(
            lineStarts = starts,
            highlights = listOf(DockHighlight(range = 0..file.lastIndex, kind = DockHighlightKind.CONTEXT)),
        )

        assertEquals(expected = setOf(0), actual = active)
        assertTrue(actual = activeLines(lineStarts = starts, highlights = emptyList()).isEmpty())
    }
}
