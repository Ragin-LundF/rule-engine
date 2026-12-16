package ui.actions.model

import ui.editor.uniqueName

/**
 * Immutable snapshot of the visual action-schema editor state.
 *
 * @param actions Ordered list of editable action rows.
 * @param isReadOnly True when the loaded YAML cannot be round-tripped visually.
 */
data class ActionEditorState(
    val actions: List<EditableAction> = emptyList(),
    val isReadOnly: Boolean = false,
) {
    companion object {
        val Empty = ActionEditorState()
    }
}

/** This state with a new one-argument action appended under the first free `action` name: always the last one. */
fun ActionEditorState.withNewAction(): ActionEditorState {
    val name = uniqueName(taken = actions.map { action -> action.name }, base = "action")
    return copy(actions = actions + EditableAction(name = name, argTypes = listOf("string")))
}
