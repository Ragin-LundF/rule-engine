package ui.components.text

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle

/**
 * DSL text that wraps between tokens (before `.` and `[`, after `(` and `/`) rather than inside a name, so a long
 * path keeps every character on screen in readable pieces.
 *
 * What leaves the text is always [text] exactly: a screen reader and the tests read it as one text, and with
 * [copyTo] the text is selectable and a copy hands the selected characters to [copyTo], without break hints.
 */
@Suppress("FunctionNaming")
@Composable
fun SeparatorWrappedText(
    text: AnnotatedString,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    copyTo: ((String) -> Unit)? = null,
) {
    val shown = remember(text) { SeparatorBreaks.hinted(text = text) }
    // Cleared after Text's own semantics are applied, so the node says the text without hints.
    val exact = Modifier.clearAndSetSemantics { this.text = text }
    if (copyTo == null) {
        Text(text = shown, style = style, color = color, modifier = modifier.then(other = exact))
        return
    }
    val clipboard = LocalClipboard.current
    val hintFree = remember(clipboard, copyTo, shown) {
        HintFreeClipboard(inner = clipboard, copyTo = copyTo, hinted = shown.length != text.length)
    }
    CompositionLocalProvider(LocalClipboard provides hintFree) {
        SelectionContainer(modifier = modifier) {
            Text(text = shown, style = style, color = color, modifier = exact)
        }
    }
}

/** [SeparatorWrappedText] for plain text. */
@Suppress("FunctionNaming")
@Composable
fun SeparatorWrappedText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    copyTo: ((String) -> Unit)? = null,
) {
    SeparatorWrappedText(
        text = AnnotatedString(text = text),
        style = style,
        modifier = modifier,
        color = color,
        copyTo = copyTo,
    )
}
