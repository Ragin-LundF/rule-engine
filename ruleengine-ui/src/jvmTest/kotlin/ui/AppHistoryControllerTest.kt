package ui

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The window-level history chord: Alt+← and Alt+→, and nothing that only looks like them. */
class AppHistoryControllerTest {

    private val steps = mutableListOf<String>()
    private val controller = AppHistoryController().apply {
        onBack = { steps += "back" }
        onForward = { steps += "forward" }
    }

    // As in AppSaveControllerTest: the synthesising constructor is the only way to build a `KeyEvent`
    // without a window.
    @OptIn(InternalComposeUiApi::class)
    private fun keyEvent(
        key: Key,
        type: KeyEventType = KeyEventType.KeyDown,
        alt: Boolean = true,
        shift: Boolean = false,
    ): KeyEvent {
        return KeyEvent(key = key, type = type, isAltPressed = alt, isShiftPressed = shift)
    }

    @Test
    fun `alt left goes back and alt right goes forward`() {
        assertTrue(actual = controller.handleKey(event = keyEvent(key = Key.DirectionLeft)))
        assertTrue(actual = controller.handleKey(event = keyEvent(key = Key.DirectionRight)))

        assertEquals(expected = listOf("back", "forward"), actual = steps)
    }

    /** Alt+Shift+← extends a text selection by word; a plain arrow moves the caret. */
    @Test
    fun `other chords on the arrows are left to the focused control`() {
        assertFalse(actual = controller.handleKey(event = keyEvent(key = Key.DirectionLeft, shift = true)))
        assertFalse(actual = controller.handleKey(event = keyEvent(key = Key.DirectionLeft, alt = false)))
        assertFalse(actual = controller.handleKey(event = keyEvent(key = Key.DirectionLeft, type = KeyEventType.KeyUp)))

        assertEquals(expected = emptyList(), actual = steps)
    }

    @Test
    fun `with no editor installed the key is not consumed`() {
        assertFalse(actual = AppHistoryController().handleKey(event = keyEvent(key = Key.DirectionLeft)))
    }
}
