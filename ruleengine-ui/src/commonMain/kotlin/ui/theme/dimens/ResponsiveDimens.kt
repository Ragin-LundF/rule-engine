package ui.theme.dimens

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/**
 * Breakpoints and the window-dependent widths of design-tokens.md §4.8. Breakpoints are inclusive like CSS
 * `max-width` media queries and nest: a narrow window is also compact and wide.
 */
object ResponsiveDimens {
    /** `@media (max-width: 1400px)`: the area bar tightens. */
    val WIDE_MAX = 1400.dp

    /** `@media (max-width: 1350px)`: brand and `.wide` labels hide, rail, bars, canvas and sections tighten. */
    val COMPACT_MAX = 1350.dp

    /** `@media (max-width: 1140px)`: the aside overlays the centre, `.hideSmall` hides, the Test split stacks. */
    val NARROW_MAX = 1140.dp

    /** `@media (max-height: 800px)`: compact long-expression layout. */
    val SHORT_MAX_HEIGHT = 800.dp

    /** True when the window width is ≤ 1400 dp (a smaller window, not a larger one): the area bar tightens. */
    fun isWide(window: DpSize): Boolean {
        return window.width <= WIDE_MAX
    }

    /** True when the window width is ≤ 1350 dp: brand and wide labels hide, rail and bars tighten. */
    fun isCompact(window: DpSize): Boolean {
        return window.width <= COMPACT_MAX
    }

    /** True when the window width is ≤ 1140 dp: the aside overlays the centre. */
    fun isNarrow(window: DpSize): Boolean {
        return window.width <= NARROW_MAX
    }

    /** True when the window height is ≤ 800 dp (compact long-expression layout). */
    fun isShort(window: DpSize): Boolean {
        return window.height <= SHORT_MAX_HEIGHT
    }

    /** `.rail { width: 84px }`, 72 at ≤ 1350. */
    fun railWidth(window: DpSize): Dp {
        return if (isCompact(window)) ShellDimens.RAIL_WIDTH_COMPACT else ShellDimens.RAIL_WIDTH
    }

    /** `nav { width: clamp(235px, 19vw, 318px) }` */
    fun navigatorWidth(window: DpSize): Dp {
        return (window.width * ShellDimens.NAV_WIDTH_VW)
            .coerceIn(
                minimumValue = ShellDimens.NAV_WIDTH_MIN,
                maximumValue = ShellDimens.NAV_WIDTH_MAX,
            )
    }

    /** `aside { width: clamp(282px, 22vw, 365px) }` */
    fun asideWidth(window: DpSize): Dp {
        return (window.width * ShellDimens.ASIDE_WIDTH_VW)
            .coerceIn(
                minimumValue = ShellDimens.ASIDE_WIDTH_MIN,
                maximumValue = ShellDimens.ASIDE_WIDTH_MAX,
            )
    }

    /** `.canvas` horizontal padding: `clamp(16px, 2vw, 40px)`, 16 at ≤ 1350. */
    fun canvasPaddingH(window: DpSize): Dp {
        if (isCompact(window)) return CanvasDimens.CANVAS_PADDING_COMPACT
        return (window.width * CanvasDimens.CANVAS_PADDING_H_VW)
            .coerceIn(
                minimumValue = CanvasDimens.CANVAS_PADDING_H_MIN,
                maximumValue = CanvasDimens.CANVAS_PADDING_H_MAX,
            )
    }

    /** `.pathFile { max-width: clamp(225px, 16vw, 270px) }`: the bound-file chip in the area bar. */
    fun bindingChipMaxWidth(window: DpSize): Dp {
        return (window.width * LongExpressionDimens.PATH_FILE_VW)
            .coerceIn(
                minimumValue = LongExpressionDimens.PATH_FILE_MIN,
                maximumValue = LongExpressionDimens.PATH_FILE_MAX,
            )
    }

    /** `.preview { max-height: 34vh }`; 22vh for a long-expression rule at window height ≤ 800. */
    fun dockMaxHeight(window: DpSize, longExpression: Boolean): Dp {
        val fraction = if (longExpression && isShort(window)) {
            DockDimens.PREVIEW_MAX_FRACTION_SHORT
        } else {
            DockDimens.PREVIEW_MAX_FRACTION
        }
        return window.height * fraction
    }
}
