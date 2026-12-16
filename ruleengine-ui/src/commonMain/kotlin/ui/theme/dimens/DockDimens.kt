package ui.theme.dimens

import androidx.compose.ui.unit.dp

/** The preview dock below the canvas (design-tokens.md §4.4). Collapsed dock: 1 + 4 + 32 + 4 = 41 dp. */
object DockDimens {
    /** `.dock .bar { padding: 4px 15px }` (wins over the compact `.bar` padding). */
    val DOCK_BAR_PADDING_V = 4.dp

    /** `.dock .bar { padding: 4px 15px }` */
    val DOCK_BAR_PADDING_H = 15.dp

    /**
     * The shut dock: its 1 dp border and a bar that holds a tab with a tag (4 + ~36 + 4). The bar is at least
     * this tall and the canvas's floor counts exactly this, so a tag can never push the dock over the canvas.
     */
    val COLLAPSED_HEIGHT = 45.dp

    /** One Up / Down press on the focused grip. */
    val GRIP_KEY_STEP = 16.dp

    /** `.grip { height: 7px }` */
    val GRIP_HEIGHT = 7.dp

    /** `.grip { top: -4px }`: the grip straddles the dock's top border. */
    val GRIP_OFFSET = (-4).dp

    /** `.preview { padding: 9px 16px }` */
    val PREVIEW_PADDING_V = 9.dp

    /** `.preview { padding: 9px 16px }` */
    val PREVIEW_PADDING_H = 16.dp

    /** `height = 116` in `workbench.js`; a double-click on the grip resets to it. */
    val PREVIEW_DEFAULT_HEIGHT = 116.dp

    /** `Math.max(65, …)` in the grip drag of `workbench.js`. */
    val PREVIEW_MIN_HEIGHT = 65.dp

    /** `.preview { max-height: 34vh }`, fraction of the window height. */
    const val PREVIEW_MAX_FRACTION = 0.34f

    /** `@media (max-height: 800px) { .monthly + .dock .preview { max-height: 22vh } }` */
    const val PREVIEW_MAX_FRACTION_SHORT = 0.22f

    /** `.line { padding: 0 8px }` */
    val LINE_PADDING_H = 8.dp

    /** `.line i { width: 36px }`, wrapped grid `36px minmax(0, 1fr)`. */
    val LINE_NUMBER_WIDTH = 36.dp

    /** `render()` in `workbench.js`: the active line scrolls to 18 dp below the preview top. */
    val ACTIVE_LINE_SCROLL_TOP = 18.dp

    /** `render()` in `workbench.js`: horizontal scroll keeps 65 dp before the active line. */
    val ACTIVE_LINE_SCROLL_LEFT = 65.dp
}
