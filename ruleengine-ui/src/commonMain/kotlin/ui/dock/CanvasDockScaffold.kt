package ui.dock

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import ui.theme.LocalWindowSize
import ui.theme.dimens.DockDimens
import ui.theme.dimens.PanelDimens
import ui.theme.dimens.ResponsiveDimens

/**
 * A canvas with a resizable reference dock beneath it.
 *
 * Lives inside the centre panel rather than in the shell's `bottomBar`, and that placement is the
 * design. `BoxWithConstraints` here gives the dock's clamp the available height *exactly*; in the shell
 * it would have to be inferred by subtracting the unknown intrinsic heights of the top bar, the
 * diagnostics section and the status bar, and a dock that got it wrong would push the status bar off
 * the bottom of the window. A shell-level dock would also span under the icon rail and the Inspector,
 * when what it previews is the centre panel's own file.
 *
 * **Two clamps, and only one is remembered.** [dockHeight] is the preview's height, the bar not counted. It is
 * what the reader asked for and is what gets persisted. What is rendered is that capped by whatever is left
 * once the canvas keeps [MIN_CANVAS_HEIGHT], and by the viewport cap (34 % of the window) — so shrinking the
 * window borrows height from the dock and growing it again gives the height back, rather than a small window
 * quietly overwriting a preference set on a large one.
 * The cap travels out through [onDockResize] as `available`, so a drag cannot run past a limit the
 * layout is already enforcing and leave the grip stranded away from the edge it is moving.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun CanvasDockScaffold(
    expanded: Boolean,
    dockHeight: Dp,
    modifier: Modifier = Modifier,
    /**
     * Called with the drag delta and the tallest the dock may currently be.
     *
     * Null means the dock is not resizable — which is the case while it is collapsed, because a grip
     * that silently refuses to move is worse than no grip at all.
     */
    onDockResize: ((delta: Dp, available: Dp) -> Unit)? = null,
    /** Double-clicking the grip, or Enter / Home on it, goes back to the default height. */
    onDockResetHeight: (() -> Unit)? = null,
    /** A long-expression rule keeps the canvas for its sources: the preview cap drops to 22 % of a short window. */
    longExpression: Boolean = false,
    dock: @Composable () -> Unit,
    canvas: @Composable () -> Unit,
) {
    val cap = ResponsiveDimens.dockMaxHeight(window = LocalWindowSize.current, longExpression = longExpression)
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // The preview's own height: the bar and its border are on top of it.
        val ceiling = (maxHeight - MIN_CANVAS_HEIGHT - DockDimens.COLLAPSED_HEIGHT)
            .coerceAtLeast(minimumValue = PanelDimens.SPACE_0)
            .coerceAtMost(maximumValue = cap)
        val requested = dockHeight.coerceAtMost(maximumValue = ceiling)

        // Animated except while dragging, exactly as the right panel is: animating a drag leaves the
        // panel a frame behind the pointer, which feels like the grip has come loose from the edge.
        var dragging by remember { mutableStateOf(value = false) }
        val animated by animateDpAsState(targetValue = requested)
        val effective = if (dragging) requested else animated
        var dockHeightPx by remember { mutableStateOf(value = 0) }

        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxWidth().weight(weight = 1f)) {
                canvas()
            }
            // The dock is its bar plus a preview of exactly [effective]; collapsed, the bar alone.
            Box(modifier = Modifier.fillMaxWidth().onSizeChanged { size -> dockHeightPx = size.height }) {
                CompositionLocalProvider(LocalDockPreviewHeight provides effective) {
                    dock()
                }
            }
        }
        if (expanded && onDockResize != null) {
            // Over the dock's top border, half in the canvas (`.grip`). A child outside its parent's bounds
            // gets no pointer events, so the grip is laid over the whole scaffold instead of inside the dock.
            ResizeGrip(
                name = GRIP_NAME,
                tooltip = GRIP_TOOLTIP,
                onResize = { delta -> onDockResize(delta, ceiling) },
                onDraggingChange = { active -> dragging = active },
                onReset = onDockResetHeight,
                modifier = Modifier
                    .align(alignment = Alignment.BottomStart)
                    .offset {
                        val straddle = (DockDimens.GRIP_HEIGHT + DockDimens.GRIP_OFFSET).roundToPx()
                        IntOffset(x = 0, y = -dockHeightPx + straddle)
                    },
            )
        }
    }
}

internal const val GRIP_NAME = "Resize dock"
private const val GRIP_TOOLTIP = "Drag or press Up / Down to resize · double-click or Enter to reset"

/**
 * The least the canvas may be squeezed to.
 *
 * Below this the canvas stops being the work and the dock stops being reference material.
 */
internal val MIN_CANVAS_HEIGHT: Dp = PanelDimens.MIN_CANVAS_HEIGHT
