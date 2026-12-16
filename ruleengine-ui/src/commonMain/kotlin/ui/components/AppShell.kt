package ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import ui.Bg
import ui.BgSurface
import ui.BorderColor
import ui.theme.BrandColors
import ui.theme.LocalWindowSize
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ResponsiveDimens
import ui.theme.dimens.ShellDimens

/**
 * Full workbench shell layout:
 * TopToolbar / (iconRail | centerContent | rightPanel) / BottomStatusBar
 *
 * All panel slots are optional — pass empty composables for unused slots. The columns are flush (C-06,
 * design-tokens §5): no gaps, no corners, a 1 dp line before the right panel, which counts it in
 * [rightPanelWidth]. The rail draws its own end line. In a narrow window (≤ 1140 dp) the open right panel
 * overlays the centre instead of narrowing it (design-tokens §4.8).
 *
 * Provides [LocalWindowSize] to everything inside it: the shell fills the window, so its constraints are the
 * window content size the breakpoints are measured against.
 */
@Composable
fun WorkbenchShell(
    topBar: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit,
    iconRail: @Composable () -> Unit,
    centerContent: @Composable () -> Unit,
    rightPanel: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * The right panel's width for a window size. A function rather than a value: the shell is what knows
     * the window, and calling it again on every drag delta reads the caller's current width, not the one
     * from the last composition.
     */
    rightPanelWidth: (window: DpSize) -> Dp = { window -> ResponsiveDimens.asideWidth(window = window) },
    /**
     * Whether the panel may overlay the centre in a narrow window (≤ 1140 dp). A closed panel's strip
     * stays beside the centre instead, so it never covers the centre's edge.
     */
    rightPanelMayOverlay: Boolean = true,
    /**
     * Called with the new width, in dp, on each drag step when the right panel is resizable.
     *
     * Null means it is not — a collapsed panel has one correct width, and offering a handle that
     * silently refuses to move is worse than offering none.
     */
    onRightPanelResize: ((Dp) -> Unit)? = null,
) {
    var dragging by remember { mutableStateOf(value = false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(color = Bg),
    ) {
        val window = DpSize(width = maxWidth, height = maxHeight)
        val targetWidth = rightPanelWidth(window)
        // Animated only when something else changes the width — opening, closing, a restored preference.
        // Animating a drag makes the panel lag a frame behind the pointer, which feels like the handle has
        // come loose from the edge it is moving.
        val animatedWidth by animateDpAsState(targetValue = targetWidth)
        val effectiveWidth = if (dragging) targetWidth else animatedWidth
        // Still an overlay while a closing panel shrinks, or the centre would jump to make room for it.
        val overlay = ResponsiveDimens.isNarrow(window = window) &&
            (rightPanelMayOverlay || animatedWidth > targetWidth)

        CompositionLocalProvider(LocalWindowSize provides window) {
            Column(modifier = Modifier.fillMaxSize()) {
                topBar()
                Box(
                    modifier = Modifier
                        .weight(weight = 1f)
                        .fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        iconRail()
                        Box(
                            modifier = Modifier
                                .weight(weight = 1f)
                                .fillMaxHeight()
                                .background(color = BgSurface),
                        ) {
                            centerContent()
                        }
                        if (!overlay) {
                            Spacer(modifier = Modifier.width(width = effectiveWidth))
                        }
                    }
                    // Always this one node, beside or over the centre, so crossing 1140 dp keeps the panel's state.
                    RightColumn(
                        width = effectiveWidth,
                        overlay = overlay,
                        modifier = Modifier.align(alignment = Alignment.CenterEnd),
                        content = rightPanel,
                    )
                    if (onRightPanelResize != null) {
                        // Over the line rather than beside it: a flush layout has no gap to hold the grip, so
                        // the track straddles the line, half over each column.
                        PanelSplitter(
                            orientation = Orientation.Horizontal,
                            onDrag = { delta -> onRightPanelResize(rightPanelWidth(window) + delta) },
                            onDraggingChange = { active -> dragging = active },
                            modifier = Modifier
                                .align(alignment = Alignment.CenterEnd)
                                .padding(end = gripEndPadding(panelWidth = effectiveWidth)),
                        )
                    }
                }
                bottomBar()
            }
        }
    }
}

/** The right panel and its 1 dp start line; at ≤ 1140 dp it floats over the centre with the overlay shadow. */
@Composable
private fun RightColumn(width: Dp, overlay: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    Row(
        modifier = modifier
            .fillMaxHeight()
            .width(width = width)
            .then(other = if (overlay) Modifier.overlayShadow() else Modifier)
            .background(color = BgSurface),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(width = ControlDimens.BORDER)
                .background(color = BorderColor),
        )
        Box(modifier = Modifier.weight(weight = 1f).fillMaxHeight()) {
            content()
        }
    }
}

/** `aside { box-shadow: -10px 0 30px #17204222 }` at ≤ 1140. */
private fun Modifier.overlayShadow(): Modifier {
    return dropShadow(
        shape = RectangleShape,
        shadow = Shadow(
            radius = ShellDimens.ASIDE_OVERLAY_SHADOW_BLUR,
            color = BrandColors.OVERLAY_SHADOW,
            offset = DpOffset(x = ShellDimens.ASIDE_OVERLAY_SHADOW_OFFSET_X, y = Dp(value = 0f)),
        ),
    )
}

/** The grip straddles the panel's start line; never negative, which `padding` would reject. */
private fun gripEndPadding(panelWidth: Dp): Dp {
    return (panelWidth - (THICKNESS + ControlDimens.BORDER) / 2).coerceAtLeast(minimumValue = Dp(value = 0f))
}
