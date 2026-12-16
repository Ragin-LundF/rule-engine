package ui.builder.components.dropdown

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.DropdownMenu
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import ui.AccentOrange
import ui.BgSurface
import ui.BorderColor
import ui.TextPrimary
import ui.TextSecondary
import ui.components.WorkbenchButton
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.components.style.focusRing
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens

/**
 * C-03 select: the trigger is a control box (`BgSurface`, 1 dp border, control padding and radius,
 * `WorkbenchType.button`) with the chevron pinned to the far right; keyboard focus draws the focus ring.
 * The menu opens directly below the trigger (inside the same anchor Box).
 *
 * A [selected] value that is not among [options] is not silently presented as a valid choice: it is
 * marked as unknown and kept in the menu, so the user can see that the current value is off-list and
 * re-selecting it stays a no-op instead of being impossible.
 */
@Composable
fun DropdownSelector(
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Select...",
    /** The accessible name, e.g. "Operator": a select under a visual label has no name of its own otherwise. */
    label: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val shown = selected.ifBlank { placeholder }
    val unknown = selected.isNotBlank() && selected !in options

    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = ControlDimens.CONTROL_MIN_HEIGHT)
                .clip(shape = shape)
                .background(color = BgSurface)
                // Before the border: a border paints over what follows it, and would hide half the ring.
                .focusRing(shape = shape)
                .border(width = ControlDimens.BORDER, color = BorderColor, shape = shape)
                .clickable(role = Role.DropdownList, onClick = { expanded = true })
                .then(if (label == null) Modifier else Modifier.semantics { contentDescription = label })
                .padding(
                    horizontal = ControlDimens.CONTROL_PADDING_H + ControlDimens.BORDER,
                    vertical = ControlDimens.CONTROL_PADDING_V + ControlDimens.BORDER,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
        ) {
            Text(
                text = if (unknown) "$shown $UNKNOWN_MARKER" else shown,
                style = WorkbenchType.button,
                color = when {
                    unknown -> AccentOrange
                    selected.isNotBlank() -> TextPrimary
                    else -> TextSecondary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(weight = 1f),
            )
            WorkbenchIcon(icon = WorkbenchIcons.Down, contentDescription = null, tint = TextPrimary)
        }

        OptionMenu(
            expanded = expanded,
            options = options,
            selected = selected,
            onSelected = onSelected,
            onDismiss = { expanded = false },
        )
    }
}

/** Marker appended to a value the schema does not declare, matching `ui.schema.OperatorSelector`. */
internal const val UNKNOWN_MARKER: String = "⚠"

/**
 * The option list shared by [DropdownSelector] and [PathSegmentPill], so both mark an off-list value
 * the same way and neither can drop it.
 */
@Composable
internal fun OptionMenu(
    expanded: Boolean,
    options: List<String>,
    selected: String,
    onSelected: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // The current value leads the menu when it is off-list: it must stay selectable, but visibly so.
    val entries = if (selected.isNotBlank() && selected !in options) listOf(selected) + options else options

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .background(color = BgSurface)
            .border(width = ControlDimens.BORDER, color = BorderColor, shape = MaterialTheme.shapes.medium),
    ) {
        // Menu items are full-width flat buttons (design-tokens §4.7); the chosen one is switched on.
        entries.forEach { option ->
            val declared = option in options
            WorkbenchButton(
                onClick = {
                    onSelected(option)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                restColor = TextPrimary,
                bordered = false,
                on = option == selected,
            ) { color ->
                Text(
                    text = if (declared) option else "$option $UNKNOWN_MARKER",
                    style = WorkbenchType.button,
                    color = if (declared) color else AccentOrange,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
