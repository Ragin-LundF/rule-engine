package ui.components.text

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * A [TextFieldState] for a state-based text field whose document is a [TextFieldValue] the app keeps itself.
 *
 * Every edit and caret move in the field reaches [onValueChange]; a [value] the field did not produce (undo, a
 * file reload, an inserted completion, a rewrite of the edit) replaces the field's text and selection.
 * See [TextFieldMirror].
 */
@Composable
fun rememberTextFieldStateOf(value: TextFieldValue, onValueChange: (TextFieldValue) -> Unit): TextFieldState {
    return rememberMirroredState(value = value, onValueChange = onValueChange, tracksSelection = true)
}

/** As above for a plain-string model: only text changes are reported, the caret stays the field's own. */
@Composable
fun rememberTextFieldStateOf(value: String, onValueChange: (String) -> Unit): TextFieldState {
    return rememberMirroredState(
        value = TextFieldValue(text = value),
        onValueChange = { edited -> onValueChange(edited.text) },
        tracksSelection = false,
    )
}

@Composable
private fun rememberMirroredState(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    tracksSelection: Boolean,
): TextFieldState {
    val state = remember {
        TextFieldState(
            initialText = value.text,
            initialSelection = if (tracksSelection) value.selection else TextRange(index = value.text.length),
        )
    }
    val mirror = remember(state) { TextFieldMirror(state = state, initial = value, tracksSelection = tracksSelection) }
    val report by rememberUpdatedState(newValue = onValueChange)
    // After every composition, so a new model value is in the field before the next frame draws it.
    SideEffect { mirror.adopt(model = value) }
    LaunchedEffect(mirror) {
        snapshotFlow { mirror.fieldValue() }.collect { field ->
            if (mirror.takeEdit(field = field)) report(field)
        }
    }
    return state
}

/**
 * Puts [value]'s text and selection into the field as one undoable edit; the text is only replaced when it differs.
 *
 * How an editor applies its own edits (indent on Enter, an inserted completion): straight into the field, from
 * which they reach the model like typing does.
 */
fun TextFieldState.setValue(value: TextFieldValue) {
    edit {
        if (asCharSequence().toString() != value.text) replace(start = 0, end = length, text = value.text)
        selection = TextRange(
            start = value.selection.start.coerceIn(0, length),
            end = value.selection.end.coerceIn(0, length),
        )
    }
}

/** The field's text and selection as a [TextFieldValue], read now rather than from the last composition. */
fun TextFieldState.currentValue(): TextFieldValue {
    return TextFieldValue(text = text.toString(), selection = selection)
}
