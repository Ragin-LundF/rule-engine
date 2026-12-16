package ui.theme.dimens

import androidx.compose.ui.unit.dp

/**
 * Diagram tools, decision tree, run spine and network map (design-tokens.md §4.5). `COMPACT_` values apply
 * when the tree's own width is at most [COMPACT_TREE_MAX_WIDTH] (`@container (max-width: 495px)`).
 */
object DiagramDimens {
    /** `.graphTools { padding: 9px 14px }`, sticky, 1 dp bottom border. */
    val TOOLS_PADDING_V = 9.dp

    /** `.graphTools { padding: 9px 14px }` */
    val TOOLS_PADDING_H = 14.dp

    /** `.graphTools .scaleTools { border-radius: 8px }`, 1 dp border, no gap. */
    val SCALE_GROUP_RADIUS = 8.dp

    /** `.scaleTools button { min-height: 28px }` */
    val SCALE_BUTTON_MIN_HEIGHT = 28.dp

    /** `.scaleTools button { padding: 4px 7px }` */
    val SCALE_BUTTON_PADDING_V = 4.dp

    /** `.scaleTools button { padding: 4px 7px }` */
    val SCALE_BUTTON_PADDING_H = 7.dp

    /** `graphAction("zoom")`: `Math.max(0.7, …)`. Label `round(100 × zoom) %`. */
    const val ZOOM_MIN = 0.7f

    /** `graphAction("zoom")`: `Math.min(1.7, …)`. */
    const val ZOOM_MAX = 1.7f

    /** `graphAction("zoom")`: `zoom + i * 0.1`. */
    const val ZOOM_STEP = 0.1f

    /** `.graphStage { padding: 20px }` */
    val STAGE_PADDING = 20.dp

    /** `.graphStage` background `radial-gradient(var(--line) 0.8px, transparent 1px)`, colour `BorderColor`. */
    val GRID_DOT_RADIUS = 0.8.dp

    /** `.graphStage` background size `0 0/18px 18px`. */
    val GRID_SPACING = 18.dp

    /** `.diagram { min-width: 585px }`, centred. */
    val DIAGRAM_MIN = 585.dp

    /** `.diagram { max-width: 1120px }` */
    val DIAGRAM_MAX = 1120.dp

    /** Gap between two rule trees in the rule-trees view. */
    val TREE_GAP = 48.dp

    /** Initial width of the expanded diagram window. */
    val EXPANDED_WINDOW_WIDTH = 1400.dp

    /** Initial height of the expanded diagram window. */
    val EXPANDED_WINDOW_HEIGHT = 900.dp

    /** `.treeHead, .runHead { border-radius: 11px }` */
    val TREE_HEAD_RADIUS = 11.dp

    /** `.treeHead, .runHead { padding: 13px 15px }` */
    val TREE_HEAD_PADDING_V = 13.dp

    /** `.treeHead, .runHead { padding: 13px 15px }` */
    val TREE_HEAD_PADDING_H = 15.dp

    /** `.treeHead, .runHead { gap: 4px }` */
    val TREE_HEAD_GAP = 4.dp

    /** `.chosen .treeHead { box-shadow: inset 4px 0 var(--blue) }` */
    val TREE_CHOSEN_BAR = 4.dp

    /** `.downLine { height: 29px }` */
    val DOWN_LINE_HEIGHT = 29.dp

    /** `.route .downLine { height: 19px }` */
    val DOWN_LINE_HEIGHT_ROUTE = 19.dp

    /** `.downLine:after { width: 8px; height: 8px }`, rotated 45°. */
    val ARROW_SIZE = 8.dp

    /** `.downLine:after { border-right: 2px; border-bottom: 2px }` */
    val ARROW_STROKE = 2.dp

    /** `.downLine:after { bottom: 2px }` */
    val ARROW_INSET = 2.dp

    /** `.logicBox { padding: 11px 14px 14px }`, top. */
    val LOGIC_BOX_PADDING_TOP = 11.dp

    /** `.logicBox { padding: 11px 14px 14px }`, start and end. */
    val LOGIC_BOX_PADDING_H = 14.dp

    /** `.logicBox { padding: 11px 14px 14px }`, bottom. */
    val LOGIC_BOX_PADDING_BOTTOM = 14.dp

    /** `.logicBox { border-radius: 11px }` */
    val LOGIC_BOX_RADIUS = 11.dp

    /** `.logicBox { gap: 7px }` */
    val LOGIC_BOX_GAP = 7.dp

    /** `.logicTitle { gap: 10px }` */
    val LOGIC_TITLE_GAP = 10.dp

    /** `.logicTitle span { opacity: 0.25 }`, a 1 dp line in the text colour. */
    const val LOGIC_TITLE_RULE_ALPHA = 0.25f

    /** `.leaf { padding: 8px 15px }`; columns `1fr max-content 1fr`. */
    val LEAF_PADDING_V = 8.dp

    /** `.leaf { padding: 8px 15px }` */
    val LEAF_PADDING_H = 15.dp

    /** `.leaf { gap: 11px }` */
    val LEAF_GAP = 11.dp

    /** `.leaf { min-height: 41px }` */
    val LEAF_MIN_HEIGHT = 41.dp

    /** `.leaf .operator { padding: 4px 8px }` */
    val OPERATOR_PADDING_V = 4.dp

    /** `.leaf .operator { padding: 4px 8px }` */
    val OPERATOR_PADDING_H = 8.dp

    /** `.leaf .operator { border-radius: 5px }` */
    val OPERATOR_RADIUS = 5.dp

    /** `.fork { padding-top: 15px }` */
    val FORK_PADDING_TOP = 15.dp

    /** `.fork:before { top: 14px }`: the bar spans centre of first to centre of last column. */
    val FORK_BAR_TOP = 14.dp

    /** `.fork:before { height: 2px }` */
    val FORK_BAR_HEIGHT = 2.dp

    /** `.fork:after { width: 2px }` */
    val FORK_STEM_WIDTH = 2.dp

    /** `.fork:after { height: 16px }` */
    val FORK_STEM_HEIGHT = 16.dp

    /** `.route { padding-inline: 5px }` */
    val ROUTE_PADDING_H = 5.dp

    /** `.branchNode { padding: 12px 8px }` */
    val BRANCH_PADDING_V = 12.dp

    /** `.branchNode { padding: 12px 8px }` */
    val BRANCH_PADDING_H = 8.dp

    /** `.branchNode { gap: 6px }` */
    val BRANCH_GAP = 6.dp

    /** `.branchNode { border-top: 3px solid }` */
    val BRANCH_TOP_BORDER = 3.dp

    /** `.route.inactive { opacity: 0.55 }` */
    const val INACTIVE_ROUTE_ALPHA = 0.55f

    /** `@container (max-width: 495px)`: the tree stacks its routes in one column. */
    val COMPACT_TREE_MAX_WIDTH = 495.dp

    /** Compact `.fork { border-left: 2px solid }` */
    val COMPACT_FORK_RAIL = 2.dp

    /** Compact `.fork { padding: 0 0 0 10px }` */
    val COMPACT_FORK_PADDING_START = 10.dp

    /** Compact `.route { margin-top: 6px }` */
    val COMPACT_ROUTE_MARGIN_TOP = 6.dp

    /** Compact `.leaf { padding: 6px }` */
    val COMPACT_LEAF_PADDING = 6.dp

    /** Compact `.leaf { gap: 5px }` */
    val COMPACT_LEAF_GAP = 5.dp

    /** Compact `.logicBox { padding: 7px }` */
    val COMPACT_LOGIC_BOX_PADDING = 7.dp

    /** `.spine { margin-left: 20px }` */
    val SPINE_MARGIN_START = 20.dp

    /** `.spine { padding: 3px 0 14px 30px }`, top. */
    val SPINE_PADDING_TOP = 3.dp

    /** `.spine { padding: 3px 0 14px 30px }`, bottom. */
    val SPINE_PADDING_BOTTOM = 14.dp

    /** `.spine { padding: 3px 0 14px 30px }`, start. */
    val SPINE_PADDING_START = 30.dp

    /** `.spine { border-left: 2px solid }` */
    val SPINE_RAIL = 2.dp

    /** `.fileLabel { margin: 15px 0 8px }`, top. */
    val FILE_LABEL_MARGIN_TOP = 15.dp

    /** `.fileLabel { margin: 15px 0 8px }`, bottom. */
    val FILE_LABEL_MARGIN_BOTTOM = 8.dp

    /** `.fileLabel { gap: 8px }` */
    val FILE_LABEL_GAP = 8.dp

    /** `.runNode { margin: 7px 0 }` */
    val RUN_NODE_MARGIN_V = 7.dp

    /** `.ord { width: 32px; height: 32px }` circle, 1 dp wire border. */
    val ORD_SIZE = 32.dp

    /** `.ord { left: -47px }` */
    val ORD_OFFSET_X = (-47).dp

    /** `.ord { top: 12px }` */
    val ORD_OFFSET_Y = 12.dp

    /** `.runCard { padding: 12px 16px }` */
    val RUN_CARD_PADDING_V = 12.dp

    /** `.runCard { padding: 12px 16px }` */
    val RUN_CARD_PADDING_H = 16.dp

    /** `.runCard { gap: 6px }` */
    val RUN_CARD_GAP = 6.dp

    /** `.selectedNode { box-shadow: 0 0 0 1px var(--primary) }`, outside the border. */
    val SELECTED_NODE_RING = 1.dp

    /** `.network { min-height: 320px }` */
    val NETWORK_MIN_HEIGHT = 320.dp

    /** `.network { gap: 7% }` with 3 columns, fraction of the parent width. */
    const val NETWORK_GAP_FRACTION = 0.07f

    /** `.network.two { gap: 18% }` with 2 columns (outcome map). */
    const val NETWORK_TWO_GAP_FRACTION = 0.18f

    /** `.mapIntro { padding-bottom: 15px }` */
    val MAP_INTRO_PADDING_BOTTOM = 15.dp

    /** `.network > svg { stroke-width: 1.4 }` */
    val EDGE_STROKE = 1.4.dp

    /** `.network > svg { opacity: 0.92 }` */
    const val EDGE_ALPHA = 0.92f

    /** `.strongEdge { stroke-width: 2 }`, colour `PrimaryBlue`. */
    val STRONG_EDGE_STROKE = 2.dp

    /** `connectFlow()` arrow `M u-5 v-4 L u v L u-5 v+4`: length back from the target. */
    val EDGE_ARROW_LENGTH = 5.dp

    /** `connectFlow()` arrow `M u-5 v-4 L u v L u-5 v+4`: half height. */
    val EDGE_ARROW_HALF_HEIGHT = 4.dp

    /** `.flowCol { gap: 12px }` */
    val FLOW_COL_GAP = 12.dp

    /** `.flowCol h3 { padding: 7px 4px }`, 1 dp bottom border. */
    val FLOW_HEADING_PADDING_V = 7.dp

    /** `.flowCol h3 { padding: 7px 4px }` */
    val FLOW_HEADING_PADDING_H = 4.dp

    /** Second `.flowNode { padding: 8px 12px }` rule (wins over the first). */
    val FLOW_NODE_PADDING_V = 8.dp

    /** Second `.flowNode { padding: 8px 12px }` rule. */
    val FLOW_NODE_PADDING_H = 12.dp

    /** `.flowNode { gap: 5px }` */
    val FLOW_NODE_GAP = 5.dp

    /** Second `.flowNode { min-height: 50px; max-height: none }` rule. */
    val FLOW_NODE_MIN_HEIGHT = 50.dp

    /**
     * App-only: a node off the isolated paths of the selection (the prototype removes it instead). Kept at 0.75 so
     * the dimmed text still reaches 3:1 in both themes (0.7 is the floor for the light theme's grey).
     */
    const val FLOW_DIMMED_ALPHA = 0.75f

    /** `.nodeStack { gap: 10px; justify-content: space-around }` */
    val NODE_STACK_GAP = 10.dp

    /** `.treeMeta { margin-top: 5px }` */
    val TREE_META_MARGIN_TOP = 5.dp
}
