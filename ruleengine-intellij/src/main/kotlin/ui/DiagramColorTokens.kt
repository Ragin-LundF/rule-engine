package ui

import androidx.compose.ui.graphics.Color
import ui.theme.ThemeController

// The part of the UI's Theme.kt the diagram reads. Theme.kt itself needs material, which the IDE does not
// bundle, so these getters are declared again here over the same palette. Keep them in step with Theme.kt.
val Bg: Color get() = ThemeController.palette.bg
val BgSurface: Color get() = ThemeController.palette.bgSurface
val PrimaryBlue: Color get() = ThemeController.palette.primaryBlue
val PrimaryGlow: Color get() = ThemeController.palette.primaryWash
val AccentGreen: Color get() = ThemeController.palette.accentGreen
val AccentGreenSoft: Color get() = ThemeController.palette.goodWash
val AccentRed: Color get() = ThemeController.palette.accentRed
val AccentRedSoft: Color get() = ThemeController.palette.dangerWash
val AccentOrange: Color get() = ThemeController.palette.accentOrange
val AccentOrangeSoft: Color get() = ThemeController.palette.warnWash
val TextPrimary: Color get() = ThemeController.palette.textPrimary
val TextSecondary: Color get() = ThemeController.palette.textSecondary
