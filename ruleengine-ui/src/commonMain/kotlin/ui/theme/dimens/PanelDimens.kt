package ui.theme.dimens

import androidx.compose.ui.unit.dp

/**
 * Sizes of the screens that predate the workbench redesign (manifest editor, diagnostics, autocompletion,
 * ordered lists, code editors, legacy diagrams). **No CSS values**: every value is kept as it was in the
 * composable. Spacing uses a plain scale (`SPACE_n` = n dp) and corners `RADIUS_n`; sizes with a role have a name.
 */
object PanelDimens {
    val SPACE_0 = 0.dp
    val SPACE_1 = 1.dp
    val SPACE_2 = 2.dp
    val SPACE_3 = 3.dp
    val SPACE_4 = 4.dp
    val SPACE_5 = 5.dp
    val SPACE_6 = 6.dp
    val SPACE_7 = 7.dp
    val SPACE_8 = 8.dp
    val SPACE_9 = 9.dp
    val SPACE_10 = 10.dp
    val SPACE_12 = 12.dp
    val SPACE_14 = 14.dp
    val SPACE_15 = 15.dp
    val SPACE_16 = 16.dp
    val SPACE_20 = 20.dp
    val SPACE_48 = 48.dp

    val RADIUS_3 = 3.dp
    val RADIUS_4 = 4.dp
    val RADIUS_6 = 6.dp
    val RADIUS_8 = 8.dp
    val RADIUS_12 = 12.dp

    /** A divider thinner than [ControlDimens.BORDER]. */
    val HAIRLINE = 0.5.dp

    /** The stroke of a legacy diagram connector. */
    val CONNECTOR_STROKE = 1.5.dp

    /** The diagnostics list's height. */
    val DIAGNOSTICS_LIST_HEIGHT = 160.dp

    /** The diagnostics detail box's height. */
    val DIAGNOSTICS_DETAIL_HEIGHT = 130.dp

    /** The height of a diagnostic's quick-fix button. */
    val DIAGNOSTIC_ACTION_HEIGHT = 24.dp

    /** The severity dot of a diagnostic row. */
    val DIAGNOSTIC_DOT = 7.dp

    /** Hint and quick-fix lines sit under the message: dot plus gap. */
    val DIAGNOSTIC_DETAIL_INDENT = 15.dp

    /** The autocompletion popup's width. */
    val DROPDOWN_WIDTH = 260.dp

    /** The autocompletion popup's shadow. */
    val DROPDOWN_ELEVATION = 8.dp

    /** An ordered list editor narrower than this stacks its parts. */
    val ORDERED_LIST_STACK_BELOW = 260.dp

    /** The hit size of an ordered list's small buttons. */
    val ORDERED_LIST_TOUCH_TARGET = 22.dp

    /** The dock keeps at least this much canvas height. */
    val MIN_CANVAS_HEIGHT = 170.dp

    /** The severity column of the dock check list. */
    val CHECK_LEVEL_WIDTH = 52.dp

    /** The right panel's width while collapsed. */
    val COLLAPSED_PANEL_WIDTH = 56.dp

    /** The desktop window's first width. */
    val DEFAULT_WINDOW_WIDTH = 1440.dp

    /** The desktop window's first height. */
    val DEFAULT_WINDOW_HEIGHT = 900.dp

    /** The line-number column of the main code editor. */
    val EDITOR_LINE_NUMBER_WIDTH = 48.dp

    /** The main code editor's minimum height. */
    val EDITOR_MIN_HEIGHT = 200.dp
}
