package ui.workbench

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import ui.BorderColor
import ui.TextSecondary
import ui.components.WorkbenchButton
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.theme.LocalWindowSize
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ResponsiveDimens
import ui.theme.dimens.ShellDimens
import ui.workbench.model.mode.AppArea

/**
 * C-06: the rail that switches the active [AppArea]. The working areas sit at the top, Samples and Settings at
 * the bottom; its width (with the 1 dp end line) follows the window.
 */
@Composable
fun AppAreaIconRail(
    selectedArea: AppArea,
    onAreaSelected: (AppArea) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxHeight()
            .width(width = ResponsiveDimens.railWidth(window = LocalWindowSize.current)),
    ) {
        Column(
            modifier = Modifier
                .weight(weight = 1f)
                .fillMaxHeight()
                .padding(horizontal = ShellDimens.RAIL_PADDING_H, vertical = ShellDimens.RAIL_PADDING_V),
            verticalArrangement = Arrangement.spacedBy(space = ShellDimens.RAIL_GAP),
        ) {
            AppArea.entries.forEach { area ->
                if (area == AppArea.SAMPLES) Spacer(modifier = Modifier.weight(weight = 1f))
                RailItem(area = area, selected = area == selectedArea, onClick = { onAreaSelected(area) })
            }
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(width = ControlDimens.BORDER)
                .background(color = BorderColor),
        )
    }
}

@Composable
private fun RailItem(area: AppArea, selected: Boolean, onClick: () -> Unit) {
    WorkbenchButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.selected = selected },
        restColor = TextSecondary,
        bordered = false,
        on = selected,
        paddingH = ShellDimens.RAIL_ITEM_PADDING_H,
        paddingV = ShellDimens.RAIL_ITEM_PADDING_V,
    ) { color ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(space = ShellDimens.RAIL_ITEM_GAP),
        ) {
            // The label beside it names the area, so the icon is decoration to a screen reader.
            WorkbenchIcon(
                icon = area.icon(),
                contentDescription = null,
                size = ShellDimens.RAIL_ICON,
                tint = color,
            )
            Text(text = area.label(), style = WorkbenchType.railLabel, color = color, maxLines = 1, softWrap = false)
        }
    }
}

private fun AppArea.icon(): ImageVector {
    return when (this) {
        AppArea.RULES -> WorkbenchIcons.Rules
        AppArea.SCHEMA -> WorkbenchIcons.Schema
        AppArea.ACTIONS -> WorkbenchIcons.Actions
        AppArea.MANIFEST -> WorkbenchIcons.Manifest
        AppArea.SAMPLES -> WorkbenchIcons.Samples
        AppArea.SETTINGS -> WorkbenchIcons.Settings
    }
}

/** The area's name, as the rail and the footer show it. */
internal fun AppArea.label(): String = when (this) {
    AppArea.RULES -> "Rules"
    AppArea.SCHEMA -> "Schema"
    AppArea.ACTIONS -> "Actions"
    AppArea.MANIFEST -> "Manifest"
    AppArea.SAMPLES -> "Samples"
    AppArea.SETTINGS -> "Settings"
}
