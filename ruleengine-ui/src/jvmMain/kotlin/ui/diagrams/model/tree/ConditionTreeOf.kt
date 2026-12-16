package ui.diagrams.model.tree

import ui.builder.BuilderToRuleDsl
import ui.builder.OperandText
import ui.builder.andRuns
import ui.builder.model.BuilderConditionNode
import ui.builder.model.BuilderOperand
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.mutable.toMutable
import ui.workbench.model.history.RowAnchor

/**
 * The condition of a rule as the tree the diagrams draw, read from the Builder's rows so every leaf says what
 * the DSL says. `and` binds tighter than `or`, so the rows are cut at each `or` the way the parser reads them:
 * an OR box around AND boxes, with a single row or a single run drawn without a box of its own.
 */
internal fun conditionTreeOf(nodes: List<BuilderConditionNode>): TreeNodeModel {
    return groupOf(nodes = nodes, path = emptyList(), negated = false)
}

private fun groupOf(nodes: List<BuilderConditionNode>, path: List<Int>, negated: Boolean): TreeNodeModel {
    val runs = andRuns(nodes = nodes.withIndex().toList(), joinOf = { node -> node.value.joinToPrevious })
    val parts = runs.map { run ->
        wrap(kind = LogicKind.AND, items = run.map { node -> nodeOf(node = node.value, path = path + node.index) })
    }
    return wrap(kind = LogicKind.OR, items = parts, negated = negated)
}

private fun nodeOf(node: BuilderConditionNode, path: List<Int>): TreeNodeModel {
    if (node is BuilderConditionNode.Group) {
        return groupOf(nodes = node.nodes, path = path, negated = node.negated)
    }
    val row = node.toMutable()
    return TreeNodeModel.Leaf(
        leaf = leafOf(node = node, row = row),
        anchor = RowAnchor(path = path, fingerprint = BuilderToRuleDsl.renderRow(node = row).orEmpty()),
    )
}

private fun wrap(kind: LogicKind, items: List<TreeNodeModel>, negated: Boolean = false): TreeNodeModel {
    val single = items.singleOrNull() ?: return TreeNodeModel.Logic(kind = kind, negated = negated, children = items)
    if (!negated) {
        return single
    }
    // A box that is already negated stays as it is and gets a NOT box around it, so `not (not x)` keeps both.
    if (single is TreeNodeModel.Logic && !single.negated) {
        return single.copy(negated = true)
    }
    return TreeNodeModel.Logic(kind = LogicKind.AND, negated = true, children = items)
}

/** Left, operator and right exactly as [BuilderToRuleDsl] writes the row; a bare predicate has only a left. */
private fun leafOf(node: BuilderConditionNode, row: MutableConditionNode): TreeLeafModel {
    val ignoreCase = if (row is MutableConditionNode.ComparisonLeaf && row.inner.ignoreCase) IGNORE_CASE else ""
    return when (node) {
        is BuilderConditionNode.Condition -> TreeLeafModel(
            left = node.field,
            operator = node.operator,
            right = OperandText.conditionValueToDsl(condition = node) + if (node.ignoreCase) IGNORE_CASE else "",
            negated = node.negated,
        )

        is BuilderConditionNode.Comparison -> {
            val bare = row is MutableConditionNode.ComparisonLeaf &&
                BuilderToRuleDsl.isBarePredicate(comparison = row.inner)
            TreeLeafModel(
                left = OperandText.toDsl(operand = node.left),
                operator = if (bare) "" else node.operator,
                right = if (bare) "" else OperandText.toDsl(operand = node.right) + ignoreCase,
                negated = node.negated,
                meta = metaOf(operand = node.left),
            )
        }

        is BuilderConditionNode.Group -> error("A group is a box, not a leaf")
    }
}

/** The short form of a long left operand, shown under it; null when the operand is already as short as it gets. */
private fun metaOf(operand: BuilderOperand): String? {
    return OperandText.toLabel(operand = operand).takeIf { label -> label != OperandText.toDsl(operand = operand) }
}

private const val IGNORE_CASE = " ignoreCase"
