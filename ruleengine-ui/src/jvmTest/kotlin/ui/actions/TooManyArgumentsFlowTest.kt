package ui.actions

import androidx.compose.material.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ui.AppTheme
import ui.actions.canvas.ActionsCanvas
import ui.theme.LocalWindowSize
import kotlin.test.Test
import kotlin.test.assertFalse

/** Q-648: a schema whose action declares two argTypes still loads, and the Actions area names the problem. */
@OptIn(ExperimentalTestApi::class)
class TooManyArgumentsFlowTest {

    @Test
    fun `an action with two argTypes loads and the Actions area says it cannot be used`() {
        val state = ActionSchemaYamlBridge.fromYaml(
            yaml = """
                actions:
                  stamp:
                    argTypes: [string, integer]
                  notify:
                    argTypes: [string]
            """.trimIndent(),
        )
        assertFalse(actual = state.isReadOnly, message = "the schema did not load into the editable state")

        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                CompositionLocalProvider(LocalWindowSize provides DpSize(width = WIDTH.dp, height = HEIGHT.dp)) {
                    AppTheme {
                        Surface {
                            ActionsCanvas(state = state, onStateChange = {})
                        }
                    }
                }
            }
            onNodeWithText(text = "notify").assertIsDisplayed()
            onNodeWithText(text = "this action cannot be used", substring = true).assertIsDisplayed()
        }
    }

    private companion object {
        const val WIDTH = 900
        const val HEIGHT = 700
    }
}
