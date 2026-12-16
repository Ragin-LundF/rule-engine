package ui.diagrams.render.flow

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.diagrams.BorderCondition
import ui.diagrams.BorderRule
import ui.diagrams.LabelRule
import ui.diagrams.NodeBgCondition
import ui.diagrams.NodeBgRule
import ui.diagrams.TextDesc
import ui.diagrams.model.flow.FlowNodeKind
import ui.diagrams.render.DiagramChip
import ui.diagrams.render.DiagramIdentifier
import ui.diagrams.render.DiagramNote
import ui.diagrams.render.diagramLink
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.DiagramDimens

/**
 * `.flowNode`: a button the diagram reads as one piece. Title, then small notes and tags; a dashed border says
 * "nothing reads this", the selection ring says "this is what the paths are isolated around", and [dimmed]
 * pushes a node off the selected paths into the background. [description] is what a screen reader hears,
 * including the state, because the desktop bridge does not read a state description.
 */
@Composable
internal fun FlowNodeCard(
    title: String,
    titleColor: Color,
    description: String,
    kind: FlowNodeKind,
    selected: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: FlowNodeText = FlowNodeText(),
) {
    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    val look = lookOf(kind = kind, selected = selected)
    val ring = if (selected) ControlDimens.BORDER + DiagramDimens.SELECTED_NODE_RING else ControlDimens.BORDER
    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(alpha = if (dimmed) DiagramDimens.FLOW_DIMMED_ALPHA else 1f)
            .clip(shape = shape)
            .background(color = look.fill)
            .drawBehind {
                if (look.dashed) {
                    drawDashedOutline(color = look.border, radius = ControlDimens.CONTROL_RADIUS.toPx())
                }
            }
            .border(
                width = ring,
                color = if (look.dashed) Color.Transparent else look.border,
                shape = shape,
            )
            .diagramLink(shape = shape, description = description, onClick = onClick)
            .semantics { this.selected = selected }
            .heightIn(min = DiagramDimens.FLOW_NODE_MIN_HEIGHT)
            .padding(horizontal = DiagramDimens.FLOW_NODE_PADDING_H, vertical = DiagramDimens.FLOW_NODE_PADDING_V),
        verticalArrangement = Arrangement.spacedBy(space = DiagramDimens.FLOW_NODE_GAP),
    ) {
        text.eyebrow?.let { eyebrow -> DiagramNote(text = eyebrow) }
        DiagramIdentifier(
            text = title,
            color = titleColor,
            fontSize = 13,
            weight = FontWeight(weight = 650),
            wrap = true,
        )
        text.notes.forEach { (note, color) -> DiagramNote(text = note, color = color) }
        if (text.tags.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP)) {
                text.tags.forEach { tag -> DiagramChip(text = tag, textColor = TextDesc) }
            }
        }
    }
}

private class NodeLook(val fill: Color, val border: Color, val dashed: Boolean)

private fun lookOf(kind: FlowNodeKind, selected: Boolean): NodeLook {
    return when {
        selected -> NodeLook(fill = PrimaryGlow, border = PrimaryBlue, dashed = false)
        kind == FlowNodeKind.UNUSED -> NodeLook(fill = NodeBgCondition, border = BorderCondition, dashed = true)
        kind == FlowNodeKind.CURRENT_RULE -> NodeLook(fill = NodeBgRule, border = LabelRule, dashed = false)
        kind == FlowNodeKind.CLUSTER -> NodeLook(fill = NodeBgRule, border = BorderRule, dashed = false)
        else -> NodeLook(fill = NodeBgCondition, border = BorderCondition, dashed = false)
    }
}

private fun DrawScope.drawDashedOutline(color: Color, radius: Float) {
    val width = ControlDimens.BORDER.toPx()
    // A browser's `dashed` border: dashes and gaps three times as long as the line is wide.
    val dash = width * DASH_FACTOR
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(x = radius, y = radius),
        style = Stroke(
            width = width,
            pathEffect = PathEffect.dashPathEffect(intervals = floatArrayOf(dash, dash)),
        ),
    )
}

private const val DASH_FACTOR = 3f
