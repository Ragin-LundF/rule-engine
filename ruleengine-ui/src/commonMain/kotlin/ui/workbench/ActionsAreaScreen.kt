package ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import ui.actions.ActionEditorPanel
import ui.actions.model.ActionEditorState
import ui.editor.PlainYamlField
import ui.editor.yaml.YamlModelSync
import ui.workbench.model.mode.ActionMode

/**
 * Action schema editor area.
 */
@Composable
fun ActionsAreaScreen(
    sync: YamlModelSync<ActionEditorState>,
    mode: ActionMode,

    modifier: Modifier = Modifier,
    onInspectAction: ((name: String) -> Unit)? = null,
    selectedActionName: String? = null,
    emittedBy: Map<String, Int> = emptyMap(),
    unparsableFile: String? = null,
    onMessage: (String) -> Unit = {},
    yamlEditor: @Composable (
        value: TextFieldValue,
        onValueChange: (TextFieldValue) -> Unit,
        modifier: Modifier,
    ) -> Unit = { value, onValueChange, fieldModifier ->
        PlainYamlField(value = value, onValueChange = onValueChange, modifier = fieldModifier)
    },
) {
    ActionEditorPanel(
        sync = sync,
        mode = mode,
        modifier = modifier,
        onInspectAction = onInspectAction,
        selectedActionName = selectedActionName,
        emittedBy = emittedBy,
        unparsableFile = unparsableFile,
        onMessage = onMessage,
        yamlEditor = yamlEditor,
    )
}
