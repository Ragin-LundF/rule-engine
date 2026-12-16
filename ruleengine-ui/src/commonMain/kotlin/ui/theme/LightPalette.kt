package ui.theme

import androidx.compose.ui.graphics.Color
import ui.theme.model.AppPalette

/**
 * Light theme palette, the redesign's CSS variables (`--purple`/`--lavender`
 * from `.graphCanvas`). Fields without a CSS variable reuse the nearest one: `bgElevated`/`bgInput` are
 * `--paper`, `bgHover` is `--bg`, `textMuted` is `--sub`; `primaryBlueDim`/`primaryBlueLight` predate the
 * redesign and only feed Material's `primaryVariant`.
 */
val LightPalette = AppPalette(
    bg = Color(0xFFF4F6FA),
    bgSurface = Color(0xFFFFFFFF),
    bgElevated = Color(0xFFFFFFFF),
    bgHover = Color(0xFFF4F6FA),
    bgInput = Color(0xFFFFFFFF),
    borderColor = Color(0xFFDDE2EB),
    primaryBlue = Color(0xFF4844C7),
    primaryBlueDim = Color(0xFF1D4ED8),
    primaryBlueLight = Color(0xFF3B82F6),
    primaryWash = Color(0xFFEFEFFF),
    accentGreen = Color(0xFF08775E),
    goodWash = Color(0xFFE5F7F0),
    accentRed = Color(0xFFBA3650),
    dangerWash = Color(0xFFFFEDF1),
    accentOrange = Color(0xFF985107),
    warnWash = Color(0xFFFFF2DA),
    accentPurple = Color(0xFF6644AD),
    purpleWash = Color(0xFFF2ECFF),
    accentCyan = Color(0xFF166196),
    textPrimary = Color(0xFF1A253D),
    textSecondary = Color(0xFF596980),
    textMuted = Color(0xFF596980),
    textOnPrimary = Color(0xFFFFFFFF),
)
