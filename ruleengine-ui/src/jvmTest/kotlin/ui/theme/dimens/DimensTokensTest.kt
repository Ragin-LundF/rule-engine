package ui.theme.dimens

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The executable copy of design-tokens.md §4. Each object's constants are read reflectively, so a token added
 * without a pin here fails too. `Dp` tokens are compared by their dp value (1 CSS px = 1 dp).
 */
class DimensTokensTest {

    @Test
    fun `control tokens match the token table`() {
        assertTokens(holder = ControlDimens, expected = controlTable)
    }

    @Test
    fun `shell tokens match the token table`() {
        assertTokens(holder = ShellDimens, expected = shellTable)
    }

    @Test
    fun `canvas tokens match the token table`() {
        assertTokens(holder = CanvasDimens, expected = canvasTable)
    }

    @Test
    fun `dock tokens match the token table`() {
        assertTokens(holder = DockDimens, expected = dockTable)
    }

    @Test
    fun `diagram tokens match the token table`() {
        assertTokens(holder = DiagramDimens, expected = diagramTable)
    }

    @Test
    fun `long-expression tokens match the token table`() {
        assertTokens(holder = LongExpressionDimens, expected = longExpressionTable)
    }

    @Test
    fun `surface tokens match the token table`() {
        assertTokens(holder = SurfaceDimens, expected = surfaceTable)
    }

    @Test
    fun `panel tokens keep the values of the older screens`() {
        assertTokens(holder = PanelDimens, expected = panelTable)
    }

    @Test
    fun `breakpoints match the token table`() {
        assertTokens(holder = ResponsiveDimens, expected = responsiveTable)
    }

    @Test
    fun `responsive widths match the computed table at the three verification sizes`() {
        val rows = listOf(
            ComputedRow(
                window = DpSize(width = 1280.dp, height = 720.dp),
                rail = 72f,
                navigator = 243.2f,
                aside = 282f,
                centre = 682.8f,
                canvasPaddingH = 16f,
                content = 650.8f,
                chipMax = 225f,
                dockMax = 244.8f,
                longExpressionDockMax = 158.4f,
            ),
            ComputedRow(
                window = DpSize(width = 1536.dp, height = 864.dp),
                rail = 84f,
                navigator = 291.84f,
                aside = 337.92f,
                centre = 822.24f,
                canvasPaddingH = 30.72f,
                content = 760.8f,
                chipMax = 245.76f,
                dockMax = 293.76f,
                longExpressionDockMax = 293.76f,
            ),
            ComputedRow(
                window = DpSize(width = 1920.dp, height = 1080.dp),
                rail = 84f,
                navigator = 318f,
                aside = 365f,
                centre = 1153f,
                canvasPaddingH = 38.4f,
                content = 1076.2f,
                chipMax = 270f,
                dockMax = 367.2f,
                longExpressionDockMax = 367.2f,
            ),
        )
        rows.forEach { row -> assertComputedRow(row = row) }
    }

    @Test
    fun `breakpoint predicates are inclusive at their edge`() {
        assertTrue(actual = ResponsiveDimens.isWide(window = width(value = 1400f)))
        assertFalse(actual = ResponsiveDimens.isWide(window = width(value = 1401f)))
        assertTrue(actual = ResponsiveDimens.isCompact(window = width(value = 1350f)))
        assertFalse(actual = ResponsiveDimens.isCompact(window = width(value = 1351f)))
        assertTrue(actual = ResponsiveDimens.isNarrow(window = width(value = 1140f)))
        assertFalse(actual = ResponsiveDimens.isNarrow(window = width(value = 1141f)))
        assertTrue(actual = ResponsiveDimens.isShort(window = DpSize(width = 1920.dp, height = 800.dp)))
        assertFalse(actual = ResponsiveDimens.isShort(window = DpSize(width = 1920.dp, height = 801.dp)))
    }

    @Test
    fun `rail and canvas padding switch at the compact edge`() {
        assertDp(expected = 72f, actual = ResponsiveDimens.railWidth(window = width(value = 1350f)))
        assertDp(expected = 84f, actual = ResponsiveDimens.railWidth(window = width(value = 1351f)))
        assertDp(expected = 16f, actual = ResponsiveDimens.canvasPaddingH(window = width(value = 1350f)))
        assertDp(expected = 27.02f, actual = ResponsiveDimens.canvasPaddingH(window = width(value = 1351f)))
    }

    @Test
    fun `clamped widths stop at their bounds`() {
        val smallest = width(value = 760f)
        val huge = width(value = 3000f)
        assertDp(expected = 235f, actual = ResponsiveDimens.navigatorWidth(window = smallest))
        assertDp(expected = 318f, actual = ResponsiveDimens.navigatorWidth(window = huge))
        assertDp(expected = 282f, actual = ResponsiveDimens.asideWidth(window = smallest))
        assertDp(expected = 365f, actual = ResponsiveDimens.asideWidth(window = huge))
        assertDp(expected = 40f, actual = ResponsiveDimens.canvasPaddingH(window = huge))
        assertDp(expected = 225f, actual = ResponsiveDimens.bindingChipMaxWidth(window = smallest))
        assertDp(expected = 270f, actual = ResponsiveDimens.bindingChipMaxWidth(window = huge))
    }

    @Test
    fun `long-expression dock shrinks only at the short edge`() {
        val short = DpSize(width = 1920.dp, height = 800.dp)
        val tall = DpSize(width = 1920.dp, height = 801.dp)
        assertDp(expected = 176f, actual = ResponsiveDimens.dockMaxHeight(window = short, longExpression = true))
        assertDp(expected = 272f, actual = ResponsiveDimens.dockMaxHeight(window = short, longExpression = false))
        assertDp(expected = 272.34f, actual = ResponsiveDimens.dockMaxHeight(window = tall, longExpression = true))
    }

    private val controlTable = mapOf(
        "CONTROL_MIN_HEIGHT" to 32f,
        "CONTROL_PADDING_V" to 7f,
        "CONTROL_PADDING_H" to 10f,
        "CONTROL_RADIUS" to 7f,
        "BORDER" to 1f,
        "CONTROL_GAP" to 8f,
        "LINK_PADDING_V" to 4f,
        "LINK_PADDING_H" to 6f,
        "ICON_BUTTON_PADDING" to 5f,
        "ICON" to 17f,
        "ICON_SMALL" to 12f,
        "EDITOR_FIELDS_MIN_WIDTH" to 440f,
        "ICON_STROKE" to 1.8f,
        "FOCUS_RING" to 2f,
        "DISABLED_ALPHA" to 0.42f,
        "LABEL_GAP" to 5f,
        "LABEL_GUTTER" to 96f,
        "INSPECTOR_WIDE_MIN_WIDTH" to 480f,
        "FIELD_MARGIN_V" to 4f,
        "INSPECTOR_ADD_GAP" to 6f,
        "VALUE_FIELD_MIN_WIDTH" to 120f,
        "BETWEEN_BOUND_WIDTH" to 100f,
        "BETWEEN_BOUND_WIDTH_HINTED" to 140f,
        "TERM_OPERATOR_WIDTH" to 64f,
        "TAG_PADDING_V" to 3f,
        "TAG_PADDING_H" to 7f,
        "TAG_RADIUS" to 5f,
        "TAG_GAP" to 4f,
        "CHECKBOX" to 16f,
        "CHECKBOX_RADIUS" to 3f,
        "ROW_GAP" to 8f,
        "COL_GAP" to 12f,
        "PAD" to 18f,
        "BLOCK_GAP" to 12f,
        "SPLITTER_THICKNESS" to 12f,
        "SPLITTER_MARK_LONG" to 36f,
        "SPLITTER_MARK_THIN" to 3f,
        "SPLITTER_MARK_RADIUS" to 2f,
    )

    private val shellTable = mapOf(
        "MIN_WINDOW_WIDTH" to 760f,
        "APP_BAR_HEIGHT" to 60f,
        "APP_BAR_PADDING_H" to 18f,
        "APP_BAR_PADDING_H_NARROW" to 8f,
        "APP_BAR_GAP" to 10f,
        "APP_BAR_GAP_NARROW" to 4f,
        "LOGO_PADDING" to 6f,
        "LOGO_RADIUS" to 9f,
        "LOGO_ICON" to 22f,
        "SEPARATOR_WIDTH" to 1f,
        "SEPARATOR_HEIGHT" to 23f,
        "SEPARATOR_MARGIN_H" to 5f,
        "FOOTER_PADDING_V" to 4f,
        "FOOTER_PADDING_H" to 16f,
        "RAIL_WIDTH" to 84f,
        "RAIL_WIDTH_COMPACT" to 72f,
        "RAIL_PADDING_V" to 14f,
        "RAIL_PADDING_H" to 7f,
        "RAIL_GAP" to 6f,
        "RAIL_ITEM_PADDING_V" to 11f,
        "RAIL_ITEM_PADDING_H" to 2f,
        "RAIL_ITEM_GAP" to 5f,
        "RAIL_ICON" to 20f,
        "NAV_WIDTH_MIN" to 235f,
        "NAV_WIDTH_VW" to 0.19f,
        "NAV_WIDTH_MAX" to 318f,
        "NAV_PADDING_V" to 14f,
        "NAV_PADDING_H" to 12f,
        "NAV_SEARCH_MARGIN_V" to 12f,
        "NAV_LAUNCH_PADDING" to 8f,
        "NAV_LAUNCH_MARGIN_BOTTOM" to 8f,
        "NAV_FILE_MARGIN_TOP" to 8f,
        "NAV_FILE_PADDING" to 6f,
        "NAV_RULE_PADDING_V" to 10f,
        "NAV_RULE_PADDING_H" to 8f,
        "NAV_RULE_PADDING_H_COMPACT" to 5f,
        "NAV_RULE_GAP" to 10f,
        "NAV_RULE_MARGIN_V" to 2f,
        "SELECTED_BAR" to 3f,
        "NAV_RULE_META_TOP" to 4f,
        "ASIDE_WIDTH_MIN" to 282f,
        "ASIDE_WIDTH_VW" to 0.22f,
        "ASIDE_WIDTH_MAX" to 365f,
        "ASIDE_SECTION_PADDING" to 16f,
        "ASIDE_RECORD_HEIGHT" to 158f,
        "ASIDE_OVERLAY_SHADOW_OFFSET_X" to -10f,
        "ASIDE_OVERLAY_SHADOW_BLUR" to 30f,
        "PANEL_OPEN_DEFAULT_MIN_WIDTH" to 1140f,
    )

    private val canvasTable = mapOf(
        "BAR_PADDING_V" to 9f,
        "BAR_PADDING_H" to 16f,
        "AREA_BAR_PADDING_H_WIDE" to 8f,
        "BAR_PADDING_H_COMPACT" to 10f,
        "BAR_GAP" to 8f,
        "AREA_BAR_GAP_WIDE" to 2f,
        "BAR_GAP_COMPACT" to 4f,
        "AREA_BAR_FULL_MIN_WIDTH" to 900f,
        "AREA_BAR_COMPACT_MIN_WIDTH" to 620f,
        "RULES_BAR_FULL_MIN_WIDTH" to 1080f,
        "RULES_BAR_COMPACT_MIN_WIDTH" to 800f,
        "TABS_GAP" to 2f,
        "TAB_PADDING_V" to 7f,
        "TAB_PADDING_H" to 11f,
        "AREA_TAB_PADDING_H_WIDE" to 5f,
        "TAB_PADDING_H_COMPACT" to 7f,
        "PRIMARY_PADDING_H_TIGHT" to 7f,
        "TRAIL_PADDING_V" to 5f,
        "TRAIL_PADDING_H" to 16f,
        "TRAIL_GAP" to 4f,
        "TRAIL_BUTTON_MIN_HEIGHT" to 24f,
        "TRAIL_BUTTON_PADDING_V" to 3f,
        "TRAIL_BUTTON_PADDING_H" to 5f,
        "CANVAS_PADDING_TOP" to 22f,
        "CANVAS_PADDING_BOTTOM" to 32f,
        "CANVAS_PADDING_COMPACT" to 16f,
        "CANVAS_PADDING_H_MIN" to 16f,
        "CANVAS_PADDING_H_VW" to 0.02f,
        "CANVAS_PADDING_H_MAX" to 40f,
        "CONTENT_MAX_WIDTH" to 1100f,
        "SUMMARY_MARGIN_TOP" to 6f,
        "SUMMARY_MARGIN_BOTTOM" to 20f,
        "BOX_RADIUS" to 10f,
        "SECTION_PADDING_V" to 12f,
        "SECTION_PADDING_H" to 15f,
        "SECTION_PADDING_COMPACT" to 10f,
        "GROUP_RAIL" to 2f,
        "GROUP_MARGIN_V" to 6f,
        "GROUP_MARGIN_START" to 10f,
        "GROUP_PADDING_START" to 13f,
        "ROW_MIN_HEIGHT" to 39f,
        "ROW_PADDING_V" to 3f,
        "ROW_PADDING_H" to 7f,
        "ROW_GAP" to 5f,
        "ROW_RADIUS" to 6f,
        "ROW_BUTTON_MIN_HEIGHT" to 28f,
        "ROW_BUTTON_PADDING_V" to 4f,
        "ROW_BUTTON_PADDING_H" to 7f,
        "ROW_NUMBER_MIN_WIDTH" to 31f,
        "JOIN_MIN_WIDTH" to 35f,
        "ROW_TOKEN_PADDING_H" to 3f,
        "EDITOR_PADDING" to 14f,
        "EDITOR_PADDING_COMPLEX" to 12f,
        "EDITOR_MARGIN_V" to 5f,
        "EDITOR_RADIUS" to 8f,
        "RESULT_RADIUS" to 7f,
        "RESULT_PADDING" to 11f,
        "RESULT_MARGIN_TOP" to 10f,
        "CARDS_MIN_WIDTH" to 260f,
        "CARDS_GAP" to 14f,
        "ACCENT_RAIL_WIDTH" to 3f,
        "LANES_MIN_WIDTH" to 170f,
        "LANES_COLUMNS" to 3,
        "LANES_GAP" to 10f,
        "RIBBON_GAP" to 7f,
        "RIBBON_PADDING_BOTTOM" to 10f,
        "RIBBON_CARD_MAX" to 210f,
        "SPLIT_LEFT_MIN" to 190f,
        "SPLIT_LEFT_FRACTION" to 0.32f,
        "SPLIT_GAP" to 18f,
        "SPLIT_STACK_GAP" to 14f,
        "TEST_INPUT_HEIGHT" to 240f,
        "FLOW_RAIL" to 2f,
        "FLOW_PADDING_START" to 16f,
        "FLOW_MARGIN_START" to 10f,
        "FLOW_ITEM_MARGIN_V" to 6f,
        "CODE_SOURCE_HEIGHT_FRACTION" to 0.52f,
        "CODE_SOURCE_MIN_HEIGHT" to 120f,
        "CODE_COLUMN_GAP" to 12f,
        "CODE_GUTTER_END_PADDING" to 8f,
        "TABLE_CELL_PADDING_V" to 12f,
        "TABLE_CELL_PADDING_H" to 8f,
        "TABLE_RULE_WEIGHT" to 0.26f,
        "TABLE_CONDITIONS_WEIGHT" to 0.46f,
        "TABLE_OUTCOMES_WEIGHT" to 0.28f,
        "TABLE_LINE_GAP" to 2f,
        "TABLE_BADGE_GAP" to 4f,
    )

    private val dockTable = mapOf(
        "DOCK_BAR_PADDING_V" to 4f,
        "DOCK_BAR_PADDING_H" to 15f,
        "COLLAPSED_HEIGHT" to 45f,
        "GRIP_KEY_STEP" to 16f,
        "GRIP_HEIGHT" to 7f,
        "GRIP_OFFSET" to -4f,
        "PREVIEW_PADDING_V" to 9f,
        "PREVIEW_PADDING_H" to 16f,
        "PREVIEW_DEFAULT_HEIGHT" to 116f,
        "PREVIEW_MIN_HEIGHT" to 65f,
        "PREVIEW_MAX_FRACTION" to 0.34f,
        "PREVIEW_MAX_FRACTION_SHORT" to 0.22f,
        "LINE_PADDING_H" to 8f,
        "LINE_NUMBER_WIDTH" to 36f,
        "ACTIVE_LINE_SCROLL_TOP" to 18f,
        "ACTIVE_LINE_SCROLL_LEFT" to 65f,
    )

    private val diagramTable = mapOf(
        "TOOLS_PADDING_V" to 9f,
        "TOOLS_PADDING_H" to 14f,
        "SCALE_GROUP_RADIUS" to 8f,
        "SCALE_BUTTON_MIN_HEIGHT" to 28f,
        "SCALE_BUTTON_PADDING_V" to 4f,
        "SCALE_BUTTON_PADDING_H" to 7f,
        "ZOOM_MIN" to 0.7f,
        "ZOOM_MAX" to 1.7f,
        "ZOOM_STEP" to 0.1f,
        "STAGE_PADDING" to 20f,
        "GRID_DOT_RADIUS" to 0.8f,
        "GRID_SPACING" to 18f,
        "DIAGRAM_MIN" to 585f,
        "DIAGRAM_MAX" to 1120f,
        "TREE_GAP" to 48f,
        "EXPANDED_WINDOW_WIDTH" to 1400f,
        "EXPANDED_WINDOW_HEIGHT" to 900f,
        "TREE_HEAD_RADIUS" to 11f,
        "TREE_HEAD_PADDING_V" to 13f,
        "TREE_HEAD_PADDING_H" to 15f,
        "TREE_HEAD_GAP" to 4f,
        "TREE_CHOSEN_BAR" to 4f,
        "DOWN_LINE_HEIGHT" to 29f,
        "DOWN_LINE_HEIGHT_ROUTE" to 19f,
        "ARROW_SIZE" to 8f,
        "ARROW_STROKE" to 2f,
        "ARROW_INSET" to 2f,
        "LOGIC_BOX_PADDING_TOP" to 11f,
        "LOGIC_BOX_PADDING_H" to 14f,
        "LOGIC_BOX_PADDING_BOTTOM" to 14f,
        "LOGIC_BOX_RADIUS" to 11f,
        "LOGIC_BOX_GAP" to 7f,
        "LOGIC_TITLE_GAP" to 10f,
        "LOGIC_TITLE_RULE_ALPHA" to 0.25f,
        "LEAF_PADDING_V" to 8f,
        "LEAF_PADDING_H" to 15f,
        "LEAF_GAP" to 11f,
        "LEAF_MIN_HEIGHT" to 41f,
        "OPERATOR_PADDING_V" to 4f,
        "OPERATOR_PADDING_H" to 8f,
        "OPERATOR_RADIUS" to 5f,
        "FORK_PADDING_TOP" to 15f,
        "FORK_BAR_TOP" to 14f,
        "FORK_BAR_HEIGHT" to 2f,
        "FORK_STEM_WIDTH" to 2f,
        "FORK_STEM_HEIGHT" to 16f,
        "ROUTE_PADDING_H" to 5f,
        "BRANCH_PADDING_V" to 12f,
        "BRANCH_PADDING_H" to 8f,
        "BRANCH_GAP" to 6f,
        "BRANCH_TOP_BORDER" to 3f,
        "INACTIVE_ROUTE_ALPHA" to 0.55f,
        "COMPACT_TREE_MAX_WIDTH" to 495f,
        "COMPACT_FORK_RAIL" to 2f,
        "COMPACT_FORK_PADDING_START" to 10f,
        "COMPACT_ROUTE_MARGIN_TOP" to 6f,
        "COMPACT_LEAF_PADDING" to 6f,
        "COMPACT_LEAF_GAP" to 5f,
        "COMPACT_LOGIC_BOX_PADDING" to 7f,
        "SPINE_MARGIN_START" to 20f,
        "SPINE_PADDING_TOP" to 3f,
        "SPINE_PADDING_BOTTOM" to 14f,
        "SPINE_PADDING_START" to 30f,
        "SPINE_RAIL" to 2f,
        "FILE_LABEL_MARGIN_TOP" to 15f,
        "FILE_LABEL_MARGIN_BOTTOM" to 8f,
        "FILE_LABEL_GAP" to 8f,
        "RUN_NODE_MARGIN_V" to 7f,
        "ORD_SIZE" to 32f,
        "ORD_OFFSET_X" to -47f,
        "ORD_OFFSET_Y" to 12f,
        "RUN_CARD_PADDING_V" to 12f,
        "RUN_CARD_PADDING_H" to 16f,
        "RUN_CARD_GAP" to 6f,
        "SELECTED_NODE_RING" to 1f,
        "NETWORK_MIN_HEIGHT" to 320f,
        "NETWORK_GAP_FRACTION" to 0.07f,
        "NETWORK_TWO_GAP_FRACTION" to 0.18f,
        "MAP_INTRO_PADDING_BOTTOM" to 15f,
        "EDGE_STROKE" to 1.4f,
        "EDGE_ALPHA" to 0.92f,
        "STRONG_EDGE_STROKE" to 2f,
        "EDGE_ARROW_LENGTH" to 5f,
        "EDGE_ARROW_HALF_HEIGHT" to 4f,
        "FLOW_COL_GAP" to 12f,
        "FLOW_HEADING_PADDING_V" to 7f,
        "FLOW_HEADING_PADDING_H" to 4f,
        "FLOW_NODE_PADDING_V" to 8f,
        "FLOW_NODE_PADDING_H" to 12f,
        "FLOW_NODE_GAP" to 5f,
        "FLOW_NODE_MIN_HEIGHT" to 50f,
        "FLOW_DIMMED_ALPHA" to 0.75f,
        "NODE_STACK_GAP" to 10f,
        "TREE_META_MARGIN_TOP" to 5f,
    )

    private val longExpressionTable = mapOf(
        "PATH_FILE_MIN" to 225f,
        "PATH_FILE_VW" to 0.16f,
        "PATH_FILE_MAX" to 270f,
        "PATH_FILE_PADDING_H_WIDE" to 4f,
        "PATH_FILE_GAP_WIDE" to 4f,
        "COMPACT_NAME_LIMIT" to 19,
        "COMPACT_NAME_HEAD" to 7,
        "COMPACT_NAME_TAIL" to 10,
        "CHOICES_MIN_WIDTH" to 204f,
        "CHOICES_GAP" to 7f,
        "CHOICE_PADDING" to 9f,
        "CHOICE_PADDING_SHORT" to 6f,
        "CHOICE_SELECTED_RING" to 1f,
        "CHOICE_META_TOP" to 3f,
        "STEPS_GAP" to 6f,
        "STEPS_PADDING" to 12f,
        "STEPS_RADIUS" to 8f,
        "STEPS_LABEL_WIDTH" to 85f,
        "FILTER_JOIN_WIDTH" to 44f,
        "FILTER_NOT_WIDTH" to 68f,
        "FILTER_NUMBER_WIDTH" to 36f,
        "CALCULATION_PADDING_V" to 7f,
        "CALCULATION_PADDING_H" to 10f,
        "CALCULATION_CODE_MARGIN_TOP" to 8f,
        "SOURCE_ITEM_RADIUS" to 8f,
        "REMOVE_SOURCE_PADDING_V" to 5f,
        "REMOVE_SOURCE_PADDING_H" to 8f,
        "REMOVE_SOURCE_ICON" to 15f,
        "REMOVE_SOURCE_RADIUS" to 7f,
        "PICKER_MAX_FRACTION" to 0.30f,
        "PICKER_RADIUS" to 8f,
        "PICKER_OPTION_PADDING_V" to 10f,
        "PICKER_OPTION_PADDING_H" to 12f,
        "PICKER_OPTION_GAP" to 12f,
        "PICKER_WARNING_PADDING_V" to 4f,
        "PICKER_EMPTY_PADDING" to 12f,
        "RESTORE_PADDING_V" to 2f,
        "RESTORE_PADDING_H" to 10f,
        "RESTORE_RADIUS" to 6f,
        "ADD_SOURCE_PADDING_V" to 5f,
        "ADD_SOURCE_PADDING_H" to 10f,
        "DETAIL_LABEL_MIN" to 210f,
        "DETAIL_SCROLL_MARGIN" to 10f,
        "COMPLEX_RULE_MARGIN_V" to 8f,
        "COMPLEX_GROUP_PADDING_V" to 3f,
        "LONG_SUMMARY_MARGIN_BOTTOM" to 10f,
        "LONG_COL_GAP" to 8f,
        "LONG_GROUP_MARGIN_V" to 2f,
        "LONG_SECTION_PADDING_V" to 10f,
        "LONG_SECTION_PADDING_H" to 14f,
        "SHORT_CANVAS_PADDING_V" to 10f,
        "SHORT_SUMMARY_MARGIN_TOP" to 2f,
        "SHORT_SUMMARY_MARGIN_BOTTOM" to 10f,
        "SHORT_COL_GAP" to 5f,
    )

    private val panelTable = mapOf(
        "SPACE_0" to 0f,
        "SPACE_1" to 1f,
        "SPACE_2" to 2f,
        "SPACE_3" to 3f,
        "SPACE_4" to 4f,
        "SPACE_5" to 5f,
        "SPACE_6" to 6f,
        "SPACE_7" to 7f,
        "SPACE_8" to 8f,
        "SPACE_9" to 9f,
        "SPACE_10" to 10f,
        "SPACE_12" to 12f,
        "SPACE_14" to 14f,
        "SPACE_15" to 15f,
        "SPACE_16" to 16f,
        "SPACE_20" to 20f,
        "SPACE_48" to 48f,
        "RADIUS_3" to 3f,
        "RADIUS_4" to 4f,
        "RADIUS_6" to 6f,
        "RADIUS_8" to 8f,
        "RADIUS_12" to 12f,
        "HAIRLINE" to 0.5f,
        "CONNECTOR_STROKE" to 1.5f,
        "DIAGNOSTICS_LIST_HEIGHT" to 160f,
        "DIAGNOSTICS_DETAIL_HEIGHT" to 130f,
        "DIAGNOSTIC_ACTION_HEIGHT" to 24f,
        "DIAGNOSTIC_DOT" to 7f,
        "DIAGNOSTIC_DETAIL_INDENT" to 15f,
        "DROPDOWN_WIDTH" to 260f,
        "DROPDOWN_ELEVATION" to 8f,
        "ORDERED_LIST_STACK_BELOW" to 260f,
        "ORDERED_LIST_TOUCH_TARGET" to 22f,
        "MIN_CANVAS_HEIGHT" to 170f,
        "CHECK_LEVEL_WIDTH" to 52f,
        "COLLAPSED_PANEL_WIDTH" to 56f,
        "DEFAULT_WINDOW_WIDTH" to 1440f,
        "DEFAULT_WINDOW_HEIGHT" to 900f,
        "EDITOR_LINE_NUMBER_WIDTH" to 48f,
        "EDITOR_MIN_HEIGHT" to 200f,
    )

    private val surfaceTable = mapOf(
        "DIALOG_RADIUS" to 14f,
        "DIALOG_WIDTH" to 480f,
        "DIALOG_MAX_FRACTION" to 0.9f,
        "DIALOG_PADDING" to 22f,
        "DIALOG_SHADOW_OFFSET_Y" to 22f,
        "DIALOG_SHADOW_BLUR" to 65f,
        "MENU_PADDING_H" to 6f,
        "TOAST_BOTTOM" to 40f,
        "TOAST_RADIUS" to 8f,
        "TOAST_PADDING_V" to 12f,
        "TOAST_PADDING_H" to 20f,
        "TOAST_DURATION_MILLIS" to 3800L,
    )

    private val responsiveTable = mapOf(
        "WIDE_MAX" to 1400f,
        "COMPACT_MAX" to 1350f,
        "NARROW_MAX" to 1140f,
        "SHORT_MAX_HEIGHT" to 800f,
    )

    private class ComputedRow(
        val window: DpSize,
        val rail: Float,
        val navigator: Float,
        val aside: Float,
        val centre: Float,
        val canvasPaddingH: Float,
        val content: Float,
        val chipMax: Float,
        val dockMax: Float,
        val longExpressionDockMax: Float,
    )

    private fun assertComputedRow(row: ComputedRow) {
        val window = row.window
        val rail = ResponsiveDimens.railWidth(window = window)
        val navigator = ResponsiveDimens.navigatorWidth(window = window)
        val aside = ResponsiveDimens.asideWidth(window = window)
        val padding = ResponsiveDimens.canvasPaddingH(window = window)
        val centre = window.width - rail - navigator - aside
        assertDp(expected = row.rail, actual = rail, message = "rail at $window")
        assertDp(expected = row.navigator, actual = navigator, message = "navigator at $window")
        assertDp(expected = row.aside, actual = aside, message = "aside at $window")
        assertDp(expected = row.centre, actual = centre, message = "centre at $window")
        assertDp(expected = row.canvasPaddingH, actual = padding, message = "canvas padding at $window")
        assertDp(expected = row.content, actual = centre - padding * 2, message = "content at $window")
        assertDp(
            expected = row.chipMax,
            actual = ResponsiveDimens.bindingChipMaxWidth(window = window),
            message = "chip max at $window",
        )
        assertDp(
            expected = row.dockMax,
            actual = ResponsiveDimens.dockMaxHeight(window = window, longExpression = false),
            message = "dock max at $window",
        )
        assertDp(
            expected = row.longExpressionDockMax,
            actual = ResponsiveDimens.dockMaxHeight(window = window, longExpression = true),
            message = "long-expression dock max at $window",
        )
    }

    private fun width(value: Float): DpSize {
        return DpSize(width = value.dp, height = 1080.dp)
    }

    private fun assertDp(expected: Float, actual: Dp, message: String? = null) {
        assertEquals(expected = expected, actual = actual.value, absoluteTolerance = 0.005f, message = message)
    }

    // The object's own instance and the stability flag the Compose compiler adds to every class.
    private val notTokens = setOf("INSTANCE", "\$stable")

    /** Reads every static field of a token object (`Dp` fields hold their dp value as a float). */
    private fun assertTokens(holder: Any, expected: Map<String, Any>) {
        val actual = holder.javaClass.declaredFields
            .filter { field -> Modifier.isStatic(field.modifiers) && field.name !in notTokens }
            .associate { field ->
                field.isAccessible = true
                field.name to field.get(null)
            }
        assertEquals(expected = expected.toSortedMap(), actual = actual.toSortedMap())
    }
}
