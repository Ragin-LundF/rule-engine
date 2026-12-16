package ui.components.header

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import ui.TextSecondary
import ui.components.StatusBadge
import ui.components.WithTooltip
import ui.components.WorkbenchButton
import ui.components.header.model.BindingMenuItem
import ui.components.header.model.BindingSpec
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.theme.LocalWindowSize
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ResponsiveDimens

/**
 * What an area is bound to, and the menu that changes it (C-09).
 *
 * A flat `TextSecondary` button: file icon, the [CompactName] of the path, chevron; the full path is the
 * tooltip, "Link file" stands in while nothing is bound. Its width is capped by
 * [ResponsiveDimens.bindingChipMaxWidth] and the name truncates inside it: a long path is the one piece of a
 * bar that can be arbitrarily long, and letting it push the mode tabs off the edge is how a header stops
 * being a header.
 *
 * A [BindingSpec] with no items renders as a plain marker with no chevron. That is the read-only case —
 * the manifest has a file to name but nothing to change it to, and a menu offering controls that do nothing
 * is worse than no menu.
 */
@Composable
fun BindingChip(
    spec: BindingSpec,
    onItem: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val window = LocalWindowSize.current
    val spacing = areaBarSpacing(window = window)
    var expanded by remember { mutableStateOf(value = false) }
    val hasMenu = spec.items.isNotEmpty()
    val fullName = spec.path ?: LINK_FILE
    val name = spec.path?.let { path -> CompactName.of(path = path, siblings = spec.siblings) } ?: LINK_FILE
    val capped = Modifier.widthIn(max = ResponsiveDimens.bindingChipMaxWidth(window = window))
    val content = @Composable { color: Color ->
        ChipContent(spec = spec, name = name, color = color, gap = spacing.bindingGap, hasMenu = hasMenu)
    }

    Box(modifier = modifier) {
        WithTooltip(text = fullName, modifier = Modifier) {
            if (hasMenu) {
                WorkbenchButton(
                    onClick = { expanded = true },
                    modifier = capped.semantics { contentDescription = "File: $fullName, opens file menu" },
                    restColor = TextSecondary,
                    bordered = false,
                    paddingH = spacing.bindingPaddingH,
                ) { color -> content(color) }
            } else {
                Row(
                    modifier = capped
                        .defaultMinSize(minHeight = ControlDimens.CONTROL_MIN_HEIGHT)
                        .semantics(mergeDescendants = true) { contentDescription = "File: $fullName" }
                        .padding(
                            horizontal = spacing.bindingPaddingH + ControlDimens.BORDER,
                            vertical = ControlDimens.CONTROL_PADDING_V + ControlDimens.BORDER,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) { content(TextSecondary) }
            }
        }

        HeaderMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            spec.items.forEach { item ->
                BindingMenuEntry(
                    item = item,
                    onClick = {
                        expanded = false
                        onItem(item.id)
                    },
                )
            }
        }
    }
}

/** Icon, name, badge and chevron; the name gives way before the rest, which mean nothing when clipped. */
@Composable
private fun ChipContent(spec: BindingSpec, name: String, color: Color, gap: Dp, hasMenu: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(space = gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WorkbenchIcon(icon = WorkbenchIcons.File, contentDescription = null, tint = color)
        Text(
            text = name,
            style = WorkbenchType.button,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(weight = 1f, fill = false),
        )
        spec.badge?.let { badge ->
            StatusBadge(label = badge.text.uppercase(), tone = badge.tone, inButton = true)
        }
        if (hasMenu) {
            WorkbenchIcon(icon = WorkbenchIcons.Down, contentDescription = null, tint = color)
        }
    }
}

/** One menu row, with whatever separates it from the row above. */
@Composable
private fun BindingMenuEntry(item: BindingMenuItem, onClick: () -> Unit) {
    if (item.separatorBefore) {
        HeaderMenuDivider()
    }
    item.sectionTitle?.let { title ->
        HeaderMenuSection(title = title)
    }
    HeaderMenuItem(label = item.label, onClick = onClick, selected = item.selected)
}

private const val LINK_FILE = "Link file"
