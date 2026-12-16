package ui.diagrams.render.flow

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import ui.BorderColor
import ui.diagrams.render.DiagramChip
import ui.diagrams.render.DiagramEyebrow
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.DiagramDimens

/** `.flowCol`: a heading with the count of its nodes, a rule under it, then the nodes. */
@Composable
internal fun FlowColumn(
    title: String,
    count: Int,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(space = DiagramDimens.FLOW_COL_GAP)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val y = size.height - ControlDimens.BORDER.toPx() / 2f
                    drawLine(
                        color = BorderColor,
                        start = Offset(x = 0f, y = y),
                        end = Offset(x = size.width, y = y),
                        strokeWidth = ControlDimens.BORDER.toPx(),
                    )
                }
                .padding(
                    horizontal = DiagramDimens.FLOW_HEADING_PADDING_H,
                    vertical = DiagramDimens.FLOW_HEADING_PADDING_V,
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DiagramEyebrow(text = title)
            DiagramChip(text = count.toString())
        }
        Column(verticalArrangement = Arrangement.spacedBy(space = DiagramDimens.NODE_STACK_GAP), content = content)
    }
}
