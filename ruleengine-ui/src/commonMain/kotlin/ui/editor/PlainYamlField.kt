package ui.editor

import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import ui.components.text.rememberTextFieldStateOf

/**
 * The plain YAML field the schema, action and manifest panels fall back to when no editor is slotted in: the
 * highlighter and the completions are JVM-only, and the panels are `commonMain`.
 */
@Suppress("FunctionNaming")
@Composable
fun PlainYamlField(value: TextFieldValue, onValueChange: (TextFieldValue) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        state = rememberTextFieldStateOf(value = value, onValueChange = onValueChange),
        modifier = modifier,
        textStyle = MaterialTheme.typography.body2,
    )
}
