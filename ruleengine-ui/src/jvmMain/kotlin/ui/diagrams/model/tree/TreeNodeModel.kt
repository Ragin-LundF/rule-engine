package ui.diagrams.model.tree

import ui.workbench.model.history.RowAnchor

/** A condition tree as the rule-tree and trace diagrams draw it, whatever it was read from. */
sealed interface TreeNodeModel {

    /** A condition. [anchor] says where its row sits in the rule, so a click can open it; null in a trace. */
    data class Leaf(val leaf: TreeLeafModel, val anchor: RowAnchor? = null) : TreeNodeModel

    /**
     * A box around [children]. [negated] titles it "NOT · AND". A [note] is an aside inside the box, such as
     * where evaluation stopped.
     */
    data class Logic(
        val kind: LogicKind,
        val negated: Boolean,
        val children: List<TreeNodeModel>,
        val note: String? = null,
    ) : TreeNodeModel
}
