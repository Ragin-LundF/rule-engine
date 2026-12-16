package ui.components.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import ui.builder.components.row.PlainTextField

/**
 * A text field that hands its text on only on Enter or when it loses focus.
 *
 * For values where a half-typed one does harm: a manifest path reloads the entry's files, so applying
 * it per keystroke asked about unsaved work mid-word and read a file for every prefix of the path.
 * The draft stays local until then, Esc takes it back, and it goes back to [value] once committed — a
 * commit that is asked about first shows its value only when it is applied.
 */
@Suppress("FunctionNaming")
@Composable
internal fun CommitTextField(
    value: String,
    placeholder: String,
    onCommit: (String) -> Unit,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
) {
    var draft by remember(key1 = value) { mutableStateOf(value = value) }

    fun commit() {
        if (draft == value) return
        val committed = draft
        draft = value
        onCommit(committed)
    }

    PlainTextField(
        value = draft,
        placeholder = placeholder,
        onValueChange = { text -> draft = text },
        readOnly = readOnly,
        modifier = modifier
            .onFocusChanged { focus -> if (!focus.isFocused) commit() }
            .onPreviewKeyEvent { event ->
                val keyDown = event.type == KeyEventType.KeyDown
                when (event.key) {
                    Key.Enter, Key.NumPadEnter -> {
                        if (keyDown) commit()
                        true
                    }
                    // Esc takes back the draft; with nothing to take back it is left to the dialog or panel.
                    Key.Escape -> {
                        val revert = keyDown && draft != value
                        if (revert) draft = value
                        revert
                    }

                    else -> false
                }
            },
    )
}
