package ui.builder.components.editor

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import ui.AppTheme
import ui.Bg
import ui.builder.OperatorOptions
import ui.builder.model.mutable.MutableBuilderCondition
import kotlin.test.Test
import kotlin.test.assertEquals

/** The list editor's icon buttons: named for screen readers, and still adding and removing items. */
@OptIn(ExperimentalTestApi::class)
class TypedValueEditorTest {

    @Test
    fun `a list value is added and removed through its named icon buttons, adding only once something is typed`() {
        val condition = MutableBuilderCondition(
            id = "c1",
            field = "country",
            operator = OperatorOptions.IN,
            value = "",
            listItems = listOf("DE"),
        )
        var changes = 0
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                AppTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                        TypedValueEditor(condition = condition, onChanged = { changes++ })
                    }
                }
            }
            val add = onNodeWithContentDescription(label = "Add value")
            add.assertIsNotEnabled()
            onNode(matcher = hasSetTextAction()).performTextInput(text = "AT")
            add.assertIsEnabled()
            add.performClick()
            waitForIdle()
            onNodeWithText(text = "AT").assertExists()

            onNodeWithContentDescription(label = "Remove DE").performClick()
            waitForIdle()
        }
        assertEquals(expected = listOf("AT"), actual = condition.listItems.toList())
        assertEquals(expected = 2, actual = changes)
    }

    private companion object {
        const val WIDTH = 600
        const val HEIGHT = 200
    }
}
