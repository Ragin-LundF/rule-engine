package ui.samples

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ui.AppTheme
import ui.theme.LocalWindowSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SampleCardSizeTest {

    // Rows of equal cards repeat at a constant pitch: one taller card would break the spacing between row tops.
    @Test
    fun `all sample cards have the same height`() {
        runDesktopComposeUiTest(width = 1400, height = 4000) {
            setContent {
                CompositionLocalProvider(LocalWindowSize provides DpSize(width = 1400.dp, height = 4000.dp)) {
                    AppTheme {
                        Box(modifier = Modifier.fillMaxSize()) {
                            SampleGalleryScreen(onSampleSelected = {}, onReturnToWorkspace = {})
                        }
                    }
                }
            }
            val tops = SampleRegistry.all
                .map { descriptor ->
                    val button = onNodeWithContentDescription(label = "Browse files of ${descriptor.name}")
                    button.getBoundsInRoot().top.value
                }
                .distinct()
                .sorted()
            val pitches = tops.zipWithNext { upper, lower -> lower - upper }
            assertTrue(actual = SampleRegistry.all.size > tops.size, message = "needs several cards per row")
            pitches.forEach { pitch ->
                assertEquals(expected = pitches.first(), actual = pitch, absoluteTolerance = 0.5f)
            }
        }
    }
}
