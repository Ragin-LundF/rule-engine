package ui.settings

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import ui.settings.model.AutoCompleteShortcut
import ui.theme.ThemeController
import ui.workbench.workspace.runLoanSample
import java.util.prefs.Preferences
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** T9.4: the Settings area on the real editor; preferences go to the in-memory store only. */
@OptIn(ExperimentalTestApi::class)
class SettingsFlowTest {

    private val wasDark = ThemeController.isDark

    @AfterTest
    fun restoreGlobals() {
        ThemeController.isDark = wasDark
        SettingsController.setAutoCompleteShortcut(shortcut = AutoCompleteShortcut.Default)
    }

    @Test
    fun `the select lists the four shortcuts and each one applies and is saved`() {
        runLoanSample {
            openSettings()
            onNodeWithContentDescription(label = "Autocomplete shortcut: Ctrl + Space").performClick()
            waitForIdle()
            AutoCompleteShortcut.entries.forEach { entry ->
                assertEquals(
                    expected = true,
                    actual = onAllNodesWithText(text = entry.label).fetchSemanticsNodes().isNotEmpty(),
                    message = "${entry.label} is not offered",
                )
            }

            // The current value is chosen last: choosing it again at once is a no-op, so it would prove nothing.
            val current = SettingsController.autoCompleteShortcut
            val order = AutoCompleteShortcut.entries.filter { entry -> entry != current } + current
            order.forEachIndexed { index, entry ->
                if (index > 0) {
                    onNodeWithContentDescription(label = "Autocomplete shortcut", substring = true).performClick()
                    waitForIdle()
                }
                onAllNodesWithText(text = entry.label).onLast().performClick()
                waitForIdle()
                assertEquals(expected = entry, actual = SettingsController.autoCompleteShortcut)
                assertEquals(expected = entry.name, actual = savedShortcut())
                onNodeWithContentDescription(label = "Autocomplete shortcut: ${entry.label}").assertExists()
            }
        }
    }

    @Test
    fun `the theme button switches the palette and says which one is on`() {
        runLoanSample {
            ThemeController.isDark = true
            openSettings()
            onNodeWithText(text = "Current theme: Dark").assertExists()

            onNodeWithText(text = "Switch light / dark theme").performClick()
            waitForIdle()

            assertEquals(expected = false, actual = ThemeController.isDark)
            onNodeWithText(text = "Current theme: Light").assertExists()
            assertEquals(
                expected = "light",
                actual = Preferences.userRoot().node("rule-engine-ui").get("theme", null),
            )
        }
    }

    private fun savedShortcut(): String? {
        return Preferences.userRoot().node("rule-engine-ui").get("autocompleteShortcut", null)
    }

    private fun DesktopComposeUiTest.openSettings() {
        onNode(matcher = hasText(text = "Settings") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
            .performClick()
        waitForIdle()
    }
}
