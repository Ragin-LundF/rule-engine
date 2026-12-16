package ui.diagrams.render.flow

import ui.diagrams.model.flow.FlowEdgeModel

/** Which nodes of a flow lie on a path through a selection. */
internal object FlowPaths {

    /**
     * [startIds] plus every node reachable from them along the edges and every node that reaches them. Siblings
     * that merely share a neighbour are not on a path through the selection, so they are not included: select a
     * field and the other fields of its readers stay out.
     */
    fun connected(edges: List<FlowEdgeModel>, startIds: Set<String>): Set<String> {
        val forward = edges.groupBy(keySelector = { edge -> edge.from }, valueTransform = { edge -> edge.to })
        val backward = edges.groupBy(keySelector = { edge -> edge.to }, valueTransform = { edge -> edge.from })
        return startIds + reach(next = forward, starts = startIds) + reach(next = backward, starts = startIds)
    }

    private fun reach(next: Map<String, List<String>>, starts: Set<String>): Set<String> {
        val seen = mutableSetOf<String>()
        val pending = ArrayDeque(elements = starts)
        while (pending.isNotEmpty()) {
            next[pending.removeFirst()].orEmpty().filter { id -> seen.add(id) }.forEach { id -> pending.addLast(id) }
        }
        return seen
    }
}
