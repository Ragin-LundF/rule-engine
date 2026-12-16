package ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import ui.editor.yaml.YamlModelSync
import ui.schema.SchemaEditorPanel
import ui.schema.model.FieldReadersModel
import ui.schema.model.SchemaEditorState
import ui.schema.model.SchemaFoldModel
import ui.workbench.model.mode.SchemaMode

/**
 * Field Schema editor area.
 *
 * Replaces the earlier placeholder with a real Visual/YAML editor.
 */
@Composable
fun SchemaAreaScreen(
    sync: YamlModelSync<SchemaEditorState>,
    mode: SchemaMode,
    fold: SchemaFoldModel,
    onFoldChange: (SchemaFoldModel) -> Unit,

    modifier: Modifier = Modifier,
    onInspectField: ((path: String) -> Unit)? = null,
    selectedFieldPath: String? = null,
    readBy: FieldReadersModel = FieldReadersModel(),
    onMessage: (String) -> Unit = {},
    yamlEditor: @Composable (
        value: TextFieldValue,
        onValueChange: (TextFieldValue) -> Unit,
        modifier: Modifier,
    ) -> Unit = { value, onValueChange, fieldModifier ->
        androidx.compose.material.OutlinedTextField(
            value = value.text,
            onValueChange = { onValueChange(TextFieldValue(text = it)) },
            modifier = fieldModifier,
            textStyle = androidx.compose.material.MaterialTheme.typography.body2,
        )
    },
) {
    SchemaEditorPanel(
        sync = sync,
        mode = mode,
        fold = fold,
        onFoldChange = onFoldChange,
        modifier = modifier,
        onInspectField = onInspectField,
        selectedFieldPath = selectedFieldPath,
        readBy = readBy,
        onMessage = onMessage,
        yamlEditor = yamlEditor,
    )
}
