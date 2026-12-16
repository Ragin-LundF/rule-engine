package ui.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import ui.AppCloseController
import ui.AppTheme
import ui.Bg
import ui.RuleEditor
import ui.theme.ThemeController
import java.util.prefs.Preferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * A test run once flipped the developer's own `rightPanelExpanded`. The `jvmTest` task swaps the whole
 * preferences store for [InMemoryPreferencesFactory]; this proves the swap is active and that the app's real
 * write paths (top bar Inspector and theme buttons) land in memory.
 */
class PreferencesIsolationTest {

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `opening the Inspector and switching the theme never reach the real preferences`() {
        assertIs<InMemoryPreferences>(value = Preferences.userRoot(), message = "jvmTest must set the factory")
        InMemoryPreferencesFactory.resetUserRoot()
        val wasDark = ThemeController.isDark
        try {
            runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
                setContent {
                    AppTheme {
                        Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                            RuleEditor(closeController = AppCloseController())
                        }
                    }
                }
                onNodeWithText(text = "Inspector").performClick()
                onNodeWithContentDescription(label = "Switch theme").performClick()
                waitForIdle()
            }
        } finally {
            // The controller is a global: leave it as the rest of the test run expects it.
            ThemeController.isDark = wasDark
        }

        val node = Preferences.userRoot().node("rule-engine-ui")
        val rightPanelExpanded = node.get("rightPanelExpanded", null)
        val theme = node.get("theme", null)
        // Later tests in this JVM must not inherit the values written here.
        InMemoryPreferencesFactory.resetUserRoot()
        assertEquals(expected = "true", actual = rightPanelExpanded)
        assertEquals(expected = if (wasDark) "light" else "dark", actual = theme)
    }

    private companion object {
        const val WIDTH = 1440
        const val HEIGHT = 900
    }
}
