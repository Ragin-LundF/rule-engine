package ui.components.text

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString

/**
 * Line-break hints for DSL text. The line breaker never breaks inside `ledger.sales.byMonth[month in x]`, so a
 * long path broke anywhere, letter by letter. A zero-width space marks where it may break: before `.` and `[`,
 * after `(` and `/`. The hints exist only on screen; [stripped] takes them out of anything copied.
 */
internal object SeparatorBreaks {

    const val HINT = '\u200B'

    /**
     * [text] with hints, its styles kept on the same characters. A text that already holds a zero-width space
     * gets none, so [stripped] can never remove a character the text really has.
     */
    fun hinted(text: AnnotatedString): AnnotatedString {
        if (text.text.contains(char = HINT)) {
            return text
        }
        val breaks = (1 until text.length).filter { index -> breaksBefore(text = text.text, index = index) }
        if (breaks.isEmpty()) {
            return text
        }
        return buildAnnotatedString {
            var start = 0
            breaks.forEach { index ->
                append(text = text, start = start, end = index)
                append(char = HINT)
                start = index
            }
            append(text = text, start = start, end = text.length)
        }
    }

    fun stripped(text: String): String {
        return text.replace(oldValue = HINT.toString(), newValue = "")
    }

    private fun breaksBefore(text: String, index: Int): Boolean {
        // Not inside a number: `0.075` must not wrap as `0` / `.075`.
        val dot = text[index] == '.' && !text[index - 1].isDigit()
        return dot || text[index] == '[' || text[index - 1] == '(' || text[index - 1] == '/'
    }
}
