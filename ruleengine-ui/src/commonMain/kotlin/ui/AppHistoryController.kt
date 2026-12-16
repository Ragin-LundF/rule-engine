package ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/**
 * Lets the window hand Alt+← / Alt+→ to the editor's location history — the same split as
 * [AppSaveController]. At window level the keys work whatever has focus, also after a step removed the
 * focused control. The window passes them on *after* its content (`onKeyEvent`), so a focused text field
 * that moves the caret by word with Alt+arrow, as on macOS, keeps them.
 */
class AppHistoryController {

    /** Installed by the editor once it is composed. */
    var onBack: (() -> Unit)? = null
    var onForward: (() -> Unit)? = null

    /** Whether Back has somewhere to go; installed by the editor, reads snapshot state. */
    var canBack: () -> Boolean = { false }

    /** True when [event] was a history chord and has been handled, so the window consumes it. */
    fun handleKey(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown || !event.isAltPressed) {
            return false
        }
        if (event.isCtrlPressed || event.isMetaPressed || event.isShiftPressed) {
            return false
        }
        val handler = when (event.key) {
            Key.DirectionLeft -> onBack
            Key.DirectionRight -> onForward
            else -> null
        } ?: return false
        handler()
        return true
    }
}
