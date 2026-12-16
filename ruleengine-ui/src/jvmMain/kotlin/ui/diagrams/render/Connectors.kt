package ui.diagrams.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import ui.PrimaryBlue
import ui.diagrams.LineColor
import ui.diagrams.model.tree.RouteModel
import ui.theme.dimens.DiagramDimens
import kotlin.math.sqrt

/** `.downLine`: a wire from the node above, ending in an arrowhead. */
@Composable
internal fun DownLine(height: Dp = DiagramDimens.DOWN_LINE_HEIGHT) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Canvas(modifier = Modifier.width(width = DiagramDimens.ARROW_SIZE * 2).height(height = height)) {
            val centre = size.width / 2f
            val stroke = DiagramDimens.ARROW_STROKE.toPx()
            val tip = size.height - DiagramDimens.ARROW_INSET.toPx()
            // The CSS arrow is an 8 dp square turned 45°, so each arm is 8 dp long on the diagonal.
            val arm = DiagramDimens.ARROW_SIZE.toPx() / sqrt(x = 2f)
            drawLine(
                color = LineColor,
                start = Offset(x = centre, y = 0f),
                end = Offset(x = centre, y = tip),
                strokeWidth = stroke,
            )
            listOf(-arm, arm).forEach { side ->
                drawLine(
                    color = LineColor,
                    start = Offset(x = centre + side, y = tip - arm),
                    end = Offset(x = centre, y = tip),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/**
 * `.fork`: one route per declared branch under a bar that spans the centre of the first to the centre of the
 * last. Below the compact width the routes stack along a left rail instead.
 */
@Composable
internal fun Fork(routes: List<RouteModel>, compact: Boolean) {
    if (routes.isEmpty()) {
        return
    }
    if (compact) {
        CompactFork(routes = routes)
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind { drawForkWires(count = routes.size) }
            .padding(top = DiagramDimens.FORK_PADDING_TOP),
    ) {
        routes.forEach { route ->
            Route(route = route, compact = false, modifier = Modifier.weight(weight = 1f))
        }
    }
}

@Composable
private fun CompactFork(routes: List<RouteModel>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(
                    color = LineColor,
                    size = Size(width = DiagramDimens.COMPACT_FORK_RAIL.toPx(), height = size.height),
                )
            }
            .padding(start = DiagramDimens.COMPACT_FORK_PADDING_START),
        verticalArrangement = Arrangement.spacedBy(space = DiagramDimens.COMPACT_ROUTE_MARGIN_TOP),
    ) {
        routes.forEach { route -> Route(route = route, compact = true) }
    }
}

@Composable
private fun Route(route: RouteModel, compact: Boolean, modifier: Modifier = Modifier) {
    val dimmed = if (route.taken == false) DiagramDimens.INACTIVE_ROUTE_ALPHA else 1f
    val inset = if (compact) Modifier else Modifier.padding(horizontal = DiagramDimens.ROUTE_PADDING_H)
    Column(modifier = modifier.alpha(alpha = dimmed).then(other = inset)) {
        if (!compact) {
            DownLine(height = DiagramDimens.DOWN_LINE_HEIGHT_ROUTE)
        }
        BranchNode(route = route)
    }
}

private fun DrawScope.drawForkWires(count: Int) {
    val inset = size.width / (2f * count)
    val barTop = DiagramDimens.FORK_BAR_TOP.toPx()
    drawRect(
        color = LineColor,
        topLeft = Offset(x = inset, y = barTop),
        size = Size(width = size.width - 2f * inset, height = DiagramDimens.FORK_BAR_HEIGHT.toPx()),
    )
    val stem = DiagramDimens.FORK_STEM_WIDTH.toPx()
    drawRect(
        color = LineColor,
        topLeft = Offset(x = size.width / 2f - stem / 2f, y = 0f),
        size = Size(width = stem, height = DiagramDimens.FORK_STEM_HEIGHT.toPx()),
    )
}

/**
 * `connectFlow()`: a cubic curve from the right edge of one node to the left edge of the next, bending at half
 * the distance, with a chevron at the target. [strong] edges are the isolated paths of a selection.
 */
internal fun DrawScope.drawFlowEdge(from: Offset, to: Offset, strong: Boolean) {
    val color = (if (strong) PrimaryBlue else LineColor).copy(alpha = DiagramDimens.EDGE_ALPHA)
    val width = (if (strong) DiagramDimens.STRONG_EDGE_STROKE else DiagramDimens.EDGE_STROKE).toPx()
    val middle = (from.x + to.x) / 2f
    val curve = Path().apply {
        moveTo(x = from.x, y = from.y)
        cubicTo(x1 = middle, y1 = from.y, x2 = middle, y2 = to.y, x3 = to.x, y3 = to.y)
    }
    drawPath(path = curve, color = color, style = Stroke(width = width))
    val back = DiagramDimens.EDGE_ARROW_LENGTH.toPx()
    val half = DiagramDimens.EDGE_ARROW_HALF_HEIGHT.toPx()
    val chevron = Path().apply {
        moveTo(x = to.x - back, y = to.y - half)
        lineTo(x = to.x, y = to.y)
        lineTo(x = to.x - back, y = to.y + half)
    }
    drawPath(path = chevron, color = color, style = Stroke(width = width, cap = StrokeCap.Round))
}
