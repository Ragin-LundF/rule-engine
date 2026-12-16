package ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.TextSecondary
import ui.builder.components.row.PlainTextField
import ui.components.TinyButton
import ui.components.icons.WorkbenchIcons
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens

/**
 * Find in the code editor: a field that takes the focus when it opens, Enter jumps to the next match, Esc closes.
 *
 * The field's name carries [result] ("2 of 5", "No match"): Compose Desktop reads neither live regions nor state
 * text. Known gap: Desktop 1.12.2 reads a changed name only on the next focus, so the count is heard when the field
 * is focused (Ctrl/Cmd+F), not after each Enter.
 */
@Suppress("FunctionNaming")
@Composable
internal fun CodeFindBar(
    query: String,
    onQueryChange: (String) -> Unit,
    result: String?,
    /** Bumped on every Ctrl/Cmd+F, so the shortcut takes the focus back to an open field too. */
    focusRequest: Int,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(key1 = focusRequest) { focus.requestFocus() }
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = ControlDimens.COL_GAP),
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlainTextField(
            value = query,
            placeholder = "Find in code",
            onValueChange = onQueryChange,
            modifier = Modifier
                .weight(weight = 1f)
                .focusRequester(focusRequester = focus)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Enter, Key.NumPadEnter -> {
                            onNext()
                            true
                        }

                        Key.Escape -> {
                            onClose()
                            true
                        }

                        else -> false
                    }
                }
                .semantics { contentDescription = result?.let { text -> "Find in code, $text" } ?: "Find in code" },
        )
        result?.let { text -> Text(text = text, style = WorkbenchType.small, color = TextSecondary, maxLines = 1) }
        TinyButton(text = "Close find", icon = WorkbenchIcons.Close, onClick = onClose)
    }
}
