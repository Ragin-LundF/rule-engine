package ui.theme.dimens

import androidx.compose.ui.unit.dp

/** Dialogs and the toast (design-tokens.md §4.7). Menu items use the control tokens. */
object SurfaceDimens {
    /** `dialog { border-radius: 14px }`, 1 dp border. */
    val DIALOG_RADIUS = 14.dp

    /** `dialog { width: 480px }` */
    val DIALOG_WIDTH = 480.dp

    /** `dialog { max-width: 90vw }`, fraction of the window width. */
    const val DIALOG_MAX_FRACTION = 0.9f

    /** `dialog { padding: 22px }` */
    val DIALOG_PADDING = 22.dp

    /** `dialog { box-shadow: 0 22px 65px }`, colour `BrandColors.DIALOG_SHADOW`. */
    val DIALOG_SHADOW_OFFSET_Y = 22.dp

    /** `dialog { box-shadow: 0 22px 65px }` */
    val DIALOG_SHADOW_BLUR = 65.dp

    /**
     * **No CSS value**: the prototype shows menus inside a dialog; a dropdown insets its full-width items so
     * their 7 dp hover corners sit clear of the 10 dp menu edge.
     */
    val MENU_PADDING_H = 6.dp

    /** `#toast { bottom: 40px }`; only used if D-6 adopts a toast. */
    val TOAST_BOTTOM = 40.dp

    /** `#toast { border-radius: 8px }` */
    val TOAST_RADIUS = 8.dp

    /** `#toast { padding: 12px 20px }` */
    val TOAST_PADDING_V = 12.dp

    /** `#toast { padding: 12px 20px }` */
    val TOAST_PADDING_H = 20.dp

    /** `note()` in `workbench.js`: `setTimeout(…, 3800)`. */
    const val TOAST_DURATION_MILLIS = 3800L
}
