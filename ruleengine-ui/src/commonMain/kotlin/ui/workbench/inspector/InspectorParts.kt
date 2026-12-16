package ui.workbench.inspector

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import ui.AccentOrange
import ui.BgElevated
import ui.BorderColor
import ui.PrimaryBlue
import ui.TextMuted
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.components.row.PlainTextField
import ui.components.AccentTile
import ui.components.SecondaryButton
import ui.components.TinyButton
import ui.components.icons.WorkbenchIcons
import ui.components.input.FieldLabel
import ui.components.style.focusRing
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens

/**
 * The pieces every inspector is built from.
 *
 * Shared so the four of them read as one panel rather than four. Each group is separated by a rule and
 * real space: the panel is a stack of unrelated concerns — identity, type, operators, usage — and at
 * ordinary spacing they read as one long form, which is the wrong reading.
 */

/** The inspected thing's name and what kind of thing it is. */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorHeading(title: String, kind: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
    ) {
        // Ellipsized, and it must be: at 260dp a dotted member path is wider than the panel, and the
        // badge would otherwise be pushed out of it. The full path is in the crumb trail above.
        Text(
            text = title,
            style = MaterialTheme.typography.subtitle1.copy(fontFamily = FontFamily.Monospace),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(weight = 1f),
        )
        Text(
            text = kind,
            style = MaterialTheme.typography.caption,
            color = PrimaryBlue,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .clip(shape = RoundedCornerShape(percent = 50))
                .background(color = PrimaryBlue.copy(alpha = CHIP_ALPHA))
                .padding(horizontal = ControlDimens.TAG_PADDING_H, vertical = ControlDimens.TAG_PADDING_V),
        )
    }
}

/** A group heading with a tile in the [kind] colour, and a rule above it so the break reads as deliberate. */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorGroup(kind: InspectorKind, title: String, note: String? = null) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Divider(
            color = BorderColor,
            thickness = ControlDimens.BORDER,
            modifier = Modifier.fillMaxWidth().padding(top = ControlDimens.PAD, bottom = ControlDimens.CONTROL_GAP),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = ControlDimens.TAG_GAP),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
        ) {
            AccentTile(icon = kind.icon, color = kind.color, soft = kind.soft, size = ControlDimens.ICON_SMALL)
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.caption.copy(fontWeight = FontWeight.Bold),
                color = TextMuted,
            )
            note?.let { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.caption,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * A labelled text field.
 *
 * [wide] moves the label beside its control instead of over it, which is what the extra width is
 * actually good for: fewer lines, rather than looser ones.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun InspectorTextField(
    label: String,
    value: String,
    placeholder: String,
    enabled: Boolean,
    wide: Boolean,
    onValueChange: (String) -> Unit,
) {
    if (wide) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = ControlDimens.FIELD_MARGIN_V),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP),
        ) {
            FieldLabel(text = label, gutter = true)
            PlainTextField(
                value = value,
                placeholder = placeholder,
                onValueChange = onValueChange,
                readOnly = !enabled,
                modifier = Modifier.weight(weight = 1f),
            )
        }
        return
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = ControlDimens.FIELD_MARGIN_V),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.LABEL_GAP),
    ) {
        FieldLabel(text = label)
        PlainTextField(
            value = value,
            placeholder = placeholder,
            onValueChange = onValueChange,
            readOnly = !enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The line under a control that says why it is there, or what is wrong. */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorNote(text: String, warning: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.caption,
        color = if (warning) AccentOrange else TextSecondary,
        modifier = Modifier.fillMaxWidth().padding(bottom = ControlDimens.TAG_GAP),
    )
}

/** A chip that moves the selection deeper — a member, an argument, a rule file. */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorDrillChip(
    label: String,
    note: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .clip(shape = ROW_SHAPE)
            .background(color = BgElevated)
            .border(width = ControlDimens.BORDER, color = BorderColor, shape = ROW_SHAPE)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = ControlDimens.CONTROL_GAP, vertical = ControlDimens.LINK_PADDING_V),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.LINK_PADDING_H),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.caption.copy(fontFamily = FontFamily.Monospace),
            color = if (enabled) TextPrimary else TextMuted,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = note,
            style = MaterialTheme.typography.caption,
            color = TextMuted,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** A dashed add button, matching the Builder's `TinyButton`. */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorAddButton(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.caption,
        color = PrimaryBlue,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .padding(top = ControlDimens.INSPECTOR_ADD_GAP)
            .clip(shape = ROW_SHAPE)
            .border(
                width = ControlDimens.BORDER,
                color = PrimaryBlue.copy(alpha = BORDER_ALPHA),
                shape = ROW_SHAPE,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = ControlDimens.CONTROL_GAP, vertical = ControlDimens.LINK_PADDING_V),
    )
}

/** C-34 header: h2 "Inspector" and the close button that collapses the right panel. */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorHeader(onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ControlDimens.PAD, top = ControlDimens.PAD, end = ControlDimens.PAD),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Inspector",
            style = WorkbenchType.h2,
            color = TextPrimary,
            modifier = Modifier.weight(weight = 1f).semantics { heading() },
        )
        TinyButton(text = "Close Inspector", icon = WorkbenchIcons.Close, onClick = onClose)
    }
}

/** "Show usages" / "Hide usages", and the rules behind the count when open. Nothing when no rule is named. */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorUsageList(readers: List<String>) {
    if (readers.isEmpty()) return
    var shown by remember(readers) { mutableStateOf(value = false) }
    SecondaryButton(text = if (shown) "Hide usages" else "Show usages", onClick = { shown = !shown }, flat = true)
    if (shown) {
        val openRule = LocalOpenRule.current
        readers.forEach { rule ->
            Text(
                text = rule,
                style = MaterialTheme.typography.body2.copy(fontFamily = FontFamily.Monospace),
                color = if (openRule == null) TextPrimary else PrimaryBlue,
                modifier = if (openRule == null) {
                    Modifier
                } else {
                    Modifier
                        .focusRing(shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS))
                        .semantics { contentDescription = "Open rule $rule" }
                        .clickable(role = Role.Button, onClick = { openRule(rule) })
                },
            )
        }
    }
}

/** The danger button that removes the inspected declaration; the caller supplies the guarded removal. */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorRemoveButton(label: String, onClick: () -> Unit) {
    SecondaryButton(text = label, onClick = onClick, danger = true)
}

/** What the file will say about the inspected thing. */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorEcho(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.body2.copy(fontFamily = FontFamily.Monospace),
        color = TextSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape = ROW_SHAPE)
            .background(color = BgElevated)
            .border(width = ControlDimens.BORDER, color = BorderColor, shape = ROW_SHAPE)
            .padding(horizontal = ControlDimens.CONTROL_PADDING_H, vertical = ControlDimens.CONTROL_GAP),
    )
}

private val ROW_SHAPE = RoundedCornerShape(size = CanvasDimens.ROW_RADIUS)
private const val CHIP_ALPHA: Float = 0.16f
private const val BORDER_ALPHA: Float = 0.45f
