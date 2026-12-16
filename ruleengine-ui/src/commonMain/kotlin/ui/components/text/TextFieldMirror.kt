package ui.components.text

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Keeps a [TextFieldState] and the app's own model of its text in step.
 *
 * The model stays what the rest of the app reads and writes (a `TextFieldValue` document, a plain string), so a
 * state-based text field only changes the field call:
 * - field → model: [takeEdit] tells whether a field value is an edit the model has not been told about yet;
 * - model → field: [adopt] writes a model value into the field, unless it is the echo of an edit already
 *   reported. An echo is matched against every edit not yet confirmed, so typing faster than the model
 *   recomposes never puts an older text back into the field.
 *
 * A model that rewrites an edit (trims it) comes back as a different value and is written in. A model that
 * ignores an edit leaves it in the field: rejecting or reshaping input is the field's `InputTransformation`'s job,
 * and an editor's own edits (indent on Enter, an inserted completion) go into the field with [setValue], so they
 * never race the model.
 *
 * Text from outside the field (a file load, a Builder edit, the app's undo) also clears the field's undo history:
 * undoing past it would bring back text that belongs to another state of the document. A selection from outside
 * (find next) keeps it.
 */
internal class TextFieldMirror(
    private val state: TextFieldState,
    initial: TextFieldValue,
    /** False for a plain-string model: the caret is the field's own, and moving it reports nothing. */
    private val tracksSelection: Boolean,
) {
    private val unconfirmed = ArrayDeque<TextFieldValue>()
    private var lastModel = normalized(value = initial)
    private var lastField = lastModel

    /** The field's text, and its selection when the model tracks one. */
    fun fieldValue(): TextFieldValue {
        return normalized(value = TextFieldValue(text = state.text.toString(), selection = state.selection))
    }

    /** True when [field] is an edit the model has not heard of yet; it then counts as reported. */
    fun takeEdit(field: TextFieldValue): Boolean {
        if (field == lastField) return false
        lastField = field
        unconfirmed.addLast(field)
        // A model that never echoes (a plain var nobody observes) must not grow this without end.
        if (unconfirmed.size > MAX_UNCONFIRMED) unconfirmed.removeFirst()
        return true
    }

    /** Takes the model's current value: an echo of a reported edit is dropped, anything else goes into the field. */
    fun adopt(model: TextFieldValue) {
        val value = normalized(value = model)
        if (value == lastModel) return
        lastModel = value
        val echo = unconfirmed.indexOf(value)
        if (echo >= 0) {
            repeat(times = echo + 1) { unconfirmed.removeFirst() }
            return
        }
        unconfirmed.clear()
        lastField = value
        if (value == fieldValue()) return
        val textChanged = state.text.toString() != value.text
        val caret = if (tracksSelection) value.selection else TextRange(index = value.text.length)
        state.setValue(value = value.copy(selection = caret))
        if (textChanged) state.undoState.clearHistory()
    }

    // Composition is the input method's business, never the model's; without a tracked selection only text counts.
    private fun normalized(value: TextFieldValue): TextFieldValue {
        return if (tracksSelection) {
            TextFieldValue(text = value.text, selection = value.selection)
        } else {
            TextFieldValue(text = value.text)
        }
    }

    private companion object {
        const val MAX_UNCONFIRMED = 64
    }
}
