package ui.theme.dimens

import androidx.compose.ui.unit.dp

/** Buttons, inputs, tags and icons (design-tokens.md §4.1). 1 CSS px = 1 dp. */
object ControlDimens {
    /** `button { min-height: 32px }` */
    val CONTROL_MIN_HEIGHT = 32.dp

    /** `button, input, textarea, select { padding: 7px 10px }` */
    val CONTROL_PADDING_V = 7.dp

    /** `button, input, textarea, select { padding: 7px 10px }` */
    val CONTROL_PADDING_H = 10.dp

    /** `button, input, textarea, select { border-radius: 7px }` */
    val CONTROL_RADIUS = 7.dp

    /** Every `1px solid var(--line)`. */
    val BORDER = 1.dp

    /** `button { gap: 8px }`, also `.row`, `header`, `footer`, `.bar`. */
    val CONTROL_GAP = 8.dp

    /** `.link { padding: 4px 6px }` */
    val LINK_PADDING_V = 4.dp

    /** `.link { padding: 4px 6px }` */
    val LINK_PADDING_H = 6.dp

    /** `.icon { padding: 5px }`: 17 + 10 + 2 border = 29 dp wide. */
    val ICON_BUTTON_PADDING = 5.dp

    /** `svg { width: 17px; height: 17px }` */
    val ICON = 17.dp

    /** App-only: the icon inside an inspector section's accent tile. */
    val ICON_SMALL = 12.dp

    /** App-only: below this width a condition editor stacks Left value, Operator and Right value. */
    val EDITOR_FIELDS_MIN_WIDTH = 440.dp

    /** `stroke-width="1.8"` in `I()` of `workbench.js`, in a 24-unit viewport. */
    const val ICON_STROKE = 1.8f

    /** `:focus-visible { outline: 2px; outline-offset: -2px }`, drawn inside the bounds. */
    val FOCUS_RING = 2.dp

    /** `button:disabled { opacity: 0.42 }` */
    const val DISABLED_ALPHA = 0.42f

    /** `label input { margin-top: 5px }` */
    val LABEL_GAP = 5.dp

    /** **No CSS value**: the label column beside a field in a wide inspector (kept from `InspectorParts`). */
    val LABEL_GUTTER = 96.dp

    /** **No CSS value**: an inspector panel at least this wide puts its labels beside the fields (kept). */
    val INSPECTOR_WIDE_MIN_WIDTH = 480.dp

    /**
     * **No CSS value**: space above and below a stacked inspector field; with the inspector column's 4 dp gap
     * the fields sit `.col { gap: 12px }` apart.
     */
    val FIELD_MARGIN_V = 4.dp

    /** **No CSS value**: space above the dashed add button in an inspector (kept from `InspectorParts`). */
    val INSPECTOR_ADD_GAP = 6.dp

    /** **No CSS value**: the narrowest single value field in a condition (kept from the Builder). */
    val VALUE_FIELD_MIN_WIDTH = 120.dp

    /** **No CSS value**: one `between` bound without a format hint (kept from the Builder). */
    val BETWEEN_BOUND_WIDTH = 100.dp

    /** **No CSS value**: one `between` bound showing a date format hint (kept from the Builder). */
    val BETWEEN_BOUND_WIDTH_HINTED = 140.dp

    /** **No CSS value**: the operator select in front of a calculation term (kept from the Builder). */
    val TERM_OPERATOR_WIDTH = 64.dp

    /** `.tag { padding: 3px 7px }` */
    val TAG_PADDING_V = 3.dp

    /** `.tag { padding: 3px 7px }` */
    val TAG_PADDING_H = 7.dp

    /** `.tag { border-radius: 5px }` */
    val TAG_RADIUS = 5.dp

    /** `.tag { gap: 4px }` */
    val TAG_GAP = 4.dp

    /** `.sourceOption input[type=checkbox] { width: 16px; height: 16px }` */
    val CHECKBOX = 16.dp

    /** The browser's default checkbox corner, which the prototype keeps. */
    val CHECKBOX_RADIUS = 3.dp

    /** `.row { gap: 8px }` */
    val ROW_GAP = 8.dp

    /** `.col { gap: 12px }` */
    val COL_GAP = 12.dp

    /** `.pad { padding: 18px }` */
    val PAD = 18.dp

    /** `.gap { height: 12px }` */
    val BLOCK_GAP = 12.dp

    /** **No CSS value**: the resize grip's hit track (`PanelSplitter`), across its axis. */
    val SPLITTER_THICKNESS = 12.dp

    /** **No CSS value**: the grip's visible mark, along the track. */
    val SPLITTER_MARK_LONG = 36.dp

    /** **No CSS value**: the grip's visible mark, across the track. */
    val SPLITTER_MARK_THIN = 3.dp

    /** **No CSS value**: the grip mark's corner radius. */
    val SPLITTER_MARK_RADIUS = 2.dp
}
