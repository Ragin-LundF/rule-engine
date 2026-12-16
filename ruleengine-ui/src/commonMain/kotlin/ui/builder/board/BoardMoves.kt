package ui.builder.board

import ruleengine.core.domain.dto.RuleBranch
import ui.builder.board.model.BoardMove
import ui.builder.board.model.DropTarget
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.mutable.groupById
import ui.builder.model.mutable.groupIdContaining
import ui.builder.model.mutable.groupJoin
import ui.builder.model.mutable.moveConditionInto
import ui.builder.model.mutable.shiftCondition
import ui.builder.model.mutable.shiftConditionRefusal
import ui.builder.model.mutable.shiftStatement
import ui.builder.outline.branchName

/**
 * The moves a row's menu offers: only those that would be accepted where the row is now, so no entry is dead and none
 * refuses. A move into a group or another branch is checked by the same [validateDrop] as the drag.
 */

/** Up, down, and into the group just above (at its end) or below (at its top) — what dragging a condition does. */
internal fun conditionMoves(state: BuilderEditorState, nodeId: String): List<BoardMove> {
    val siblings = state.groupIdContaining(id = nodeId)
        ?.let { groupId -> state.groupById(id = groupId)?.nodes }
        ?: state.conditionNodes
    val index = siblings.indexOfFirst { node -> node.id == nodeId }
    val above = siblings.getOrNull(index = index - 1) as? MutableConditionNode.Group
    val below = siblings.getOrNull(index = index + 1) as? MutableConditionNode.Group
    return listOfNotNull(
        shiftMove(state = state, nodeId = nodeId, by = -1, label = "Move up"),
        shiftMove(state = state, nodeId = nodeId, by = 1, label = "Move down"),
        above?.let { group -> intoGroup(state = state, nodeId = nodeId, group = group, atTop = false) },
        below?.let { group -> intoGroup(state = state, nodeId = nodeId, group = group, atTop = true) },
    )
}

/** Up and down inside its own list, and to each other branch that accepts it — what dragging an outcome does. */
internal fun statementMoves(state: BuilderEditorState, statementId: String, branch: RuleBranch): List<BoardMove> {
    val list = state.actionsOf(branch = branch).map { action -> action.id }
        .takeIf { ids -> statementId in ids }
        ?: state.variablesOf(branch = branch).map { variable -> variable.id }
    val index = list.indexOf(element = statementId)
    val subject = BoardDragState.DragSubject.Statement(
        statementId = statementId,
        from = DropTarget.Lane(branch = branch),
    )
    val shifts = listOfNotNull(
        BoardMove(label = "Move up") {
            shift(state = state, statementId = statementId, branch = branch, by = -1)
        }.takeIf { index > 0 },
        BoardMove(label = "Move down") {
            shift(state = state, statementId = statementId, branch = branch, by = 1)
        }.takeIf { index < list.lastIndex },
    )
    val transfers = RuleBranch.entries.filter { other -> other != branch }.mapNotNull { other ->
        val target = DropTarget.Lane(branch = other)
        dropMove(label = "Move to ${branchName(branch = other)}", state = state, subject = subject, target = target) {
            applyStatementDrop(state = state, statementId = statementId, from = branch, target = target)
        }
    }
    return shifts + transfers
}

private fun shiftMove(state: BuilderEditorState, nodeId: String, by: Int, label: String): BoardMove? {
    if (state.shiftConditionRefusal(id = nodeId, by = by) != null) {
        return null
    }
    return BoardMove(label = label) { state.shiftCondition(id = nodeId, by = by) }
}

/**
 * The row joins with the group's own join, and the label says which, because moving a row into an `or` group makes
 * it one of the alternatives instead of a requirement next to them.
 */
private fun intoGroup(
    state: BuilderEditorState,
    nodeId: String,
    group: MutableConditionNode.Group,
    atTop: Boolean,
): BoardMove? {
    val join = groupJoin(group = group)?.uppercase() ?: return null
    val label = if (atTop) "Move into group below, joined by $join" else "Move into group above, joined by $join"
    return dropMove(
        label = label,
        state = state,
        subject = BoardDragState.DragSubject.Row(nodeId = nodeId),
        target = DropTarget.Group(groupId = group.id),
    ) {
        state.moveConditionInto(id = nodeId, groupId = group.id, atTop = atTop)
    }
}

/** A move that lands like a drop on [target]; null when the drop would be refused there. */
private fun dropMove(
    label: String,
    state: BuilderEditorState,
    subject: BoardDragState.DragSubject,
    target: DropTarget,
    apply: () -> Unit,
): BoardMove? {
    if (validateDrop(state = state, subject = subject, target = target) != null) {
        return null
    }
    return BoardMove(label = label) {
        // Checked again on press: the rule may have changed while the menu was open.
        validateDrop(state = state, subject = subject, target = target).also { refusal ->
            if (refusal == null) apply()
        }
    }
}

private fun shift(state: BuilderEditorState, statementId: String, branch: RuleBranch, by: Int): String? {
    val moved = state.shiftStatement(id = statementId, branch = branch, by = by)
    return if (moved) null else "That outcome no longer exists."
}
