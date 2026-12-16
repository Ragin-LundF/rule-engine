package ui.components.header

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import ui.components.header.model.AreaBarSpacing
import ui.components.header.model.BarDensity
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.LongExpressionDimens
import ui.theme.dimens.ResponsiveDimens

/**
 * How much of itself a bar of [width] can show.
 *
 * A function rather than a `when` inside the header so the thresholds are one fact with one test,
 * instead of a pair of numbers repeated in every bar that needs to shrink.
 *
 * The thresholds are arguments because headers are not the same size: the defaults suit a two-tab area
 * with a couple of actions, while the five-tab Rules header needs a good 300 dp more before it can hold
 * every label. A single global pair would either strip the small headers early or overflow the large
 * one — and overflowing is what this whole mechanism exists to prevent.
 */
fun densityFor(
    width: Dp,
    fullWidth: Dp = CanvasDimens.AREA_BAR_FULL_MIN_WIDTH,
    compactWidth: Dp = CanvasDimens.AREA_BAR_COMPACT_MIN_WIDTH,
): BarDensity {
    return when {
        width >= fullWidth -> BarDensity.FULL
        width >= compactWidth -> BarDensity.COMPACT
        else -> BarDensity.MINIMAL
    }
}

/**
 * The area bar's spacing for a [window] (D-9): `main > .bar:first-child` tightens at ≤ 1400 and, being more
 * specific than the general `.bar` rule, keeps those values at ≤ 1350.
 */
fun areaBarSpacing(window: DpSize): AreaBarSpacing {
    if (!ResponsiveDimens.isWide(window = window)) {
        return AreaBarSpacing(
            paddingH = CanvasDimens.BAR_PADDING_H,
            gap = CanvasDimens.BAR_GAP,
            bindingPaddingH = ControlDimens.CONTROL_PADDING_H,
            bindingGap = ControlDimens.CONTROL_GAP,
            primaryPaddingH = ControlDimens.CONTROL_PADDING_H,
        )
    }
    return AreaBarSpacing(
        paddingH = CanvasDimens.AREA_BAR_PADDING_H_WIDE,
        gap = CanvasDimens.AREA_BAR_GAP_WIDE,
        bindingPaddingH = LongExpressionDimens.PATH_FILE_PADDING_H_WIDE,
        bindingGap = LongExpressionDimens.PATH_FILE_GAP_WIDE,
        primaryPaddingH = CanvasDimens.PRIMARY_PADDING_H_TIGHT,
    )
}
