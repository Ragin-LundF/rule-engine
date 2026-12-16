package ui.theme

import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals

class PanelTypeTest {

    @Test
    fun `panel text sizes keep the values of the older screens`() {
        val actual = listOf(
            PanelType.SUBTITLE_SIZE, PanelType.SUBTITLE_LETTER_SPACING, PanelType.DIAGNOSTIC_TEXT,
            PanelType.DROPDOWN_BADGE, PanelType.DROPDOWN_LABEL, PanelType.DROPDOWN_DETAIL,
            PanelType.TAB_HEADER_LETTER_SPACING, PanelType.YAML_TEXT, PanelType.YAML_LINE_HEIGHT,
            PanelType.PLACEHOLDER_GLYPH,
        )
        val expected = listOf(12.sp, 0.25.sp, 12.sp, 9.sp, 12.sp, 10.sp, 1.5.sp, 11.sp, 17.sp, 40.sp)
        assertEquals(expected = expected, actual = actual)
    }
}
