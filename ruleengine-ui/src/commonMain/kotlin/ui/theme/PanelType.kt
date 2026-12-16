package ui.theme

import androidx.compose.ui.unit.sp

/** Text sizes of the screens that predate the workbench redesign. **No CSS values**: kept as they were. */
object PanelType {
    /** Material `subtitle2`. */
    val SUBTITLE_SIZE = 12.sp
    val SUBTITLE_LETTER_SPACING = 0.25.sp

    /** The empty-state text and the entries of the diagnostics list. */
    val DIAGNOSTIC_TEXT = 12.sp

    /** The autocompletion popup: kind badge and "tab" hint, the label, the detail. */
    val DROPDOWN_BADGE = 9.sp
    val DROPDOWN_LABEL = 12.sp
    val DROPDOWN_DETAIL = 10.sp

    /** The right panel tab header's letter spacing. */
    val TAB_HEADER_LETTER_SPACING = 1.5.sp

    /** The YAML editor's code and its line height. */
    val YAML_TEXT = 11.sp
    val YAML_LINE_HEIGHT = 17.sp

    /** The big glyph of an empty diagram. */
    val PLACEHOLDER_GLYPH = 40.sp
}
