package ui.schema.model

import ui.editor.uniqueName

/**
 * Immutable snapshot of the visual schema editor state.
 *
 * @param schemaName  Name of the schema (maps to the `schema:` YAML key).
 * @param fields      Ordered list of editable field rows.
 * @param isReadOnly  True when the loaded YAML contains unsupported constructs
 *                    (e.g. custom normalizer groups); editing is disabled.
 */
data class SchemaEditorState(
    val schemaName: String = "",
    val fields: List<EditableField> = emptyList(),
    val isReadOnly: Boolean = false,
) {
    companion object {
        val Empty = SchemaEditorState()
    }
}

/**
 * This state with [template] appended under the first path no field holds yet, so the new field is
 * always the last one. A blank template path counts as `field`.
 */
fun SchemaEditorState.withNewField(template: EditableField): SchemaEditorState {
    val path = uniqueName(taken = fields.map { field -> field.path }, base = template.path.ifBlank { "field" })
    return copy(fields = fields + template.copy(path = path))
}
