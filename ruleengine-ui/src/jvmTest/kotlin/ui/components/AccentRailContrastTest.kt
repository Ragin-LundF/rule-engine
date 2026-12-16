package ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import ui.theme.DarkPalette
import ui.theme.LightPalette
import ui.theme.model.AppPalette
import kotlin.test.Test
import kotlin.test.assertTrue

/** Spec accents §1: a rail is non-text content and needs 3:1 against the card background in both themes. */
class AccentRailContrastTest {

    @Test
    fun `every rail colour reaches 3 to 1 against the card in light and dark`() {
        mapOf("light" to LightPalette, "dark" to DarkPalette).forEach { (theme, palette) ->
            railColors(palette = palette).forEach { (name, color) ->
                val ratio = contrast(first = color, second = palette.bgElevated)
                assertTrue(actual = ratio >= 3.0, message = "$name in $theme is $ratio:1")
            }
        }
    }

    private fun railColors(palette: AppPalette): Map<String, Color> {
        return mapOf(
            "blue" to palette.primaryBlue,
            "green" to palette.accentGreen,
            "cyan" to palette.accentCyan,
            "purple" to palette.accentPurple,
            "orange" to palette.accentOrange,
            "red" to palette.accentRed,
        )
    }

    private fun contrast(first: Color, second: Color): Double {
        val light = maxOf(first.luminance(), second.luminance())
        val dark = minOf(first.luminance(), second.luminance())
        return (light + 0.05) / (dark + 0.05)
    }
}
