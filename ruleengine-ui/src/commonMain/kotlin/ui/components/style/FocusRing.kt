package ui.components.style

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import ui.PrimaryBlue
import ui.theme.dimens.ControlDimens

/**
 * `:focus-visible { outline: 2px solid var(--primary); outline-offset: -2px }`: a ring drawn inside the
 * bounds, over the content, while the focusable after this modifier has keyboard focus.
 *
 * A desktop clickable also takes focus on a mouse press, before it reports the press. Like the browser,
 * that focus shows no ring: the press is seen in the initial pass, ahead of the clickable taking focus.
 *
 * [color] departs from the prototype on purpose where `--primary` would vanish: on a primary fill in the light
 * theme the ring is almost the fill's colour, so primary buttons pass `TextOnPrimary`.
 */
@Composable
fun Modifier.focusRing(shape: Shape, color: Color = PrimaryBlue): Modifier {
    var pressing by remember { mutableStateOf(value = false) }
    var visible by remember { mutableStateOf(value = false) }
    val ring = if (visible) {
        Modifier.border(width = ControlDimens.FOCUS_RING, color = color, shape = shape)
    } else {
        Modifier
    }
    return this
        .pointerInput(key1 = Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pressing = true
                visible = false
                waitForUpOrCancellation(pass = PointerEventPass.Initial)
                pressing = false
            }
        }
        .onFocusChanged { state -> visible = state.isFocused && !pressing }
        .then(other = ring)
}
