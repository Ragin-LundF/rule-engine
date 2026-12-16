package ui.builder.components.row

import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.ungroup

/**
 * Removes the condition [id], or says why it has to stay ([BuilderEditorState.blockedRemoval]) — the one path for the
 * row's × on both canvases and the editor's "Remove condition".
 */
internal fun removeCondition(
    state: BuilderEditorState,
    id: String,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val blocked = state.blockedRemoval(id = id)
    if (blocked != null) {
        onMessage(blocked)
        return
    }
    state.removeCondition(id = id)
    onEdited()
}

/** Removes the brackets of the group [groupId], or says why that would change the rule ([ungroup]). */
internal fun ungroupOrRefuse(
    state: BuilderEditorState,
    groupId: String,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val refusal = state.conditionNodes.ungroup(id = groupId)
    if (refusal != null) {
        onMessage(refusal)
        return
    }
    onEdited()
}
