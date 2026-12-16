package ui.theme

import androidx.compose.ui.graphics.Color
import ui.AccentCyan
import ui.AccentGreen
import ui.AccentGreenSoft
import ui.AccentOrange
import ui.AccentOrangeSoft
import ui.AccentPurple
import ui.AccentPurpleSoft
import ui.AccentRed
import ui.AccentRedSoft
import ui.Bg
import ui.BgElevated
import ui.BgHover
import ui.BgInput
import ui.BgSurface
import ui.BorderColor
import ui.ColorNumber
import ui.PrimaryBlue
import ui.PrimaryBlueDim
import ui.PrimaryBlueLight
import ui.PrimaryGlow
import ui.TextMuted
import ui.TextOnPrimary
import ui.TextPrimary
import ui.TextSecondary
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The executable copy of design-tokens.md §2.1 and §2.2. Reads every colour through its `ui.*` getter,
 * so it also proves each getter points at the right palette field in both themes.
 */
class ThemeTokensTest {

    private class Token(val name: String, val read: () -> Color, val light: Long, val dark: Long)

    private val tokens = listOf(
        Token(name = "Bg", read = { Bg }, light = 0xFFF4F6FA, dark = 0xFF141926),
        Token(name = "BgSurface", read = { BgSurface }, light = 0xFFFFFFFF, dark = 0xFF1D2434),
        Token(name = "BgElevated", read = { BgElevated }, light = 0xFFFFFFFF, dark = 0xFF1D2434),
        Token(name = "BgHover", read = { BgHover }, light = 0xFFF4F6FA, dark = 0xFF141926),
        Token(name = "BgInput", read = { BgInput }, light = 0xFFFFFFFF, dark = 0xFF1D2434),
        Token(name = "BorderColor", read = { BorderColor }, light = 0xFFDDE2EB, dark = 0xFF343F54),
        Token(name = "TextPrimary", read = { TextPrimary }, light = 0xFF1A253D, dark = 0xFFEDF2FE),
        Token(name = "TextSecondary", read = { TextSecondary }, light = 0xFF596980, dark = 0xFFADBAD1),
        Token(name = "TextMuted", read = { TextMuted }, light = 0xFF596980, dark = 0xFFADBAD1),
        Token(name = "TextOnPrimary", read = { TextOnPrimary }, light = 0xFFFFFFFF, dark = 0xFFFFFFFF),
        Token(name = "PrimaryBlue", read = { PrimaryBlue }, light = 0xFF4844C7, dark = 0xFFB6B5FF),
        Token(name = "PrimaryBlueDim", read = { PrimaryBlueDim }, light = 0xFF1D4ED8, dark = 0xFF3B72D9),
        Token(name = "PrimaryBlueLight", read = { PrimaryBlueLight }, light = 0xFF3B82F6, dark = 0xFF7FABF7),
        Token(name = "PrimaryGlow", read = { PrimaryGlow }, light = 0xFFEFEFFF, dark = 0xFF34345A),
        Token(name = "AccentGreen", read = { AccentGreen }, light = 0xFF08775E, dark = 0xFF65DFB9),
        Token(name = "AccentGreenSoft", read = { AccentGreenSoft }, light = 0xFFE5F7F0, dark = 0xFF173E39),
        Token(name = "AccentOrange", read = { AccentOrange }, light = 0xFF985107, dark = 0xFFFFCC87),
        Token(name = "AccentOrangeSoft", read = { AccentOrangeSoft }, light = 0xFFFFF2DA, dark = 0xFF49341D),
        Token(name = "AccentRed", read = { AccentRed }, light = 0xFFBA3650, dark = 0xFFFF96A8),
        Token(name = "AccentRedSoft", read = { AccentRedSoft }, light = 0xFFFFEDF1, dark = 0xFF492936),
        Token(name = "AccentCyan", read = { AccentCyan }, light = 0xFF166196, dark = 0xFF84C7FF),
        Token(name = "AccentPurple", read = { AccentPurple }, light = 0xFF6644AD, dark = 0xFFC3A6FF),
        Token(name = "AccentPurpleSoft", read = { AccentPurpleSoft }, light = 0xFFF2ECFF, dark = 0xFF30284A),
        Token(name = "ColorNumber", read = { ColorNumber }, light = 0xFF08775E, dark = 0xFF65DFB9),
    )

    @Test
    fun `every light theme token has its workbench value`() {
        inTheme(dark = false) {
            tokens.forEach { token ->
                assertEquals(expected = Color(token.light), actual = token.read(), message = token.name)
            }
        }
    }

    @Test
    fun `every dark theme token has its workbench value`() {
        inTheme(dark = true) {
            tokens.forEach { token ->
                assertEquals(expected = Color(token.dark), actual = token.read(), message = token.name)
            }
        }
    }

    @Test
    fun `brand colours have their workbench value`() {
        assertEquals(expected = Color(0xFF5048CF), actual = BrandColors.PRIMARY_FILL)
        assertEquals(expected = Color(0xFF5A51E8), actual = BrandColors.PRIMARY_FILL_HOVER)
        assertEquals(expected = Color(0xFFA6A4ED), actual = BrandColors.GROUP_RAIL)
        assertEquals(expected = Color(0xFFFFDE83), actual = BrandColors.MARK_BG)
        assertEquals(expected = Color(0xFF332500), actual = BrandColors.MARK_INK)
        assertEquals(expected = Color(0x3010142F), actual = BrandColors.DIALOG_SHADOW)
        assertEquals(expected = Color(0x5511172F), actual = BrandColors.BACKDROP)
        assertEquals(expected = Color(0x22172042), actual = BrandColors.OVERLAY_SHADOW)
    }

    private fun inTheme(dark: Boolean, block: () -> Unit) {
        val wasDark = ThemeController.isDark
        try {
            ThemeController.isDark = dark
            block()
        } finally {
            ThemeController.isDark = wasDark
        }
    }
}
