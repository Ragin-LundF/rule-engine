package ui.settings.model

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(InternalComposeUiApi::class, ExperimentalComposeUiApi::class)
class AutoCompleteShortcutTest {

    private val presses = mapOf(
        AutoCompleteShortcut.CTRL_SPACE to press(key = Key.Spacebar, ctrl = true),
        AutoCompleteShortcut.ALT_SPACE to press(key = Key.Spacebar, alt = true),
        AutoCompleteShortcut.CTRL_ENTER to press(key = Key.Enter, ctrl = true),
        AutoCompleteShortcut.ALT_ENTER to press(key = Key.Enter, alt = true),
    )

    @Test
    fun `each shortcut matches only its own key combination`() {
        AutoCompleteShortcut.entries.forEach { shortcut ->
            val matched = presses.filterValues { event -> shortcut.matches(event = event) }.keys
            assertEquals(expected = setOf(shortcut), actual = matched, message = shortcut.label)
        }
    }

    @Test
    fun `no shortcut fires with both modifiers or none`() {
        val others = listOf(
            press(key = Key.Spacebar),
            press(key = Key.Enter),
            press(key = Key.Spacebar, ctrl = true, alt = true),
            press(key = Key.Enter, ctrl = true, alt = true),
        )
        AutoCompleteShortcut.entries.forEach { shortcut ->
            assertEquals(expected = emptyList(), actual = others.filter { shortcut.matches(event = it) })
        }
    }

    private fun press(key: Key, ctrl: Boolean = false, alt: Boolean = false): KeyEvent {
        return KeyEvent(key = key, type = KeyEventType.KeyDown, isCtrlPressed = ctrl, isAltPressed = alt)
    }
}
