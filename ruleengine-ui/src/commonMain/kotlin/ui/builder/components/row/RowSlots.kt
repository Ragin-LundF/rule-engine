package ui.builder.components.row

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ui.builder.model.mutable.MutableConditionNode

/**
 * What the Board puts into the outline's condition rows (C-13/C-14), so both canvases draw the same rows: [lead] in
 * the pick box's place (the grip), [target] around a row or group (where a drag can land), and [note] under it
 * (what a hovering drag would do there).
 */
class RowSlots(
    val lead: @Composable (node: MutableConditionNode) -> Unit,
    val target: @Composable (node: MutableConditionNode) -> Modifier,
    val note: @Composable (node: MutableConditionNode) -> Unit,
)
