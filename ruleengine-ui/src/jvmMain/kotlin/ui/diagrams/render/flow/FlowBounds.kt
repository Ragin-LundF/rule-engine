package ui.diagrams.render.flow

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import ui.diagrams.model.flow.FlowEdgeModel

/**
 * Where the nodes of one network sit, in the network's own coordinates.
 *
 * Nodes report after layout, so a node's rectangle is its wrapped size. The coordinates are relative to the
 * network, not to the window: the stage scales the whole diagram with a graphics layer, and a window position
 * would be scaled twice. Relative to the network, zoom changes nothing and the curves stay on their nodes.
 * Every report bumps [version], which the curve canvas reads, so a resize, a re-wrap or a changed selection
 * redraws the curves from the new positions.
 */
internal class FlowBounds {
    private val nodes = mutableMapOf<String, LayoutCoordinates>()
    private var container: LayoutCoordinates? = null
    var version: Int by mutableIntStateOf(value = 0)
        private set

    fun place(id: String, coordinates: LayoutCoordinates) {
        nodes[id] = coordinates
        version++
    }

    fun attach(coordinates: LayoutCoordinates) {
        container = coordinates
        version++
    }

    fun forget(id: String) {
        nodes.remove(key = id)
        version++
    }

    /** The curves to draw: right edge of the source to left edge of the target, for nodes that are on screen. */
    fun curves(edges: List<FlowEdgeModel>): List<Pair<Offset, Offset>> {
        // Read for its side effect: a new report invalidates the canvas that calls this.
        version
        return edges.mapNotNull { edge ->
            val from = anchor(id = edge.from, right = true) ?: return@mapNotNull null
            val to = anchor(id = edge.to, right = false) ?: return@mapNotNull null
            from to to
        }
    }

    private fun anchor(id: String, right: Boolean): Offset? {
        val box = container?.takeIf { it.isAttached } ?: return null
        val node = nodes[id]?.takeIf { it.isAttached } ?: return null
        val rect = box.localBoundingBoxOf(sourceCoordinates = node, clipBounds = false)
        return Offset(x = if (right) rect.right else rect.left, y = rect.center.y)
    }
}
