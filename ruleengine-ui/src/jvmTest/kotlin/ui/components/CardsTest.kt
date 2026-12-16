package ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ui.AppTheme
import ui.Bg
import ui.theme.LocalWindowSize
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ResponsiveDimens
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CardsTest {

    // `.section { padding: 12px 15px }`, 10 all round at ≤ 1350 (inclusive); the 1 dp border is on top.
    @Test
    fun `the card's section padding narrows at the compact breakpoint`() {
        mapOf(
            ResponsiveDimens.COMPACT_MAX + 1.dp to (CanvasDimens.SECTION_PADDING_H to CanvasDimens.SECTION_PADDING_V),
            ResponsiveDimens.COMPACT_MAX to (
                CanvasDimens.SECTION_PADDING_COMPACT to CanvasDimens.SECTION_PADDING_COMPACT
                ),
        ).forEach { (windowWidth, padding) ->
            runDesktopComposeUiTest(width = TEST_WIDTH, height = TEST_HEIGHT) {
                setContent {
                    CompositionLocalProvider(LocalWindowSize provides DpSize(width = windowWidth, height = 720.dp)) {
                        AppTheme {
                            Box(modifier = Modifier.fillMaxSize().background(color = Bg)) {
                                PanelCard(modifier = Modifier.testTag(tag = CARD)) { Text(text = "content") }
                            }
                        }
                    }
                }
                val card = onNodeWithTag(testTag = CARD).getBoundsInRoot()
                val text = onNodeWithText(text = "content").getBoundsInRoot()
                assertEquals(
                    expected = (padding.first + ControlDimens.BORDER).value,
                    actual = (text.left - card.left).value,
                    absoluteTolerance = HALF_DP,
                    message = "start padding, window $windowWidth",
                )
                assertEquals(
                    expected = (padding.second + ControlDimens.BORDER).value,
                    actual = (text.top - card.top).value,
                    absoluteTolerance = HALF_DP,
                    message = "top padding, window $windowWidth",
                )
            }
        }
    }

    private companion object {
        const val CARD = "card"
        const val TEST_WIDTH = 300
        const val TEST_HEIGHT = 200
        const val HALF_DP = 0.5f
    }
}
