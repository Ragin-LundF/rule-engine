package ui.components.text

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TextFieldMirrorTest {

    @Test
    fun `an edit in the field is reported once`() {
        val state = TextFieldState(initialText = "ab")
        val mirror = TextFieldMirror(state = state, initial = TextFieldValue(text = "ab"), tracksSelection = false)

        state.edit { append(text = "c") }

        assertTrue(actual = mirror.takeEdit(field = mirror.fieldValue()))
        assertFalse(actual = mirror.takeEdit(field = mirror.fieldValue()))
    }

    @Test
    fun `the echo of an older edit does not put its text back while newer typing is unconfirmed`() {
        val state = TextFieldState(initialText = "")
        val mirror = TextFieldMirror(state = state, initial = TextFieldValue(text = ""), tracksSelection = false)
        state.edit { append(text = "a") }
        val _ = mirror.takeEdit(field = mirror.fieldValue())
        state.edit { append(text = "b") }
        val _ = mirror.takeEdit(field = mirror.fieldValue())

        mirror.adopt(model = TextFieldValue(text = "a"))
        assertEquals(expected = "ab", actual = state.text.toString())
        mirror.adopt(model = TextFieldValue(text = "ab"))
        assertEquals(expected = "ab", actual = state.text.toString())
    }

    @Test
    fun `a model that rewrites the edit gets its own text into the field`() {
        val state = TextFieldState(initialText = "name")
        val mirror = TextFieldMirror(state = state, initial = TextFieldValue(text = "name"), tracksSelection = false)
        state.edit { append(text = " ") }
        val _ = mirror.takeEdit(field = mirror.fieldValue())

        mirror.adopt(model = TextFieldValue(text = "name"))

        assertEquals(expected = "name ", actual = state.text.toString(), message = "the same model value is no news")
        mirror.adopt(model = TextFieldValue(text = "named"))
        assertEquals(expected = "named", actual = state.text.toString())
        assertEquals(
            expected = TextRange(index = 5),
            actual = state.selection,
            message = "a string model puts the caret at the end",
        )
        assertFalse(
            actual = mirror.takeEdit(field = mirror.fieldValue()),
            message = "the written text is not reported back",
        )
    }

    @Test
    fun `text from outside replaces text and selection and clears the undo history`() {
        val state = TextFieldState(initialText = "one")
        val mirror = TextFieldMirror(state = state, initial = TextFieldValue(text = "one"), tracksSelection = true)
        state.edit { append(text = "!") }
        val _ = mirror.takeEdit(field = mirror.fieldValue())
        assertTrue(actual = state.undoState.canUndo)

        mirror.adopt(model = TextFieldValue(text = "other file", selection = TextRange(start = 0, end = 5)))

        assertEquals(expected = "other file", actual = state.text.toString())
        assertEquals(expected = TextRange(start = 0, end = 5), actual = state.selection)
        assertFalse(actual = state.undoState.canUndo, message = "undo must not bring back the text of before")
    }

    @Test
    fun `a selection from outside moves the caret and keeps the undo history`() {
        val state = TextFieldState(initialText = "find me")
        val mirror = TextFieldMirror(
            state = state,
            initial = TextFieldValue(text = "find me", selection = TextRange(index = 7)),
            tracksSelection = true,
        )
        state.edit { append(text = "!") }
        val edited = mirror.fieldValue()
        val _ = mirror.takeEdit(field = edited)
        mirror.adopt(model = edited)

        mirror.adopt(model = edited.copy(selection = TextRange(start = 5, end = 7)))

        assertEquals(expected = TextRange(start = 5, end = 7), actual = state.selection)
        assertTrue(actual = state.undoState.canUndo)
    }

    @Test
    fun `a caret move is an edit only when the model tracks the selection`() {
        val plain = TextFieldState(initialText = "abc")
        val plainMirror = TextFieldMirror(
            state = plain,
            initial = TextFieldValue(text = "abc"),
            tracksSelection = false,
        )
        val tracked = TextFieldState(initialText = "abc")
        val trackedMirror = TextFieldMirror(
            state = tracked,
            initial = TextFieldValue(text = "abc", selection = TextRange(index = 3)),
            tracksSelection = true,
        )

        plain.edit { selection = TextRange(index = 1) }
        tracked.edit { selection = TextRange(index = 1) }

        assertFalse(actual = plainMirror.takeEdit(field = plainMirror.fieldValue()))
        assertTrue(actual = trackedMirror.takeEdit(field = trackedMirror.fieldValue()))
    }
}
