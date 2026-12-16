package ui.workbench.workspace

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import ui.AppCloseController
import ui.AppTheme
import ui.Bg
import ui.RuleEditor
import ui.settings.InMemoryPreferencesFactory
import kotlin.test.Test
import kotlin.test.assertEquals

/** Q-581: with the folded strip gone, `☰ Rules` must be there wherever a folded navigator would show. */
@OptIn(ExperimentalTestApi::class)
class NavigatorFoldTest {

    @Test
    fun `a folded navigator can always be unfolded from the area bar`() {
        runWorkspace {
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()

            onNodeWithContentDescription(label = COLLAPSE).performClick()
            waitForIdle()
            assertNavigatorCount(expected = 0)
            onNodeWithContentDescription(label = SHOW).assertIsFocused()

            onNodeWithContentDescription(label = "Board").performClick()
            waitForIdle()
            assertToggleCount(expected = 1, where = "Board")

            onNodeWithContentDescription(label = "Code").performClick()
            waitForIdle()
            assertToggleCount(expected = 0, where = "Code, which has no navigator")

            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            onNodeWithContentDescription(label = SHOW).performClick()
            waitForIdle()

            assertNavigatorCount(expected = 1)
            assertToggleCount(expected = 0, where = "an open navigator")
            onNodeWithContentDescription(label = COLLAPSE).assertIsFocused()
        }
    }

    private fun DesktopComposeUiTest.assertNavigatorCount(expected: Int) {
        assertEquals(
            expected = expected,
            actual = onAllNodes(matcher = hasTestTag(testTag = WorkspaceLayout.NAVIGATOR_TAG))
                .fetchSemanticsNodes().size,
        )
    }

    private fun DesktopComposeUiTest.assertToggleCount(expected: Int, where: String) {
        assertEquals(
            expected = expected,
            actual = onAllNodesWithContentDescription(label = SHOW).fetchSemanticsNodes().size,
            message = "☰ Rules in $where",
        )
    }

    private fun runWorkspace(block: DesktopComposeUiTest.() -> Unit) {
        InMemoryPreferencesFactory.resetUserRoot()
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                AppTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                        RuleEditor(
                            closeController = AppCloseController(),
                            launchWindowWidth = Dp(value = WIDTH.toFloat()),
                        )
                    }
                }
            }
            loadSample(name = COMPLEX_SAMPLE_NAME)
            block()
        }
        InMemoryPreferencesFactory.resetUserRoot()
    }

    private companion object {
        const val WIDTH = 1_536
        const val HEIGHT = 864
        const val COLLAPSE = "Collapse rule list"
        const val SHOW = "Rules, show rule list (hidden)"
    }
}
