package ui.theme.model

import androidx.compose.ui.graphics.Color

/** One theme's full set of colors. The `*Wash` fields are the pale tint behind a tag or hover of that tone. */
data class AppPalette(
    val bg: Color,
    val bgSurface: Color,
    val bgElevated: Color,
    val bgHover: Color,
    val bgInput: Color,
    val borderColor: Color,
    val primaryBlue: Color,
    val primaryBlueDim: Color,
    val primaryBlueLight: Color,
    val primaryWash: Color,
    val accentGreen: Color,
    val goodWash: Color,
    val accentRed: Color,
    val dangerWash: Color,
    val accentOrange: Color,
    val warnWash: Color,
    val accentPurple: Color,
    val purpleWash: Color,
    val accentCyan: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textOnPrimary: Color,
)
