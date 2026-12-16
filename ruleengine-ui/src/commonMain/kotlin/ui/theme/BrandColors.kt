package ui.theme

import androidx.compose.ui.graphics.Color

/** Colours that are the same in both themes, as in `workbench.css`. */
object BrandColors {
    /** `.primary` button and `.logo` fill. */
    val PRIMARY_FILL = Color(0xFF5048CF)

    /** `.primary:hover`: [PRIMARY_FILL] with `brightness(1.12)` applied. */
    val PRIMARY_FILL_HOVER = Color(0xFF5A51E8)

    /** Start rail of a nested AND/OR group (`.logic`). */
    val GROUP_RAIL = Color(0xFFA6A4ED)

    /** Highlighted occurrence (`.pathCode mark`). */
    val MARK_BG = Color(0xFFFFDE83)
    val MARK_INK = Color(0xFF332500)

    val DIALOG_SHADOW = Color(0x3010142F)
    val BACKDROP = Color(0x5511172F)

    /** Shadow of the aside when it overlays the canvas on narrow windows. */
    val OVERLAY_SHADOW = Color(0x22172042)
}
