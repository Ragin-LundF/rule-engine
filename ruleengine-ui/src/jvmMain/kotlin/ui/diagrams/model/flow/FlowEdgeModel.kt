package ui.diagrams.model.flow

/** One drawn connection, from the node id [from] in an earlier column to [to] in the next. */
internal data class FlowEdgeModel(val from: String, val to: String)
