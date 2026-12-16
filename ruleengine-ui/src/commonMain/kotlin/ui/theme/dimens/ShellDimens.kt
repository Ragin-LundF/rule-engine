package ui.theme.dimens

import androidx.compose.ui.unit.dp

/**
 * Window, app bar, rail, navigator, aside and footer (design-tokens.md §4.2). Widths and heights include
 * their 1 dp border (`box-sizing: border-box`). `_COMPACT` / `_NARROW` values apply at the
 * [ResponsiveDimens] breakpoints of the same name.
 */
object ShellDimens {
    /** `#app { min-width: 760px }` */
    val MIN_WINDOW_WIDTH = 760.dp

    /** `header { height: 60px }`, including the 1 dp bottom border. */
    val APP_BAR_HEIGHT = 60.dp

    /** `header { padding: 0 18px }` */
    val APP_BAR_PADDING_H = 18.dp

    /** `@media (max-width: 1140px) { header { padding: 0 8px } }` */
    val APP_BAR_PADDING_H_NARROW = 8.dp

    /** `header { gap: 10px }` */
    val APP_BAR_GAP = 10.dp

    /** `@media (max-width: 1140px) { header { gap: 4px } }` */
    val APP_BAR_GAP_NARROW = 4.dp

    /** `.logo { padding: 6px }`: 6 + 22 + 6 = 34 dp box. */
    val LOGO_PADDING = 6.dp

    /** `.logo { border-radius: 9px }` */
    val LOGO_RADIUS = 9.dp

    /** `.logo svg { width: 22px; height: 22px }` */
    val LOGO_ICON = 22.dp

    /** `.sep { width: 1px }` */
    val SEPARATOR_WIDTH = 1.dp

    /** `.sep { height: 23px }` */
    val SEPARATOR_HEIGHT = 23.dp

    /** `.sep { margin: 0 5px }` */
    val SEPARATOR_MARGIN_H = 5.dp

    /** `footer { padding: 4px 16px }`, 1 dp top border. */
    val FOOTER_PADDING_V = 4.dp

    /** `footer { padding: 4px 16px }` */
    val FOOTER_PADDING_H = 16.dp

    /** `.rail { width: 84px }`, including the 1 dp right border. */
    val RAIL_WIDTH = 84.dp

    /** `@media (max-width: 1350px) { .rail { width: 72px } }` */
    val RAIL_WIDTH_COMPACT = 72.dp

    /** `.rail { padding: 14px 7px }` */
    val RAIL_PADDING_V = 14.dp

    /** `.rail { padding: 14px 7px }` */
    val RAIL_PADDING_H = 7.dp

    /** `.rail { gap: 6px }` */
    val RAIL_GAP = 6.dp

    /** `.rail button { padding: 11px 2px }` */
    val RAIL_ITEM_PADDING_V = 11.dp

    /** `.rail button { padding: 11px 2px }` */
    val RAIL_ITEM_PADDING_H = 2.dp

    /** `.rail button { gap: 5px }` */
    val RAIL_ITEM_GAP = 5.dp

    /** `.rail svg { width: 20px; height: 20px }` */
    val RAIL_ICON = 20.dp

    /** `nav { width: clamp(235px, 19vw, 318px) }`, lower bound. */
    val NAV_WIDTH_MIN = 235.dp

    /** `nav { width: clamp(235px, 19vw, 318px) }`, fraction of the window width. */
    const val NAV_WIDTH_VW = 0.19f

    /** `nav { width: clamp(235px, 19vw, 318px) }`, upper bound. */
    val NAV_WIDTH_MAX = 318.dp

    /** `nav { padding: 14px 12px }` */
    val NAV_PADDING_V = 14.dp

    /** `nav { padding: 14px 12px }` */
    val NAV_PADDING_H = 12.dp

    /** `nav input { margin: 12px 0 }` */
    val NAV_SEARCH_MARGIN_V = 12.dp

    /** `.pathLaunch { padding: 8px }` (sample link under the search). */
    val NAV_LAUNCH_PADDING = 8.dp

    /** `.pathLaunch { margin: 0 0 8px }` */
    val NAV_LAUNCH_MARGIN_BOTTOM = 8.dp

    /** `.file { margin-top: 8px }` */
    val NAV_FILE_MARGIN_TOP = 8.dp

    /** `.file { padding: 6px }` */
    val NAV_FILE_PADDING = 6.dp

    /** `.navRule { padding: 10px 8px }` */
    val NAV_RULE_PADDING_V = 10.dp

    /** `.navRule { padding: 10px 8px }` */
    val NAV_RULE_PADDING_H = 8.dp

    /** `@media (max-width: 1350px) { .navRule { padding-inline: 5px } }` */
    val NAV_RULE_PADDING_H_COMPACT = 5.dp

    /** `.navRule { gap: 10px }` */
    val NAV_RULE_GAP = 10.dp

    /** `.navRule { margin: 2px 0 }` */
    val NAV_RULE_MARGIN_V = 2.dp

    /** `inset 3px 0` shadow of `.navRule.on`, `.editor` and `.line.active`. */
    val SELECTED_BAR = 3.dp

    /** `.navRule small { margin-top: 4px }` */
    val NAV_RULE_META_TOP = 4.dp

    /** `aside { width: clamp(282px, 22vw, 365px) }`, lower bound. */
    val ASIDE_WIDTH_MIN = 282.dp

    /** `aside { width: clamp(282px, 22vw, 365px) }`, fraction of the window width. */
    const val ASIDE_WIDTH_VW = 0.22f

    /** `aside { width: clamp(282px, 22vw, 365px) }`, upper bound. */
    val ASIDE_WIDTH_MAX = 365.dp

    /** `aside .section { padding: 16px }` (wins over the compact `.section` padding). */
    val ASIDE_SECTION_PADDING = 16.dp

    /** `aside textarea { height: 158px }` */
    val ASIDE_RECORD_HEIGHT = 158.dp

    /** `aside { box-shadow: -10px 0 30px }` at ≤ 1140, colour `BrandColors.OVERLAY_SHADOW`. */
    val ASIDE_OVERLAY_SHADOW_OFFSET_X = (-10).dp

    /** `aside { box-shadow: -10px 0 30px }` at ≤ 1140. */
    val ASIDE_OVERLAY_SHADOW_BLUR = 30.dp

    /**
     * `panel = innerWidth >= 1140` in `workbench.js`: the aside starts open from this width. At exactly 1140 it
     * is open and also overlays (`isNarrow`), as in the prototype; keep it.
     */
    val PANEL_OPEN_DEFAULT_MIN_WIDTH = 1140.dp
}
