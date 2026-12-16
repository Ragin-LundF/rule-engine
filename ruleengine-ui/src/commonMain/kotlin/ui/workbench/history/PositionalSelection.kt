package ui.workbench.history

import ui.builder.BuilderToRuleDsl
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.workbench.model.InspectorItem
import ui.workbench.model.history.RowAnchor

/**
 * Finds a recorded row selection again.
 *
 * Row ids come from a counter of the mapper, so leaving a file and coming back re-parses it and the same row
 * has another id. The id is tried first; then the recorded position, but only when the row there is still
 * written the same way — after an edit that shifted the rows, another row sits in that position.
 */
internal object PositionalSelection {

    private const val ACTIONS = 0
    private const val VARIABLES = 1

    /** Where [item]'s row is in [state], or null when [item] is not a row of it. */
    fun anchorOf(item: InspectorItem?, state: BuilderEditorState): RowAnchor? {
        return when (item) {
            is InspectorItem.Condition -> {
                val path = pathOf(nodes = state.conditionNodes, id = item.conditionId) ?: return null
                val node = nodeAt(nodes = state.conditionNodes, path = path) ?: return null
                RowAnchor(path = path, fingerprint = fingerprintOf(node = node))
            }

            is InspectorItem.Statement -> statementAnchor(item = item, state = state)
            else -> null
        }
    }

    /**
     * [item] as a selection of [state]: unchanged when its row id still exists, moved to the row at [anchor]
     * when that row is written as recorded, and null when neither holds, so the rule itself is selected.
     */
    fun resolve(item: InspectorItem?, anchor: RowAnchor?, state: BuilderEditorState): InspectorItem? {
        return when (item) {
            is InspectorItem.Condition -> resolveCondition(item = item, anchor = anchor, state = state)
            is InspectorItem.Statement -> resolveStatement(item = item, anchor = anchor, state = state)
            else -> item
        }
    }

    private fun resolveCondition(
        item: InspectorItem.Condition,
        anchor: RowAnchor?,
        state: BuilderEditorState,
    ): InspectorItem? {
        if (pathOf(nodes = state.conditionNodes, id = item.conditionId) != null) {
            return item
        }
        val node = anchor?.let { nodeAt(nodes = state.conditionNodes, path = it.path) } ?: return null
        return item.copy(conditionId = node.id).takeIf { fingerprintOf(node = node) == anchor.fingerprint }
    }

    private fun resolveStatement(
        item: InspectorItem.Statement,
        anchor: RowAnchor?,
        state: BuilderEditorState,
    ): InspectorItem? {
        if (statementAnchor(item = item, state = state) != null) {
            return item
        }
        val (list, index) = anchor?.path ?: return null
        val rows = statementRows(item = item, state = state, list = list)
        val (id, written) = rows.getOrNull(index = index) ?: return null
        return item.copy(statementId = id).takeIf { written == anchor.fingerprint }
    }

    private fun statementAnchor(item: InspectorItem.Statement, state: BuilderEditorState): RowAnchor? {
        listOf(ACTIONS, VARIABLES).forEach { list ->
            val rows = statementRows(item = item, state = state, list = list)
            val index = rows.indexOfFirst { (id, _) -> id == item.statementId }
            if (index >= 0) {
                return RowAnchor(path = listOf(list, index), fingerprint = rows[index].second)
            }
        }
        return null
    }

    /** `(id, written form)` of the rows of one list of the item's branch. */
    private fun statementRows(
        item: InspectorItem.Statement,
        state: BuilderEditorState,
        list: Int,
    ): List<Pair<String, String>> {
        return if (list == ACTIONS) {
            state.actionsOf(branch = item.branch).map { row -> row.id to BuilderToRuleDsl.renderAction(action = row) }
        } else {
            state.variablesOf(branch = item.branch)
                .map { row -> row.id to BuilderToRuleDsl.renderVariable(variable = row) }
        }
    }

    private fun fingerprintOf(node: MutableConditionNode): String {
        return BuilderToRuleDsl.renderRow(node = node).orEmpty()
    }

    private fun pathOf(nodes: List<MutableConditionNode>, id: String): List<Int>? {
        nodes.forEachIndexed { index, node ->
            if (node.id == id) {
                return listOf(index)
            }
            if (node is MutableConditionNode.Group) {
                pathOf(nodes = node.nodes, id = id)?.let { inner -> return listOf(index) + inner }
            }
        }
        return null
    }

    private fun nodeAt(nodes: List<MutableConditionNode>, path: List<Int>): MutableConditionNode? {
        val node = nodes.getOrNull(index = path.first()) ?: return null
        if (path.size == 1) {
            return node
        }
        val group = node as? MutableConditionNode.Group ?: return null
        return nodeAt(nodes = group.nodes, path = path.drop(n = 1))
    }
}
