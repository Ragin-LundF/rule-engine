package ui.workbench.diagram

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Divider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import ui.BgSurface
import ui.BorderColor
import ui.TextMuted
import ui.TextPrimary
import ui.components.ButtonLabel
import ui.components.ModeTabs
import ui.components.ToolbarButton
import ui.components.WithTooltip
import ui.components.WorkbenchButton
import ui.diagrams.model.DiagramViewKind
import ui.diagrams.model.DiagramZoomState
import ui.editor.rules.RuleEditorState
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.DiagramDimens

/**
 * C-28's tools row: view tabs, the scale group, Expand / Restore and Export PNG. It sits above the stage, not
 * in it, so it stays put while the diagram scrolls, and it wraps when the panel is narrow.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DiagramToolsBar(
    state: RuleEditorState,
    zoom: DiagramZoomState,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onExportPng: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().background(color = BgSurface)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(
                horizontal = DiagramDimens.TOOLS_PADDING_H,
                vertical = DiagramDimens.TOOLS_PADDING_V,
            ),
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
            verticalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            ModeTabs(
                modes = DiagramViewKind.entries,
                current = state.diagramView.value,
                label = { kind -> kind.label() },
                onSelect = { kind -> selectView(state = state, kind = kind) },
            )
            Spacer(modifier = Modifier.weight(weight = 1f))
            ScaleGroup(zoom = zoom)
            ToolbarButton(label = if (expanded) "Restore" else "Expand", onClick = onToggleExpanded)
            ToolbarButton(label = "Export PNG", onClick = onExportPng)
        }
        Divider(color = BorderColor)
    }
}

/**
 * Choosing the run or field view also switches the scope to the whole entry. An entry drawn from a single
 * open file would be a lie about what the engine runs, and "no rule reads this field" is a claim about the
 * entry: from one file it would report every field the other files read as dead.
 */
private fun selectView(state: RuleEditorState, kind: DiagramViewKind) {
    state.diagramView.value = kind
    if (kind == DiagramViewKind.RUN || kind == DiagramViewKind.FIELDS) {
        state.loadAllRuleFilesForCurrentEntry()
    }
}

@Composable
private fun ScaleGroup(zoom: DiagramZoomState) {
    val shape = RoundedCornerShape(size = DiagramDimens.SCALE_GROUP_RADIUS)
    Row(
        modifier = Modifier
            .height(intrinsicSize = IntrinsicSize.Min)
            .clip(shape = shape)
            .border(width = ControlDimens.BORDER, color = BorderColor, shape = shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ScaleButton(text = "−", description = "Zoom out", available = zoom.canZoomOut, onClick = zoom::zoomOut)
        ScaleDivider()
        ScaleButton(
            text = zoom.percentLabel,
            description = "Reset zoom, ${zoom.percentLabel}",
            available = true,
            onClick = zoom::reset,
        )
        ScaleDivider()
        ScaleButton(text = "+", description = "Zoom in", available = zoom.canZoomIn, onClick = zoom::zoomIn)
    }
}

@Composable
private fun ScaleDivider() {
    Box(
        modifier = Modifier.width(width = ControlDimens.BORDER).fillMaxHeight().background(color = BorderColor),
    )
}

/**
 * At the zoom limit the button stays focusable (the click is a no-op) and is only announced as unavailable,
 * so keyboard focus is not dropped from the group when the user holds the key down to the limit.
 */
@Composable
private fun ScaleButton(text: String, description: String, available: Boolean, onClick: () -> Unit) {
    WithTooltip(text = description, modifier = Modifier) {
        WorkbenchButton(
            onClick = onClick,
            modifier = Modifier.semantics {
                contentDescription = description
                if (!available) {
                    disabled()
                }
            },
            restColor = if (available) TextPrimary else TextMuted,
            bordered = false,
            paddingH = DiagramDimens.SCALE_BUTTON_PADDING_H,
            paddingV = DiagramDimens.SCALE_BUTTON_PADDING_V,
            minHeight = DiagramDimens.SCALE_BUTTON_MIN_HEIGHT,
        ) { color ->
            ButtonLabel(text = text, color = color)
        }
    }
}

private fun DiagramViewKind.label(): String {
    return when (this) {
        DiagramViewKind.TREE -> "Rule trees"
        DiagramViewKind.RUN -> "Manifest run"
        DiagramViewKind.OUTCOMES -> "Outcome map"
        DiagramViewKind.FIELDS -> "Field flow"
    }
}
