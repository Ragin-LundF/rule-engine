package ui.components.header

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Divider
import androidx.compose.material.DropdownMenu
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import ui.BgElevated
import ui.BorderColor
import ui.TextMuted
import ui.TextPrimary
import ui.components.ButtonLabel
import ui.components.WorkbenchButton
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.SurfaceDimens

/**
 * The one dropdown surface the bars share: a `.box` (paper, 1 dp line, 10 dp corners).
 *
 * There were four copies of this `DropdownMenu` styling — the entry picker, the rule-file menu, the
 * diagram-view picker and the export button — and they had already drifted in corner radius. A menu
 * opened from a bar should look the same wherever it was opened from.
 */
@Composable
fun HeaderMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(size = CanvasDimens.BOX_RADIUS)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = Modifier
            .background(color = BgElevated)
            .border(width = ControlDimens.BORDER, color = BorderColor, shape = shape)
            .padding(horizontal = SurfaceDimens.MENU_PADDING_H),
        content = content,
    )
}

/**
 * One row of a [HeaderMenu]: a full-width bordered `fill left` button (`menu()` drops the default `flat`);
 * the selected one is switched on the way the mode tabs mark theirs.
 */
@Composable
fun HeaderMenuItem(
    label: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    enabled: Boolean = true,
) {
    WorkbenchButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.selected = selected },
        restColor = TextPrimary,
        enabled = enabled,
        on = selected,
        alignment = Alignment.Start,
    ) { color ->
        ButtonLabel(text = label, color = color)
    }
}

/** A quiet caption above a group of items — what the group is, not what it does. Aligned with the labels. */
@Composable
fun HeaderMenuSection(title: String) {
    Text(
        text = title.uppercase(),
        style = WorkbenchType.cap,
        color = TextMuted,
        modifier = Modifier.padding(
            horizontal = ControlDimens.CONTROL_PADDING_H + ControlDimens.BORDER,
            vertical = ControlDimens.LINK_PADDING_V,
        ),
    )
}

/** The line between two groups of items. */
@Composable
fun HeaderMenuDivider() {
    Divider(color = BorderColor, thickness = ControlDimens.BORDER)
}
