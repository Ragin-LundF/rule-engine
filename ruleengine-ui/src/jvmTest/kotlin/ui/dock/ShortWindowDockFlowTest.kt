package ui.dock

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import ui.workbench.workspace.runLoanSample
import ui.workbench.workspace.showMode
import kotlin.test.Test

/** Q-646: in a window at most 800 dp high the builder's dock starts collapsed; a tall window keeps it open. */
@OptIn(ExperimentalTestApi::class)
class ShortWindowDockFlowTest {

    @Test
    fun `in a short window the builder dock starts collapsed and opens on click`() = runLoanSample(height = SHORT) {
        showMode(mode = "Visual")
        waitForIdle()
        onNodeWithContentDescription(label = TOGGLE).assertIsOff().performClick()
        waitForIdle()
        onNodeWithContentDescription(label = TOGGLE).assertIsOn()
    }

    @Test
    fun `in a tall window the builder dock starts open`() = runLoanSample(height = TALL) {
        showMode(mode = "Visual")
        waitForIdle()
        onNodeWithContentDescription(label = TOGGLE).assertIsOn()
    }

    private companion object {
        const val SHORT = 720
        const val TALL = 1_000
        const val TOGGLE = "Toggle dock"
    }
}
