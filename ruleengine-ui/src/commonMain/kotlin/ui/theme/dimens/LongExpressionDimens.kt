package ui.theme.dimens

import androidx.compose.ui.unit.dp

/**
 * Keyed sums, joins and long paths (design-tokens.md §4.6). `LONG_` values apply to the long-expression
 * layout (`.monthly`), `SHORT_` values to it at window height ≤ 800 (see [ResponsiveDimens.isShort]).
 */
object LongExpressionDimens {
    /** `.pathFile { max-width: clamp(225px, 16vw, 270px) }`, lower bound. */
    val PATH_FILE_MIN = 225.dp

    /** `.pathFile { max-width: clamp(225px, 16vw, 270px) }`, fraction of the window width. */
    const val PATH_FILE_VW = 0.16f

    /** `.pathFile { max-width: clamp(225px, 16vw, 270px) }`, upper bound. */
    val PATH_FILE_MAX = 270.dp

    /** `@media (max-width: 1400px) { main > .bar:first-child .pathFile { padding-inline: 4px } }` */
    val PATH_FILE_PADDING_H_WIDE = 4.dp

    /** `@media (max-width: 1400px) { main > .bar:first-child .pathFile { gap: 4px } }` */
    val PATH_FILE_GAP_WIDE = 4.dp

    /** `compactFile()` in `paths.js`: names longer than this are shortened. */
    const val COMPACT_NAME_LIMIT = 19

    /** `compactFile()`: characters kept before the `…`. */
    const val COMPACT_NAME_HEAD = 7

    /** `compactFile()`: characters kept after the `…`. */
    const val COMPACT_NAME_TAIL = 10

    /** `.pathChoices { grid-template-columns: repeat(auto-fit, minmax(min(204px, 100%), 1fr)) }` */
    val CHOICES_MIN_WIDTH = 204.dp

    /** `.pathChoices { gap: 7px }` */
    val CHOICES_GAP = 7.dp

    /** `.pathChoice { padding: 9px }` */
    val CHOICE_PADDING = 9.dp

    /** `@media (max-height: 800px) { .monthly .pathChoice { padding: 6px } }` */
    val CHOICE_PADDING_SHORT = 6.dp

    /** `.pathChoice.on { box-shadow: inset 0 0 0 1px var(--primary) }` */
    val CHOICE_SELECTED_RING = 1.dp

    /** `.pathChoice small { margin-top: 3px }` */
    val CHOICE_META_TOP = 3.dp

    /** `.pathSteps { gap: 6px }`, also between the parts of one step. */
    val STEPS_GAP = 6.dp

    /** `.pathSteps { padding: 12px }`, background `Bg`. */
    val STEPS_PADDING = 12.dp

    /** `.pathSteps { border-radius: 8px }` */
    val STEPS_RADIUS = 8.dp

    /** `.pathSteps small, .calculation > span { width: 85px }` */
    val STEPS_LABEL_WIDTH = 85.dp

    /** Compound filter drawer: the join column, wide enough for `AND`, so parts line up (no prototype rule). */
    val FILTER_JOIN_WIDTH = 44.dp

    /** Compound filter drawer: the NOT column, wide enough for the checked `✓ NOT`. */
    val FILTER_NOT_WIDTH = 68.dp

    /** Compound filter drawer: the part number column (`2.1.3`). */
    val FILTER_NUMBER_WIDTH = 36.dp

    /** `.calculation { padding: 7px 10px }` (the later rule wins over `.pathSteps, .calculation`). */
    val CALCULATION_PADDING_V = 7.dp

    /** `.calculation { padding: 7px 10px }` */
    val CALCULATION_PADDING_H = 10.dp

    /** `.calculation[open] code { margin-top: 8px }` */
    val CALCULATION_CODE_MARGIN_TOP = 8.dp

    /** `.sourceItem { border-radius: 8px }`, 1 dp border. */
    val SOURCE_ITEM_RADIUS = 8.dp

    /** `.sourceItem .removeSource { padding: 5px 8px }`, 1 dp start divider. */
    val REMOVE_SOURCE_PADDING_V = 5.dp

    /** `.sourceItem .removeSource { padding: 5px 8px }` */
    val REMOVE_SOURCE_PADDING_H = 8.dp

    /** `.sourceItem .removeSource svg { width: 15px; height: 15px }` */
    val REMOVE_SOURCE_ICON = 15.dp

    /** `.sourceItem .removeSource { border-radius: 0 7px 7px 0 }`: end corners only. */
    val REMOVE_SOURCE_RADIUS = 7.dp

    /** `.sourcePicker { max-height: 30vh }`, fraction of the window height. */
    const val PICKER_MAX_FRACTION = 0.30f

    /** `.sourcePicker { border-radius: 8px }`, 1 dp border. */
    val PICKER_RADIUS = 8.dp

    /** `.sourcePicker .sourceOption { padding: 10px 12px }`, 1 dp divider between options. */
    val PICKER_OPTION_PADDING_V = 10.dp

    /** `.sourcePicker .sourceOption { padding: 10px 12px }` */
    val PICKER_OPTION_PADDING_H = 12.dp

    /** `.sourcePicker .sourceOption { gap: 12px }` */
    val PICKER_OPTION_GAP = 12.dp

    /** `.sourceOption small { padding: 4px 0 }` (warning under an option). */
    val PICKER_WARNING_PADDING_V = 4.dp

    /** `#sourceEmpty { padding: 12px }` */
    val PICKER_EMPTY_PADDING = 12.dp

    /** `.restoreSource { padding: 2px 10px }`, background `PrimaryGlow`. */
    val RESTORE_PADDING_V = 2.dp

    /** `.restoreSource { padding: 2px 10px }` */
    val RESTORE_PADDING_H = 10.dp

    /** `.restoreSource { border-radius: 6px }` */
    val RESTORE_RADIUS = 6.dp

    /** `.sourcesTitle .primary { padding: 5px 10px }` */
    val ADD_SOURCE_PADDING_V = 5.dp

    /** `.sourcesTitle .primary { padding: 5px 10px }` */
    val ADD_SOURCE_PADDING_H = 10.dp

    /** `.pathDetail label { min-width: min(210px, 100%) }` */
    val DETAIL_LABEL_MIN = 210.dp

    /** `.pathDetail { scroll-margin: 10px }` */
    val DETAIL_SCROLL_MARGIN = 10.dp

    /** `.complexRule { margin: 8px 0 }` */
    val COMPLEX_RULE_MARGIN_V = 8.dp

    /** `.complexRule .logic { padding-block: 3px }` */
    val COMPLEX_GROUP_PADDING_V = 3.dp

    /** `.monthly .summary { margin-bottom: 10px }` (the later of two rules). */
    val LONG_SUMMARY_MARGIN_BOTTOM = 10.dp

    /** `.monthly .col { gap: 8px }` */
    val LONG_COL_GAP = 8.dp

    /** `.monthly .logic { margin-block: 2px }` */
    val LONG_GROUP_MARGIN_V = 2.dp

    /** `.monthly .section { padding: 10px 14px }` (wins over the compact `.section` padding). */
    val LONG_SECTION_PADDING_V = 10.dp

    /** `.monthly .section { padding: 10px 14px }` */
    val LONG_SECTION_PADDING_H = 14.dp

    /** `@media (max-height: 800px) { .monthly { padding-block: 10px } }` (canvas top and bottom). */
    val SHORT_CANVAS_PADDING_V = 10.dp

    /** `@media (max-height: 800px) { .monthly .summary { margin: 2px 0 8px } }`, top. */
    val SHORT_SUMMARY_MARGIN_TOP = 2.dp

    /**
     * Bottom margin of `.monthly .summary` at height ≤ 800: the media rule says 8, but the later
     * `.monthly .summary { margin-bottom: 10px }` has the same specificity and wins, so 10 renders.
     */
    val SHORT_SUMMARY_MARGIN_BOTTOM = 10.dp

    /** `@media (max-height: 800px) { .monthly .col { gap: 5px } }` */
    val SHORT_COL_GAP = 5.dp
}
