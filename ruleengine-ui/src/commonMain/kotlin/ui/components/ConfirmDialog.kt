package ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.min
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ui.BgElevated
import ui.BorderColor
import ui.TextPrimary
import ui.components.icons.WorkbenchIcons
import ui.theme.BrandColors
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.SurfaceDimens

/**
 * Modal question with up to three answers (C-27).
 *
 * Three because the questions this app needs to ask are rarely yes/no: "unsaved changes" is
 * save/discard/cancel, and a shared schema is save-there/copy-locally/cancel. Collapsing those to two
 * buttons would force the user to cancel and guess at a second route.
 *
 * [confirm] is the action that proceeds, [neutral] the safe alternative, and dismissing always means
 * "do nothing" — so an accidental click outside, Esc or the close icon never destroys work. The dialog sits
 * in its own window layer, so Esc reaches it before anything underneath.
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Cancel",
    neutralLabel: String? = null,
    onNeutral: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    /** Form fields between the message and the answers; a blank [message] is left out. */
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, scrimColor = BrandColors.BACKDROP),
    ) {
        val focus = remember { FocusRequester() }
        BoxWithConstraints {
            val width = min(a = SurfaceDimens.DIALOG_WIDTH, b = maxWidth * SurfaceDimens.DIALOG_MAX_FRACTION)
            Column(
                modifier = Modifier
                    .width(width = width)
                    .closeOnEsc(onDismiss = onDismiss)
                    .dialogSurface()
                    .padding(all = SurfaceDimens.DIALOG_PADDING + ControlDimens.BORDER),
            ) {
                DialogTitleRow(title = title, onClose = onDismiss, closeFocus = focus)
                Spacer(modifier = Modifier.height(height = ControlDimens.BLOCK_GAP))
                Column(verticalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP)) {
                    if (message.isNotBlank()) {
                        Text(text = message, style = WorkbenchType.body, color = TextPrimary)
                    }
                    content()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(
                            space = ControlDimens.ROW_GAP,
                            alignment = Alignment.End,
                        ),
                    ) {
                        SecondaryButton(text = dismissLabel, onClick = onDismiss, flat = true)
                        if (neutralLabel != null && onNeutral != null) {
                            SecondaryButton(text = neutralLabel, onClick = onNeutral)
                        }
                        PrimaryButton(text = confirmLabel, onClick = onConfirm, enabled = confirmEnabled)
                    }
                }
            }
            // Here, not beside `focus`: the requester is attached inside this subcomposition.
            LaunchedEffect(focus) { focus.requestFocus() }
        }
    }
}

/**
 * Esc dismisses before any child or the screen underneath sees it. The Close button takes focus when the
 * dialog opens, so the key reaches it without a click; the window's own Esc-means-back fallback is not wired
 * in UI tests.
 */
private fun Modifier.closeOnEsc(onDismiss: () -> Unit): Modifier {
    return onPreviewKeyEvent { event ->
        val esc = event.type == KeyEventType.KeyDown && event.key == Key.Escape
        if (esc) onDismiss()
        esc
    }
}

/** `dialog`: paper, 1 dp line border, 14 dp corners and the soft drop shadow beneath them. */
private fun Modifier.dialogSurface(): Modifier {
    val shape = RoundedCornerShape(size = SurfaceDimens.DIALOG_RADIUS)
    return this
        .dropShadow(
            shape = shape,
            shadow = Shadow(
                radius = SurfaceDimens.DIALOG_SHADOW_BLUR,
                color = BrandColors.DIALOG_SHADOW,
                offset = DpOffset.Zero.copy(y = SurfaceDimens.DIALOG_SHADOW_OFFSET_Y),
            ),
        )
        .clip(shape = shape)
        .background(color = BgElevated)
        .border(width = ControlDimens.BORDER, color = BorderColor, shape = shape)
}

/** `show()`: the title as h2 and a flat "Close" icon at the end. */
@Composable
private fun DialogTitleRow(title: String, onClose: () -> Unit, closeFocus: FocusRequester) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = WorkbenchType.h2,
            color = TextPrimary,
            modifier = Modifier
                .weight(weight = 1f)
                .semantics { heading() },
        )
        // Opening focuses the first control, like `showModal()`, so the first Tab stop shows its ring.
        TinyButton(
            text = "Close",
            onClick = onClose,
            icon = WorkbenchIcons.Close,
            modifier = Modifier.focusRequester(focusRequester = closeFocus),
        )
    }
}
