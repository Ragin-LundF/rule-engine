package ui.components.feedback

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The one message a [ToastHost] shows. A new message replaces the current one; no queue.
 *
 * [shownCount] counts every [show], so showing the same text twice still restarts the host's timer.
 */
@Stable
class ToastState {
    var message: String? by mutableStateOf(value = null)
        private set

    var shownCount: Int by mutableIntStateOf(value = 0)
        private set

    var kind: ToastKind by mutableStateOf(value = ToastKind.INFO)
        private set

    fun show(message: String, kind: ToastKind = ToastKind.INFO) {
        this.message = message
        this.kind = kind
        shownCount++
    }

    /** Clears the message shown as [shownCount]; a later [show] in the meantime keeps its own message. */
    fun dismiss(shownCount: Int) {
        if (shownCount == this.shownCount) {
            message = null
        }
    }
}
