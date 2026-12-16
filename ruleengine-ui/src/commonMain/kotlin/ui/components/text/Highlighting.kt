package ui.components.text

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.ui.text.AnnotatedString

/**
 * Draws the span styles [annotate] gives the field's text over it, for a code editor's syntax highlighting.
 *
 * Only styles are added: the text, and so every offset the caret and the completions use, stays as typed. A span
 * reaching past the text (an annotator that is behind by a keystroke) is clipped.
 */
fun highlightedBy(annotate: (String) -> AnnotatedString): OutputTransformation {
    return OutputTransformation {
        val textLength = length
        annotate(asCharSequence().toString()).spanStyles.forEach { range ->
            val start = range.start.coerceIn(0, textLength)
            val end = range.end.coerceIn(start, textLength)
            if (start < end) addStyle(range.item, start, end)
        }
    }
}
