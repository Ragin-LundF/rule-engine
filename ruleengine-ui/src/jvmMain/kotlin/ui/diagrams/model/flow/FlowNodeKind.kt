package ui.diagrams.model.flow

/** How a node of the outcome map or field flow is dressed; the selection is drawn on top of any of them. */
internal enum class FlowNodeKind {
    PLAIN,

    /** `.flowNode.unused`: declared but read by no rule, dashed. */
    UNUSED,

    /** `.flowNode.cluster`: several fields that the very same rules read. */
    CLUSTER,

    /** `.currentRule`: the rule selected in the editor. */
    CURRENT_RULE,
}
