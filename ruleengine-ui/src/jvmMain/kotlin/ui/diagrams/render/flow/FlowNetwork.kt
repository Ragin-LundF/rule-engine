package ui.diagrams.render.flow

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import ui.diagrams.model.flow.FlowEdgeModel
import ui.diagrams.render.drawFlowEdge
import ui.theme.dimens.DiagramDimens

/** Reports this node's wrapped bounds to [bounds] under [id], and forgets it when it leaves the composition. */
@Composable
internal fun Modifier.flowNode(bounds: FlowBounds, id: String): Modifier {
    DisposableEffect(key1 = id) {
        onDispose { bounds.forget(id = id) }
    }
    return onGloballyPositioned { coordinates -> bounds.place(id = id, coordinates = coordinates) }
}

/**
 * `.network`: the columns in a row, with the curves of [edges] drawn on a canvas behind them.
 *
 * With [lit] set, only edges between two lit nodes are drawn, and drawn strong: that is the isolated path of the
 * selection. [columnCount] picks the gap, a share of the width as in the prototype.
 */
@Composable
internal fun FlowNetwork(
    edges: List<FlowEdgeModel>,
    lit: Set<String>?,
    columnCount: Int,
    content: @Composable RowScope.(bounds: FlowBounds) -> Unit,
) {
    val bounds = remember { FlowBounds() }
    val gapFraction = when {
        columnCount > 2 -> DiagramDimens.NETWORK_GAP_FRACTION
        else -> DiagramDimens.NETWORK_TWO_GAP_FRACTION
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = DiagramDimens.NETWORK_MIN_HEIGHT)
            .onGloballyPositioned { coordinates -> bounds.attach(coordinates = coordinates) },
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val shown = edges.filter { edge -> lit == null || (edge.from in lit && edge.to in lit) }
            bounds.curves(edges = shown).forEach { (from, to) ->
                drawFlowEdge(from = from, to = to, strong = lit != null)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(space = maxWidth * gapFraction),
            verticalAlignment = Alignment.Top,
        ) {
            content(bounds)
        }
    }
}
