package ui.components.input

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import ui.AppTheme
import ui.Bg
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** C-03 label: wraps above its field like the CSS block label, stays one line in the wide gutter. */
@OptIn(ExperimentalTestApi::class)
class FieldLabelTest {

    @Test
    fun `a long label wraps above its field and stays one line in the gutter`() {
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                AppTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                        Column {
                            FieldLabel(
                                text = LONG_LABEL,
                                modifier = Modifier.testTag(tag = STACKED).width(width = ControlDimens.LABEL_GUTTER),
                            )
                            FieldLabel(text = LONG_LABEL, gutter = true, modifier = Modifier.testTag(tag = GUTTER))
                        }
                    }
                }
            }
            val line = WorkbenchType.small.fontSize.value * WorkbenchType.small.lineHeight.value
            val stacked = onNodeWithTag(testTag = STACKED).getBoundsInRoot().run { bottom - top }
            val gutter = onNodeWithTag(testTag = GUTTER).getBoundsInRoot()

            assertTrue(actual = stacked.value > line * 2, message = "the stacked label should wrap, was $stacked")
            assertEquals(expected = line, actual = (gutter.bottom - gutter.top).value, absoluteTolerance = ONE_DP)
            assertEquals(
                expected = ControlDimens.LABEL_GUTTER.value,
                actual = (gutter.right - gutter.left).value,
                absoluteTolerance = ONE_DP,
            )
        }
    }

    private companion object {
        const val WIDTH = 400
        const val HEIGHT = 300
        const val ONE_DP = 1f
        const val STACKED = "stacked"
        const val GUTTER = "gutter"
        const val LONG_LABEL = "a label much longer than the column it sits in"
    }
}
