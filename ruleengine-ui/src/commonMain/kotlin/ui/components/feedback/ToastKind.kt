package ui.components.feedback

import androidx.compose.ui.graphics.Color
import ui.AccentGreen
import ui.AccentOrange
import ui.AccentRed
import ui.PrimaryBlue

/** What a toast reports; its colour is the toast's start rail (T-631). The message text always says it too. */
enum class ToastKind {
    INFO,
    SUCCESS,
    WARNING,
    ERROR,
    ;

    val color: Color
        get() = when (this) {
            INFO -> PrimaryBlue
            SUCCESS -> AccentGreen
            WARNING -> AccentOrange
            ERROR -> AccentRed
        }
}
