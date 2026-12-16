package ui.theme

import androidx.compose.ui.graphics.Color
import ui.theme.model.AppPalette

/** Dark theme palette, the `.dark` CSS variables of `workbench.css`; same field mapping as [LightPalette]. */
val DarkPalette = AppPalette(
    bg = Color(0xFF141926),
    bgSurface = Color(0xFF1D2434),
    bgElevated = Color(0xFF1D2434),
    bgHover = Color(0xFF141926),
    bgInput = Color(0xFF1D2434),
    borderColor = Color(0xFF343F54),
    primaryBlue = Color(0xFFB6B5FF),
    primaryBlueDim = Color(0xFF3B72D9),
    primaryBlueLight = Color(0xFF7FABF7),
    primaryWash = Color(0xFF34345A),
    accentGreen = Color(0xFF65DFB9),
    goodWash = Color(0xFF173E39),
    accentRed = Color(0xFFFF96A8),
    dangerWash = Color(0xFF492936),
    accentOrange = Color(0xFFFFCC87),
    warnWash = Color(0xFF49341D),
    accentPurple = Color(0xFFC3A6FF),
    purpleWash = Color(0xFF30284A),
    accentCyan = Color(0xFF84C7FF),
    textPrimary = Color(0xFFEDF2FE),
    textSecondary = Color(0xFFADBAD1),
    textMuted = Color(0xFFADBAD1),
    textOnPrimary = Color(0xFFFFFFFF),
)
