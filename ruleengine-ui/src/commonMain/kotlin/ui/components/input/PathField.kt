package ui.components.input

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ui.TextSecondary
import ui.components.SecondaryButton
import ui.components.WithTooltip
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens

/**
 * A file path: typed, or chosen from a dialog.
 *
 * **Typing stays first.** A path in a manifest is often one that does not exist yet — the saver creates
 * `rules/` and `schemas/` — and a dialog cannot offer a file nobody has written. So the text box is the
 * control and [onChoose] is a convenience beside it, never a replacement.
 *
 * [chooseDisabledReason] is the whole reason this is not just a button. A manifest path is relative to
 * the manifest file, so a project that has never been saved has no location for a chosen path to be
 * relative to — and a dialog that returned an absolute path would write something that stops resolving
 * the moment the project moves. Rather than silently doing that, the button greys out, says why on
 * hover, and says why again under the field: a disabled control with no reason is indistinguishable from
 * a broken one, and the hover text alone is invisible to anyone who does not think to hover.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun PathField(
    label: String,
    value: String,
    placeholder: String,
    enabled: Boolean,
    /** Puts the label beside the control rather than over it — see `InspectorTextField`. */
    wide: Boolean,
    /** Called on Enter or focus loss, never per keystroke — see [CommitTextField]. */
    onCommit: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Opens the platform dialog. Null hides the button, for a caller with no picker to offer. */
    onChoose: (() -> Unit)? = null,
    /** Non-null greys the button out and becomes both its hover text and the line under the field. */
    chooseDisabledReason: String? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = ControlDimens.FIELD_MARGIN_V),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.LABEL_GAP),
    ) {
        if (wide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP),
            ) {
                FieldLabel(text = label, gutter = true)
                CommitTextField(
                    value = value,
                    placeholder = placeholder,
                    onCommit = onCommit,
                    readOnly = !enabled,
                    modifier = Modifier.weight(weight = 1f),
                )
                ChooseButton(onChoose = onChoose, enabled = enabled, reason = chooseDisabledReason)
            }
        } else {
            FieldLabel(text = label)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
            ) {
                CommitTextField(
                    value = value,
                    placeholder = placeholder,
                    onCommit = onCommit,
                    readOnly = !enabled,
                    modifier = Modifier.weight(weight = 1f),
                )
                ChooseButton(onChoose = onChoose, enabled = enabled, reason = chooseDisabledReason)
            }
        }
        if (onChoose != null && chooseDisabledReason != null) {
            Text(text = chooseDisabledReason, style = WorkbenchType.small, color = TextSecondary)
        }
    }
}

/**
 * The `Choose…` button, disabled with its reason on hover.
 *
 * Disabled rather than hidden, for the reason `OrderedListEditor.IconAction` already records: a control
 * that disappears leaves the reader working out whether the gesture is impossible or they mis-aimed.
 */
@Suppress("FunctionNaming")
@Composable
internal fun ChooseButton(onChoose: (() -> Unit)?, enabled: Boolean, reason: String?) {
    val choose = onChoose ?: return
    val button = @Composable {
        SecondaryButton(text = "Choose…", onClick = choose, enabled = enabled && reason == null)
    }
    if (reason == null) {
        button()
        return
    }
    WithTooltip(text = reason, modifier = Modifier) { button() }
}
