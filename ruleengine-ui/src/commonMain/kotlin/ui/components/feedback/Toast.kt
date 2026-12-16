package ui.components.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import ui.BgSurface
import ui.TextPrimary
import ui.components.accentRail
import ui.theme.WorkbenchType
import ui.theme.dimens.SurfaceDimens

/**
 * The toast (`#toast` / `note()` in the prototype): [state]'s message in ink on paper, gone after
 * [SurfaceDimens.TOAST_DURATION_MILLIS]. A new message restarts the timer.
 *
 * The caller places it (bottom centre, [SurfaceDimens.TOAST_BOTTOM] above the window edge). It is marked as a
 * polite live region and stays composed while empty, like the prototype's `role="status"` element. Compose
 * Desktop does not announce live regions yet; the status bar keeps the reason for screen readers. Nothing in
 * it is focusable and it takes no pointer input: it never takes focus from what the user is editing, and
 * clicks reach what lies under it.
 */
@Suppress("FunctionNaming")
@Composable
fun ToastHost(state: ToastState, modifier: Modifier = Modifier) {
    LaunchedEffect(key1 = state.shownCount) {
        if (state.message != null) {
            // Captured, so a timer ending in the frame a new message arrives cannot clear the new one.
            val shown = state.shownCount
            delay(timeMillis = SurfaceDimens.TOAST_DURATION_MILLIS)
            state.dismiss(shownCount = shown)
        }
    }
    Box(modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        val message = state.message ?: return@Box
        Text(
            text = message,
            style = WorkbenchType.body,
            color = BgSurface,
            modifier = Modifier
                .accentRail(color = state.kind.color, shape = RoundedCornerShape(size = SurfaceDimens.TOAST_RADIUS))
                .background(color = TextPrimary, shape = RoundedCornerShape(size = SurfaceDimens.TOAST_RADIUS))
                .padding(horizontal = SurfaceDimens.TOAST_PADDING_H, vertical = SurfaceDimens.TOAST_PADDING_V),
        )
    }
}
