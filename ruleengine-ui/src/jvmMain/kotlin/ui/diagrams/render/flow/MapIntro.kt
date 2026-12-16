package ui.diagrams.render.flow

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ui.PrimaryBlue
import ui.diagrams.render.DiagramChip
import ui.diagrams.render.DiagramNote
import ui.diagrams.render.diagramLink
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.DiagramDimens

/**
 * `.mapIntro`: "× Clear selection" while a node is isolated, otherwise the gray "All connections" tag; the hint;
 * and, when exactly one rule is left in view, the route to it in the Builder.
 *
 * [selectedLabel] names what is isolated, so the clear button says what it clears.
 */
@Composable
internal fun MapIntro(
    selectedLabel: String?,
    onClear: () -> Unit,
    openRuleId: String?,
    onOpenRule: ((ruleId: String) -> Unit)?,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(bottom = DiagramDimens.MAP_INTRO_PADDING_BOTTOM),
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectedLabel == null) {
            DiagramChip(text = "All connections")
        } else {
            LinkText(
                text = "× Clear selection",
                description = "Clear selection, paths isolated around $selectedLabel",
                onClick = onClear,
            )
        }
        DiagramNote(text = "Select a node to isolate its paths.")
        if (openRuleId != null && onOpenRule != null) {
            LinkText(
                text = "Edit $openRuleId →",
                description = "Edit rule $openRuleId",
                onClick = { onOpenRule(openRuleId) },
            )
        }
    }
}

@Composable
private fun LinkText(text: String, description: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    Text(
        text = text,
        style = WorkbenchType.small,
        color = PrimaryBlue,
        modifier = Modifier
            .diagramLink(shape = shape, description = description, onClick = onClick)
            .padding(horizontal = ControlDimens.TAG_PADDING_H, vertical = ControlDimens.TAG_PADDING_V),
    )
}
