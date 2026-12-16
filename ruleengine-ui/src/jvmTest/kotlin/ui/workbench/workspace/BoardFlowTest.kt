package ui.workbench.workspace

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import ui.AppCloseController
import ui.AppTheme
import ui.Bg
import ui.RuleEditor
import ui.settings.InMemoryPreferencesFactory
import kotlin.test.Test

/**
 * The Board's flows in the real editor on a shipped sample: keyboard moves through a row's grip menu, a move into
 * an `or` group, and a menu that never offers a move the rule would refuse.
 */
@OptIn(ExperimentalTestApi::class)
class BoardFlowTest {

    @Test
    fun `a row moved by keyboard keeps the focus on its own grip`() = runBoard(rule = COMPLEX_RULE_NAME) {
        pressMove(row = FIRST_ROW, move = "Move down")

        onNodeWithContentDescription(label = "Move $FIRST_ROW, opens menu").assertIsFocused()
        onNodeWithText(text = "Group 1").assertExists()
    }

    @Test
    fun `a row moved into an or group joins it with or`() = runBoard(rule = COMPLEX_RULE_NAME) {
        pressMove(row = FIRST_ROW, move = "Move into group below, joined by OR")

        // The group is now the rule's only top-level row and still reads "any of these", one row longer.
        onNodeWithText(text = "Group 1").assertExists()
        onNodeWithText(text = "Any of these").assertExists()
        onNodeWithText(text = "1.3").assertExists()
    }

    @Test
    fun `the last then outcome is offered no move out of then`() = runBoard(rule = SINGLE_OUTCOME_RULE) {
        onNodeWithContentDescription(label = "Remove Then outcome 2").requestFocus()
            .performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()
        onNodeWithContentDescription(label = "Remove Then outcome 2").assertDoesNotExist()

        onNodeWithContentDescription(label = "Move decision \"approve\", opens menu").performScrollTo()
            .requestFocus().performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()

        onNodeWithText(text = "Move to Else").assertDoesNotExist()
        onNodeWithText(text = "Move to Not exists").assertDoesNotExist()
    }

    private fun DesktopComposeUiTest.pressMove(row: String, move: String) {
        onNodeWithContentDescription(label = "Move $row, opens menu").performScrollTo()
            .requestFocus().performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()
        onNodeWithText(text = move).requestFocus().performKeyInput { pressKey(key = Key.Enter) }
        waitForIdle()
    }

    /** The sample's [rule] on the Board, from a clean in-memory preferences store (build.gradle). */
    private fun runBoard(rule: String, block: DesktopComposeUiTest.() -> Unit) {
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
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            onNode(
                matcher = hasText(text = rule) and
                    hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.NAVIGATOR_TAG)),
            ).performScrollTo().performClick()
            waitForIdle()
            onNodeWithText(text = "Board").performClick()
            waitForIdle()
            block()
        }
        InMemoryPreferencesFactory.resetUserRoot()
    }
}

/** Row 1 of [COMPLEX_RULE_NAME]; row 2 is an `or` group. */
private const val FIRST_ROW = "\$debtToIncomeRatio > 0.35"

/** A sample rule with two Then outcomes and no other branch. */
private const val SINGLE_OUTCOME_RULE = "auto-approve"

private const val WIDTH = 1_536
private const val HEIGHT = 864

