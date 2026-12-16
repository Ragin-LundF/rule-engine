package ui.editor

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Puts the caret where an unfocused text field is pressed with the primary button, and only then lets it focus.
 *
 * A text field gaining focus scrolls the caret it is composed with into view. After Visual wrote the text that caret
 * is at 0, so the first click into a scrolled-down editor jumped to the top. The press is taken here in the
 * `Initial` pass, ahead of the field: [onCaret] stores the caret and must focus the field once the new caret is
 * composed, so the focus scroll finds it already in view. The cost: that first press starts no drag selection.
 */
internal fun Modifier.caretAtFirstPress(
    isFocused: () -> Boolean,
    offsetAt: (Offset) -> Int?,
    onCaret: (Int) -> Unit,
): Modifier {
    return pointerInput(key1 = Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val press = event.changes.firstOrNull()
                    ?.takeIf { event.type == PointerEventType.Press && event.buttons.isPrimaryPressed }
                val offset = press?.takeUnless { isFocused() }?.let { change -> offsetAt(change.position) }
                if (press != null && offset != null) {
                    press.consume()
                    onCaret(offset)
                }
            }
        }
    }
}
