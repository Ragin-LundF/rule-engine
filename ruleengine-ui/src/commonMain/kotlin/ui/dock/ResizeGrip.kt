package ui.dock

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import ui.components.PanelSplitter
import ui.components.WithTooltip
import ui.components.style.focusRing
import ui.theme.dimens.DockDimens

/**
 * The horizontal grip that resizes a panel's height, by pointer or keyboard.
 *
 * Shared by the dock (a grip on its top edge, so it grows upward) and the Code editor (a grip on its
 * bottom edge, so it grows downward). [onResize] always receives a positive delta for "taller".
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun ResizeGrip(
    name: String,
    tooltip: String,
    onResize: (Dp) -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    growsDownward: Boolean = false,
    onReset: (() -> Unit)? = null,
) {
    WithTooltip(text = tooltip, modifier = modifier) {
        PanelSplitter(
            orientation = Orientation.Vertical,
            // PanelSplitter reports dragging up as positive.
            onDrag = { delta -> onResize(if (growsDownward) -delta else delta) },
            onDraggingChange = onDraggingChange,
            onReset = onReset,
            thickness = DockDimens.GRIP_HEIGHT,
            modifier = Modifier
                .semantics { contentDescription = name }
                .focusRing(shape = RectangleShape)
                .onKeyEvent { event ->
                    resizeByKey(event = event, growsDownward = growsDownward, onResize = onResize, onReset = onReset)
                }
                .focusable(),
        )
    }
}

private fun resizeByKey(
    event: KeyEvent,
    growsDownward: Boolean,
    onResize: (Dp) -> Unit,
    onReset: (() -> Unit)?,
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    val growKey = if (growsDownward) Key.DirectionDown else Key.DirectionUp
    val shrinkKey = if (growsDownward) Key.DirectionUp else Key.DirectionDown
    when (event.key) {
        growKey -> onResize(DockDimens.GRIP_KEY_STEP)
        shrinkKey -> onResize(-DockDimens.GRIP_KEY_STEP)
        Key.Enter, Key.NumPadEnter, Key.MoveHome -> onReset?.invoke() ?: return false
        else -> return false
    }
    return true
}
