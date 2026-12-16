package ui.components.style

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import ui.AppTheme
import ui.Bg
import ui.PrimaryBlue
import ui.theme.dimens.ShellDimens
import kotlin.test.Test
import kotlin.test.assertEquals

/** The 3 dp selected bar sits on the start edge, which is the right edge in a right-to-left layout. */
@OptIn(ExperimentalTestApi::class)
class StartAccentBarTest {

    @Test
    fun `the bar covers the start edge only`() {
        assertBar(direction = LayoutDirection.Ltr, barAtLeft = true)
    }

    @Test
    fun `right to left puts the bar on the right`() {
        assertBar(direction = LayoutDirection.Rtl, barAtLeft = false)
    }

    private fun assertBar(direction: LayoutDirection, barAtLeft: Boolean) {
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            var background = Color.Unspecified
            var bar = Color.Unspecified
            setContent {
                AppTheme {
                    background = Bg
                    bar = PrimaryBlue
                    CompositionLocalProvider(LocalLayoutDirection provides direction) {
                        Box(modifier = Modifier.fillMaxSize().background(color = Bg).startAccentBar())
                    }
                }
            }
            val pixels = onRoot().captureToImage().toPixelMap()
            val barPx = with(density) { ShellDimens.SELECTED_BAR.roundToPx() }
            val insideBar = if (barAtLeft) barPx - 1 else pixels.width - barPx
            val pastBar = if (barAtLeft) barPx else pixels.width - barPx - 1
            val middle = pixels.height / 2

            assertEquals(expected = bar, actual = pixels[insideBar, middle])
            assertEquals(expected = background, actual = pixels[pastBar, middle])
        }
    }

    private companion object {
        const val WIDTH = 60
        const val HEIGHT = 20
    }
}
