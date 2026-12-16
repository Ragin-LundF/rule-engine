package ui.components.input

import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import ui.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** A draft is handed on only when the user leaves it, and can be taken back. */
@OptIn(ExperimentalTestApi::class)
class CommitTextFieldTest {

    private val commits = mutableStateListOf<String>()
    private var shown by mutableStateOf(value = true)

    @Test
    fun `Esc takes the draft back, so leaving the field commits nothing`() {
        runDesktopComposeUiTest {
            setContent { field() }
            onNodeWithText(text = ORIGINAL).performTextReplacement(text = TYPED)
            onNodeWithText(text = TYPED).performKeyInput { pressKey(key = Key.Escape) }
            waitForIdle()

            onNodeWithText(text = ORIGINAL).requestFocus()
            onNodeWithText(text = ORIGINAL).performKeyInput { pressKey(key = Key.Enter) }
            waitForIdle()

            assertEquals(expected = emptyList(), actual = commits.toList())
        }
    }

    /** A field removed under the cursor (an entry switch, an area change) still hands its draft on. */
    @Test
    fun `removing a focused field commits its draft`() {
        runDesktopComposeUiTest {
            setContent { field() }
            onNodeWithText(text = ORIGINAL).requestFocus()
            onNodeWithText(text = ORIGINAL).performTextReplacement(text = TYPED)
            waitForIdle()
            assertEquals(expected = emptyList(), actual = commits.toList())

            shown = false
            waitForIdle()

            assertEquals(expected = listOf(TYPED), actual = commits.toList())
        }
    }

    @Composable
    private fun field() {
        AppTheme {
            Surface {
                if (shown) {
                    CommitTextField(value = ORIGINAL, placeholder = "path", onCommit = { text -> commits += text })
                }
            }
        }
    }

    private companion object {
        const val ORIGINAL = "rules/main.rule"
        const val TYPED = "rules/other.rule"
    }
}
