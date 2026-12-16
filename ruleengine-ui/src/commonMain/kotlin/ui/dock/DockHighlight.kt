package ui.dock

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import ui.theme.BrandColors

/**
 * Why a stretch of the previewed file is marked.
 *
 * Context and focus mark whole *lines* (see [activeLines]); only the occurrence is a coloured run of text.
 */
enum class DockHighlightKind {
    /** The region the selection lives in: the open rule's block, or the selected declaration. */
    CONTEXT,

    /** The row the selection points at, inside the context. It may span several lines when the author wrapped it. */
    FOCUS,

    /**
     * The exact part the selection drilled into — one source of a keyed sum, one argument — inside the focus
     * row: the design's `mark`. Placed by token range, so of two identical sources only the selected one is
     * marked.
     */
    OCCURRENCE,
}

/** A stretch of the previewed file to mark, as a character range into that file. */
data class DockHighlight(val range: IntRange, val kind: DockHighlightKind)

/**
 * Lays the [DockHighlightKind.OCCURRENCE] marks over an already syntax-coloured string.
 *
 * Additive: the syntax spans are kept, and the mark's background goes under them. The mark's own ink is laid
 * over every coloured span inside it, because the dark theme's pale syntax colours are unreadable on the light
 * `mark`; a span that starts later wins its characters' colour, so one ink span over the whole range would lose.
 *
 * Ranges are clamped rather than trusted: they are computed from a *generated* file, and the state that
 * generated it can change between the two. A stale range is a wrong highlight; an out-of-bounds one
 * would be a crash in the middle of typing.
 */
internal fun AnnotatedString.withDockHighlights(
    highlights: List<DockHighlight>,
    markColor: Color = BrandColors.MARK_BG,
    inkColor: Color = BrandColors.MARK_INK,
): AnnotatedString {
    val marks = highlights.filter { highlight -> highlight.kind == DockHighlightKind.OCCURRENCE }
    if (marks.isEmpty() || isEmpty()) return this

    val builder = AnnotatedString.Builder(text = this)
    marks.forEach { mark ->
        val start = mark.range.first.coerceIn(minimumValue = 0, maximumValue = length)
        val end = (mark.range.last + 1).coerceIn(minimumValue = 0, maximumValue = length)
        if (end > start) {
            builder.addStyle(style = SpanStyle(background = markColor, color = inkColor), start = start, end = end)
            inkOver(builder = builder, ink = inkColor, start = start, end = end)
        }
    }
    return builder.toAnnotatedString()
}

private fun AnnotatedString.inkOver(builder: AnnotatedString.Builder, ink: Color, start: Int, end: Int) {
    spanStyles
        .filter { span -> span.item.color.isSpecified && span.start < end && span.end > start }
        .forEach { span ->
            builder.addStyle(
                style = SpanStyle(color = ink),
                start = maxOf(a = span.start, b = start),
                end = minOf(a = span.end, b = end),
            )
        }
}

/**
 * The 0-based lines to mark full width: every line the focus row covers, or — with no row selected — the first
 * line of the context, so the open rule's header is the active line. [lineStarts] are the offsets where each line
 * of the previewed text begins.
 */
internal fun activeLines(lineStarts: List<Int>, highlights: List<DockHighlight>): Set<Int> {
    val focus = highlights.filter { highlight -> highlight.kind == DockHighlightKind.FOCUS }
    if (focus.isNotEmpty()) {
        return focus.flatMap { highlight ->
            lineOf(lineStarts = lineStarts, offset = highlight.range.first)..
                lineOf(lineStarts = lineStarts, offset = highlight.range.last)
        }.toSet()
    }
    val context = highlights.firstOrNull { highlight -> highlight.kind == DockHighlightKind.CONTEXT }
    return setOfNotNull(context?.let { lineOf(lineStarts = lineStarts, offset = it.range.first) })
}

/** The offset where each line of [text] begins. */
internal fun lineStartsOf(text: String): List<Int> {
    return buildList {
        add(element = 0)
        text.forEachIndexed { index, char -> if (char == '\n') add(element = index + 1) }
    }
}

private fun lineOf(lineStarts: List<Int>, offset: Int): Int {
    val found = lineStarts.binarySearch(element = offset.coerceAtLeast(minimumValue = 0))
    return if (found >= 0) found else -found - 2
}
