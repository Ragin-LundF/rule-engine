package ui.builder.inspector

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import ui.builder.code.LocalCodeSupport
import ui.builder.components.row.PlainTextField
import ui.builder.model.BuilderOperand
import ui.components.TinyButton

/**
 * A code-only part (C-17, OQ-8), edited as its DSL text. Enter or Apply reads the text back as one value:
 * text the Builder can show becomes a normal operand, the rest stays code-only.
 */
@Suppress("FunctionNaming")
@Composable
internal fun CodeOnlyEditor(raw: BuilderOperand.Raw, onChanged: (BuilderOperand) -> Unit) {
    val support = LocalCodeSupport.current
    CodeTextEditor(
        text = raw.dsl,
        reason = raw.reason,
        read = { draft ->
            // `optional` is legal only on a keyed-sum source; read alone, the text cannot tell where it sits.
            if (!raw.dsl.startsWith(prefix = OPTIONAL) && draft.trimStart().startsWith(prefix = OPTIONAL)) {
                Result.failure(exception = IllegalArgumentException("Only a keyed-sum source can be optional."))
            } else {
                support.readOperand(draft)
            }
        },
        onRead = { operand -> if (operand != raw) onChanged(operand) },
    )
}

/**
 * Code-only text edited as code: Enter or Apply hands the draft to [read], which reads it in the part's real
 * position. What it reads goes to [onRead] (unchanged text is the caller's no-op); text that does not read
 * leaves the part as it was and says why under the field, so nothing half-read is ever written. [label] is
 * null where the caller already labels the field.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun <T> CodeTextEditor(
    text: String,
    reason: String,
    read: (String) -> Result<T>,
    onRead: (T) -> Unit,
    label: String? = "Code",
) {
    val support = LocalCodeSupport.current
    var draft by remember(text) { mutableStateOf(value = text) }
    var problem by remember(text) { mutableStateOf<String?>(value = null) }

    fun apply() {
        read(draft).fold(
            onSuccess = { value ->
                problem = null
                onRead(value)
            },
            onFailure = { error -> problem = error.message ?: "Cannot read that." },
        )
    }

    val field = @Composable {
        PlainTextField(
            value = draft,
            placeholder = "code",
            onValueChange = { typed ->
                draft = typed
                problem = null
            },
            modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { event ->
                val enter = event.key == Key.Enter && event.type == KeyEventType.KeyDown
                if (enter) apply()
                enter
            },
        )
    }
    if (label == null) field() else InspectorField(label = label, content = field)
    problem?.let { why -> InspectorNote(text = "Not applied: $why", warning = true) }
    InspectorNote(text = reason)
    InspectorActions {
        TinyButton(text = "Apply", onClick = ::apply)
        TinyButton(text = SHOW_IN_CODE, onClick = support.openCode)
    }
}

private const val OPTIONAL = "optional "

/** The link from a code-only part to the Code tab. */
internal const val SHOW_IN_CODE = "Show in Code →"
