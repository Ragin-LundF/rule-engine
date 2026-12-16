package ui.builder.board

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import ui.AccentCyan
import ui.AccentRed
import ui.PrimaryGlow
import ui.builder.BuilderToRuleDsl
import ui.builder.board.model.DropTarget
import ui.builder.components.row.RowSlots
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.mutable.groupById
import ui.builder.model.mutable.groupJoin
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens

/**
 * The Board's part in the outline's condition rows (C-13/C-14): the `⠿` grip in the pick box's place, each row and
 * group as a drop target, and under it what a hovering drag would do there.
 *
 * A row is dragged onto another row to group the two, or into an existing group to join it. That is the one thing
 * about grouping that reading cannot teach — where the brackets *could* go. The grip's menu ([MoveGrip]) offers the
 * same moves from the keyboard. A refused drop says why rather than springing back silently.
 */
internal fun boardRowSlots(
    state: BuilderEditorState,
    drag: BoardDragState,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
): RowSlots {
    return RowSlots(
        lead = { node -> RowGrip(node = node, state = state, drag = drag, onEdited = onEdited, onMessage = onMessage) },
        target = { node -> dropHighlight(drag = drag, target = targetOf(node = node)) },
        note = { node -> DropNote(state = state, drag = drag, target = targetOf(node = node)) },
    )
}

/** A group takes rows into its brackets; a row groups with the row dropped on it. */
private fun targetOf(node: MutableConditionNode): DropTarget {
    return when (node) {
        is MutableConditionNode.Group -> DropTarget.Group(groupId = node.id)
        else -> DropTarget.Row(nodeId = node.id)
    }
}

/** Registers [target] and, while a drag hovers it, outlines it: cyan with a wash when accepted, red when refused. */
@Composable
private fun dropHighlight(drag: BoardDragState, target: DropTarget): Modifier {
    val hovered = drag.hovered == target
    val refused = hovered && drag.refusal != null
    val shape = RoundedCornerShape(size = CanvasDimens.ROW_RADIUS)
    return Modifier
        .dropTarget(state = drag, target = target)
        .border(
            width = ControlDimens.BORDER,
            color = when {
                refused -> AccentRed
                hovered -> AccentCyan
                else -> Color.Transparent
            },
            shape = shape,
        )
        .background(color = if (hovered && !refused) PrimaryGlow else Color.Transparent, shape = shape)
}

/** Under the hovered row or group: the refusal, or — for a group — the join the row will arrive with. */
@Suppress("FunctionNaming")
@Composable
private fun DropNote(state: BuilderEditorState, drag: BoardDragState, target: DropTarget) {
    DropRefusal(drag = drag, target = target)
    if (drag.hovered != target || drag.refusal != null || target !is DropTarget.Group) {
        return
    }
    val group = state.groupById(id = target.groupId) ?: return
    val join = groupJoin(group = group) ?: return
    Text(text = "Joins the group with ${join.uppercase()}", style = WorkbenchType.small, color = AccentCyan)
}

/**
 * The drag handle, which is also the button for the row's moves.
 *
 * A handle rather than the whole row, because the row is clickable to select: a row that both selects on click and
 * drags on press makes every selection feel like a drag that failed.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun RowGrip(
    node: MutableConditionNode,
    state: BuilderEditorState,
    drag: BoardDragState,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
) {
    MoveGrip(
        label = rowText(node = node),
        moves = conditionMoves(state = state, nodeId = node.id),
        drag = Modifier.draggable(
            state = drag,
            subject = BoardDragState.DragSubject.Row(nodeId = node.id),
            label = rowText(node = node),
            validate = { dragged, target -> validateDrop(state = state, subject = dragged, target = target) },
            onDrop = { target ->
                applyRowDrop(state = state, nodeId = node.id, target = target)
                onEdited()
            },
            onRefused = onMessage,
        ),
        onEdited = onEdited,
        onMessage = onMessage,
    )
}

/** What the grip's name says the row is, taken from the generator so it cannot drift from the file. */
private fun rowText(node: MutableConditionNode): String {
    val body = BuilderToRuleDsl.renderRow(node = node) ?: "( … )"
    return if (node.negated) "not $body" else body
}
