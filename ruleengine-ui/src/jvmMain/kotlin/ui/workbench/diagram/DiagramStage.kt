package ui.workbench.diagram

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import ui.BorderColor
import ui.diagrams.DiagramBg
import ui.theme.dimens.DiagramDimens
import kotlin.math.roundToInt

/**
 * C-28's stage: the dot grid, the padding, scrolling both ways, and the diagram at `DIAGRAM_MIN..DIAGRAM_MAX`
 * wide, scaled by [zoom].
 *
 * The diagram is laid out at its unzoomed width and only drawn scaled, so zoom never re-wraps its text, and
 * what is recorded inside [content] for the PNG export is the unzoomed picture.
 */
@Composable
internal fun DiagramStage(zoom: Float, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(color = DiagramBg).dotGrid()) {
        val viewport = maxWidth - DiagramDimens.STAGE_PADDING * 2
        val diagramWidth = viewport.coerceIn(
            minimumValue = DiagramDimens.DIAGRAM_MIN,
            maximumValue = DiagramDimens.DIAGRAM_MAX,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(state = rememberScrollState())
                .horizontalScroll(state = rememberScrollState())
                .padding(all = DiagramDimens.STAGE_PADDING),
        ) {
            Box(modifier = Modifier.widthIn(min = viewport), contentAlignment = Alignment.TopCenter) {
                Box(modifier = Modifier.scaledBy(zoom = zoom).width(width = diagramWidth)) {
                    content()
                }
            }
        }
    }
}

/** Reports the scaled size to the layout and draws the content scaled from its top-left corner. */
private fun Modifier.scaledBy(zoom: Float): Modifier {
    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints = constraints)
        layout(width = (placeable.width * zoom).roundToInt(), height = (placeable.height * zoom).roundToInt()) {
            placeable.place(x = 0, y = 0)
        }
    }.graphicsLayer(
        scaleX = zoom,
        scaleY = zoom,
        transformOrigin = TransformOrigin(pivotFractionX = 0f, pivotFractionY = 0f),
    )
}

private fun Modifier.dotGrid(): Modifier {
    return drawWithCache {
        val spacing = DiagramDimens.GRID_SPACING.toPx()
        val area = size
        val dots = buildList {
            var y = 0f
            while (y < area.height) {
                var x = 0f
                while (x < area.width) {
                    add(Offset(x = x, y = y))
                    x += spacing
                }
                y += spacing
            }
        }
        onDrawBehind {
            drawDots(dots = dots, diameter = DiagramDimens.GRID_DOT_RADIUS.toPx() * 2)
        }
    }
}

private fun DrawScope.drawDots(dots: List<Offset>, diameter: Float) {
    drawPoints(
        points = dots,
        pointMode = PointMode.Points,
        color = BorderColor,
        strokeWidth = diameter,
        cap = StrokeCap.Round,
    )
}
