package ui.theme.dimens

import androidx.compose.ui.unit.dp

/**
 * Area bar, trail, canvas, outline, board and test (design-tokens.md §4.3). `_WIDE` values apply to the area
 * bar (`main > .bar:first-child`) at ≤ 1400, `_COMPACT` values at ≤ 1350 (see [ResponsiveDimens]).
 */
object CanvasDimens {
    /** `.bar { padding: 9px 16px }` */
    val BAR_PADDING_V = 9.dp

    /** `.bar { padding: 9px 16px }` */
    val BAR_PADDING_H = 16.dp

    /** `@media (max-width: 1400px) { main > .bar:first-child { padding-inline: 8px } }` */
    val AREA_BAR_PADDING_H_WIDE = 8.dp

    /** `@media (max-width: 1350px) { .bar { padding-inline: 10px } }` (not the area bar, not the dock bar). */
    val BAR_PADDING_H_COMPACT = 10.dp

    /** `.bar { gap: 8px }` */
    val BAR_GAP = 8.dp

    /** `@media (max-width: 1400px) { main > .bar:first-child { gap: 2px } }` */
    val AREA_BAR_GAP_WIDE = 2.dp

    /** `@media (max-width: 1350px) { .bar { gap: 4px } }` (not the area bar). */
    val BAR_GAP_COMPACT = 4.dp

    /** No CSS value (D-9): a two-tab area bar measured at or above this panel width shows every label. */
    val AREA_BAR_FULL_MIN_WIDTH = 900.dp

    /** No CSS value (D-9): at or above this panel width only the secondary actions drop their labels. */
    val AREA_BAR_COMPACT_MIN_WIDTH = 620.dp

    /** No CSS value (D-9): the five-tab Rules bar needs this much panel before it shows every label. */
    val RULES_BAR_FULL_MIN_WIDTH = 1_080.dp

    /** No CSS value (D-9): the Rules bar's tabs keep their words down to this panel width. */
    val RULES_BAR_COMPACT_MIN_WIDTH = 800.dp

    /** `.tabs { gap: 2px }` */
    val TABS_GAP = 2.dp

    /** `.tabs button { padding: 7px 11px }` */
    val TAB_PADDING_V = 7.dp

    /** `.tabs button { padding: 7px 11px }` */
    val TAB_PADDING_H = 11.dp

    /** `@media (max-width: 1400px) { main > .bar:first-child .tabs button { padding-inline: 5px } }` */
    val AREA_TAB_PADDING_H_WIDE = 5.dp

    /** `@media (max-width: 1350px) { .tabs button { padding-inline: 7px } }` (not the area bar). */
    val TAB_PADDING_H_COMPACT = 7.dp

    /** `@media (max-width: 1400px) { main > .bar:first-child .primary { padding-inline: 7px } }` */
    val PRIMARY_PADDING_H_TIGHT = 7.dp

    /** `.trail { padding: 5px 16px }` */
    val TRAIL_PADDING_V = 5.dp

    /** `.trail { padding: 5px 16px }` */
    val TRAIL_PADDING_H = 16.dp

    /** `.trail { gap: 4px }` */
    val TRAIL_GAP = 4.dp

    /** `.trail button { min-height: 24px }` */
    val TRAIL_BUTTON_MIN_HEIGHT = 24.dp

    /** `.trail button { padding: 3px 5px }` */
    val TRAIL_BUTTON_PADDING_V = 3.dp

    /** `.trail button { padding: 3px 5px }` */
    val TRAIL_BUTTON_PADDING_H = 5.dp

    /** `.canvas { padding: 22px clamp(16px, 2vw, 40px) 32px }`, top. */
    val CANVAS_PADDING_TOP = 22.dp

    /** `.canvas { padding: 22px clamp(16px, 2vw, 40px) 32px }`, bottom. */
    val CANVAS_PADDING_BOTTOM = 32.dp

    /** `@media (max-width: 1350px) { .canvas { padding: 16px } }`, all sides. */
    val CANVAS_PADDING_COMPACT = 16.dp

    /** `.canvas` horizontal padding `clamp(16px, 2vw, 40px)`, lower bound. */
    val CANVAS_PADDING_H_MIN = 16.dp

    /** `.canvas` horizontal padding `clamp(16px, 2vw, 40px)`, fraction of the window width. */
    const val CANVAS_PADDING_H_VW = 0.02f

    /** `.canvas` horizontal padding `clamp(16px, 2vw, 40px)`, upper bound. */
    val CANVAS_PADDING_H_MAX = 40.dp

    /** `.content { max-width: 1100px; margin: auto }` */
    val CONTENT_MAX_WIDTH = 1100.dp

    /** `.summary { margin-top: 6px }` */
    val SUMMARY_MARGIN_TOP = 6.dp

    /** `.summary { margin-bottom: 20px }` */
    val SUMMARY_MARGIN_BOTTOM = 20.dp

    /** `.box { border-radius: 10px }`, 1 dp border, clipped. */
    val BOX_RADIUS = 10.dp

    /** `.section { padding: 12px 15px }`; `.section + .section` has a 1 dp top divider. */
    val SECTION_PADDING_V = 12.dp

    /** `.section { padding: 12px 15px }` */
    val SECTION_PADDING_H = 15.dp

    /** `@media (max-width: 1350px) { .section { padding: 10px } }`, all sides. */
    val SECTION_PADDING_COMPACT = 10.dp

    /** `.logic { border-left: 2px solid #a6a4ed }` */
    val GROUP_RAIL = 2.dp

    /** `.logic { margin: 6px 0 6px 10px }`, top and bottom. */
    val GROUP_MARGIN_V = 6.dp

    /** `.logic { margin: 6px 0 6px 10px }`, start. */
    val GROUP_MARGIN_START = 10.dp

    /** `.logic { padding-left: 13px }` */
    val GROUP_PADDING_START = 13.dp

    /** `.cond { min-height: 39px }` */
    val ROW_MIN_HEIGHT = 39.dp

    /** `.cond { padding: 3px 0 }` */
    val ROW_PADDING_V = 3.dp

    /**
     * Horizontal padding inside a row, so its pick box and end icons do not touch the edge of its `Bg` mark. Production
     * only: `.cond` pads 0, but the browser's checkbox margin (4 px) and the 7 px `.cond button` padding around the end
     * icon keep the prototype's ends off the edge; one value, both sides.
     */
    val ROW_PADDING_H = 7.dp

    /** `.cond { gap: 5px }` */
    val ROW_GAP = 5.dp

    /** `.cond:hover, .selected { border-radius: 6px }` */
    val ROW_RADIUS = 6.dp

    /** `.cond button { min-height: 28px }` */
    val ROW_BUTTON_MIN_HEIGHT = 28.dp

    /** `.cond button { padding: 4px 7px }` */
    val ROW_BUTTON_PADDING_V = 4.dp

    /** `.cond button { padding: 4px 7px }` */
    val ROW_BUTTON_PADDING_H = 7.dp

    /** `.cond .num { min-width: 31px }` */
    val ROW_NUMBER_MIN_WIDTH = 31.dp

    /** `.join { min-width: 35px }` */
    val JOIN_MIN_WIDTH = 35.dp

    /**
     * Horizontal padding of one clickable token inside a row. Production only: the prototype draws a side as one
     * `.cond button` (7 px), but a row here is drillable per part, and 7 px around every part pulls `sum( orders .
     * total )` apart.
     */
    val ROW_TOKEN_PADDING_H = 3.dp

    /** `.editor { padding: 14px }` */
    val EDITOR_PADDING = 14.dp

    /** `.complexRule .editor { padding: 12px }` */
    val EDITOR_PADDING_COMPLEX = 12.dp

    /** `.editor { margin: 5px 0 }` */
    val EDITOR_MARGIN_V = 5.dp

    /** `.editor { border-radius: 8px }`, 1 dp border, `SELECTED_BAR` primary start bar. */
    val EDITOR_RADIUS = 8.dp

    /** `.result { border-radius: 7px }` */
    val RESULT_RADIUS = 7.dp

    /** `.result { padding: 11px }` */
    val RESULT_PADDING = 11.dp

    /** `.result { margin-top: 10px }` */
    val RESULT_MARGIN_TOP = 10.dp

    /** `.cards { grid-template-columns: repeat(auto-fit, minmax(min(260px, 100%), 1fr)) }` */
    val CARDS_MIN_WIDTH = 260.dp

    /** `.cards { gap: 14px }` */
    val CARDS_GAP = 14.dp

    /** App-only (T-631): the coloured rail at the start edge of a card or section that names its kind. */
    val ACCENT_RAIL_WIDTH = 3.dp

    /** `.lanes { grid-template-columns: repeat(3, minmax(170px, 1fr)) }`, column minimum. */
    val LANES_MIN_WIDTH = 170.dp

    /** `.lanes { grid-template-columns: repeat(3, minmax(170px, 1fr)) }`, column count. */
    const val LANES_COLUMNS = 3

    /** `.lanes { gap: 10px }` */
    val LANES_GAP = 10.dp

    /** `.ribbon { gap: 7px }` */
    val RIBBON_GAP = 7.dp

    /** `.ribbon { padding-bottom: 10px }` */
    val RIBBON_PADDING_BOTTOM = 10.dp

    /** `.ribbon button { max-width: 210px }` */
    val RIBBON_CARD_MAX = 210.dp

    /** `.split { grid-template-columns: minmax(190px, 32%) 1fr }`, lower bound. */
    val SPLIT_LEFT_MIN = 190.dp

    /** `.split { grid-template-columns: minmax(190px, 32%) 1fr }`, fraction of the parent width. */
    const val SPLIT_LEFT_FRACTION = 0.32f

    /** `.split { gap: 18px }` */
    val SPLIT_GAP = 18.dp

    /** `@media (max-width: 1140px) { .split > div { margin-bottom: 14px } }`: the split stacks. */
    val SPLIT_STACK_GAP = 14.dp

    /** `.split textarea { height: 240px }` */
    val TEST_INPUT_HEIGHT = 240.dp

    /** `.flow { border-left: 2px solid }` */
    val FLOW_RAIL = 2.dp

    /** `.flow { padding-left: 16px }` */
    val FLOW_PADDING_START = 16.dp

    /** `.flow { margin-left: 10px }` */
    val FLOW_MARGIN_START = 10.dp

    /** `.flow > button { margin: 6px 0 }` */
    val FLOW_ITEM_MARGIN_V = 6.dp

    /** `.source { height: 52vh }`, fraction of the window height, vertically resizable. */
    const val CODE_SOURCE_HEIGHT_FRACTION = 0.52f

    /** The least the Code editor can be dragged down to; not in the mock-up, which has no floor. */
    val CODE_SOURCE_MIN_HEIGHT = 120.dp

    /** C-23 `Column gap 12`: between the file row and the editor. */
    val CODE_COLUMN_GAP = 12.dp

    /** Space between the line numbers and the gutter's right edge. */
    val CODE_GUTTER_END_PADDING = 8.dp

    /** `td, th { padding: 12px 8px }`, 1 dp bottom border. */
    val TABLE_CELL_PADDING_V = 12.dp

    /** `td, th { padding: 12px 8px }` */
    val TABLE_CELL_PADDING_H = 8.dp

    /** **No CSS value**: the Rule, Conditions and Outcomes columns share the row 26 : 46 : 28. */
    const val TABLE_RULE_WEIGHT = 0.26f
    const val TABLE_CONDITIONS_WEIGHT = 0.46f
    const val TABLE_OUTCOMES_WEIGHT = 0.28f

    /** **No CSS value**: between the lines of one table cell. */
    val TABLE_LINE_GAP = 2.dp

    /** **No CSS value**: between the badges of one table cell. */
    val TABLE_BADGE_GAP = 4.dp
}
