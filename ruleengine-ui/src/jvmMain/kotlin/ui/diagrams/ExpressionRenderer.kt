package ui.diagrams

import androidx.compose.runtime.Composable
import ui.diagrams.model.tree.TreeNodeModel
import ui.diagrams.render.LogicBox
import ui.diagrams.render.TreeLeaf
import ui.workbench.model.history.RowAnchor

/** [node] drawn recursively; a click on a leaf reports its [RowAnchor] to [onOpenLeaf]. */
@Composable
internal fun ConditionTree(
    node: TreeNodeModel,
    compact: Boolean,
    onOpenLeaf: ((RowAnchor) -> Unit)?,
) {
    when (node) {
        is TreeNodeModel.Leaf -> TreeLeaf(
            leaf = node.leaf,
            compact = compact,
            onOpen = node.anchor?.let { anchor -> onOpenLeaf?.let { open -> { open(anchor) } } },
        )

        is TreeNodeModel.Logic -> LogicBox(node = node, compact = compact) {
            node.children.forEach { child ->
                ConditionTree(node = child, compact = compact, onOpenLeaf = onOpenLeaf)
            }
        }
    }
}
