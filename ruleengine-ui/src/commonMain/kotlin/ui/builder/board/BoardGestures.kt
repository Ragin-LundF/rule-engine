package ui.builder.board

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.AccentRed
import ui.TextSecondary
import ui.builder.board.model.BoardMove
import ui.builder.board.model.DropTarget
import ui.components.ButtonLabel
import ui.components.WithTooltip
import ui.components.WorkbenchButton
import ui.components.header.HeaderMenu
import ui.components.header.HeaderMenuItem
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens

/**
 * The two halves of a board drag: the thing you pick up, and the place it can land.
 *
 * They live in one file because they are one mechanism — neither is usable without the other, and the
 * coordinate space they agree on (root, not local) is the contract between them. Splitting them would
 * put that contract in two files and invite one side to change it.
 *
 * There is no drag gesture anywhere else in this module, so a note on why it is built this way:
 * `detectDragGestures` reports offsets in the *local* space of the node that consumed the gesture,
 * while a drop target's bounds are only meaningful in root space. So [draggable] tracks its own root
 * origin from layout and converts, and [dropTarget] registers `boundsInRoot`. Every position that
 * crosses between the two is therefore in the same space, which is the bug this shape exists to avoid.
 */
@Composable
internal fun Modifier.draggable(
    state: BoardDragState,
    subject: BoardDragState.DragSubject,
    label: String,
    validate: (BoardDragState.DragSubject, DropTarget) -> String?,
    onDrop: (DropTarget) -> Unit,
    onRefused: (String) -> Unit,
): Modifier {
    // The gesture is keyed on the subject only, so it survives the recompositions a drag causes. Row ids repeat
    // after every re-parse, so the same key can outlive the rule state it was built with: the callbacks are read
    // fresh, or a later drag would apply to — and write back — a stale copy of the rule.
    val currentLabel by rememberUpdatedState(newValue = label)
    val currentValidate by rememberUpdatedState(newValue = validate)
    val currentOnDrop by rememberUpdatedState(newValue = onDrop)
    val currentOnRefused by rememberUpdatedState(newValue = onRefused)
    return withRootOrigin { origin ->
        pointerInput(subject) {
            detectDragGestures(
                onDragStart = { local -> state.start(subject = subject, at = origin() + local, label = currentLabel) },
                onDrag = { change, _ ->
                    state.moveTo(at = origin() + change.position, validate = currentValidate)
                },
                onDragEnd = {
                    // Read the refusal before finishing: finish() clears it, and the reason is the whole
                    // value of a refused drop — a drag that just springs back teaches nothing.
                    val refusal = state.refusal
                    val target = state.finish()
                    when {
                        target != null -> currentOnDrop(target)
                        refusal != null -> currentOnRefused(refusal)
                    }
                },
                onDragCancel = { state.clear() },
            )
        }
    }
}

/**
 * Registers this node as [target] for the duration of its life in the composition.
 *
 * Re-registers on every layout pass, which is what keeps the rectangle correct while the board scrolls
 * under a drag.
 */
internal fun Modifier.dropTarget(state: BoardDragState, target: DropTarget): Modifier {
    return onGloballyPositioned { coordinates ->
        state.register(target = target, bounds = coordinates.boundsInRoot())
    }
}

/**
 * Tracks this node's root origin and hands it to [block] as a getter.
 *
 * A getter rather than a value because layout and the gesture run at different times: reading the
 * origin when the drag *moves* rather than when the modifier is built is what makes a drag survive the
 * board scrolling beneath it.
 */
private fun Modifier.withRootOrigin(block: Modifier.(origin: () -> Offset) -> Modifier): Modifier {
    var origin = Offset.Zero
    return this
        .onGloballyPositioned { coordinates -> origin = coordinates.boundsInRoot().topLeft }
        .block { origin }
}

/**
 * The `⠿` grip of a board row: drag it, or press it for the menu of the same [moves] — the keyboard path to the
 * drag. A refused move says why through [onMessage]; a done one ends in [onEdited].
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun MoveGrip(
    label: String,
    moves: List<BoardMove>,
    drag: Modifier,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(value = false) }
    Box {
        WithTooltip(text = "Drag, or press for moves", modifier = Modifier) {
            // The drag goes inside the click handling, so it sees the pointer first and a drag never ends as a click.
            WorkbenchButton(
                onClick = { expanded = true },
                modifier = Modifier.semantics { contentDescription = "Move $label, opens menu" },
                restColor = TextSecondary,
                bordered = false,
                paddingH = ControlDimens.LINK_PADDING_H,
                paddingV = ControlDimens.LINK_PADDING_V,
                inside = drag,
            ) { color ->
                ButtonLabel(text = "⠿", color = color)
            }
        }
        HeaderMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            moves.forEach { move ->
                HeaderMenuItem(
                    label = move.label,
                    onClick = {
                        expanded = false
                        val refusal = move.run()
                        if (refusal == null) onEdited() else onMessage(refusal)
                    },
                )
            }
        }
    }
}

/** While a drag hovers [target] and would be refused there, the reason — at the drop point, before letting go. */
@Suppress("FunctionNaming")
@Composable
internal fun DropRefusal(drag: BoardDragState, target: DropTarget) {
    val reason = drag.refusal?.takeIf { drag.hovered == target } ?: return
    Text(text = reason, style = WorkbenchType.small, color = AccentRed)
}
