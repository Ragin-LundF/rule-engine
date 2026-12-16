package ui.components.header

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ui.components.header.model.AreaBarSpacing
import ui.components.header.model.BarDensity
import ui.theme.dimens.CanvasDimens
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The two widths at which a header gives something up.
 *
 * Asserted on the boundaries rather than in the middle of each band: an off-by-one here is a bar that
 * drops its labels a pixel early or a window that overflows a pixel late, and neither is visible in a
 * screenshot taken at a round number.
 */
class HeaderDensityTest {

    @Test
    fun `a wide panel shows everything`() {
        assertEquals(expected = BarDensity.FULL, actual = densityFor(width = 1_440.dp))
        assertEquals(expected = BarDensity.FULL, actual = densityFor(width = CanvasDimens.AREA_BAR_FULL_MIN_WIDTH))
    }

    @Test
    fun `just under the full width the secondary actions give up their labels`() {
        assertEquals(
            expected = BarDensity.COMPACT,
            actual = densityFor(width = CanvasDimens.AREA_BAR_FULL_MIN_WIDTH - 1.dp),
        )
        assertEquals(
            expected = BarDensity.COMPACT,
            actual = densityFor(width = CanvasDimens.AREA_BAR_COMPACT_MIN_WIDTH),
        )
    }

    @Test
    fun `a header can say it needs more room than the default`() {
        // The five-tab Rules header does. Judged by the defaults it would call 1100 dp roomy and then
        // overflow; judged by its own it drops to icons and fits.
        assertEquals(
            expected = BarDensity.COMPACT,
            actual = densityFor(width = 1_100.dp, fullWidth = 1_280.dp, compactWidth = 1_000.dp),
        )
        assertEquals(expected = BarDensity.FULL, actual = densityFor(width = 1_100.dp))
    }

    @Test
    fun `below the compact width the tabs give up theirs too`() {
        assertEquals(
            expected = BarDensity.MINIMAL,
            actual = densityFor(width = CanvasDimens.AREA_BAR_COMPACT_MIN_WIDTH - 1.dp),
        )
        assertEquals(expected = BarDensity.MINIMAL, actual = densityFor(width = 0.dp))
    }

    @Test
    fun `a window wider than 1400 keeps the general bar spacing`() {
        assertEquals(expected = ROOMY, actual = areaBarSpacing(window = window(width = 1_401)))
        assertEquals(expected = ROOMY, actual = areaBarSpacing(window = window(width = 1_920)))
    }

    @Test
    fun `at 1400 and below the area bar tightens and stays tight past the 1350 bar rule`() {
        // `main > .bar:first-child` is more specific than the `.bar` rule at ≤ 1350, so its values win there too.
        assertEquals(expected = TIGHT, actual = areaBarSpacing(window = window(width = 1_400)))
        assertEquals(expected = TIGHT, actual = areaBarSpacing(window = window(width = 1_280)))
    }

    private fun window(width: Int): DpSize {
        return DpSize(width = width.dp, height = 900.dp)
    }

    private companion object {
        val ROOMY = AreaBarSpacing(
            paddingH = 16.dp,
            gap = 8.dp,
            bindingPaddingH = 10.dp,
            bindingGap = 8.dp,
            primaryPaddingH = 10.dp,
        )
        val TIGHT = AreaBarSpacing(
            paddingH = 8.dp,
            gap = 2.dp,
            bindingPaddingH = 4.dp,
            bindingGap = 4.dp,
            primaryPaddingH = 7.dp,
        )
    }
}
