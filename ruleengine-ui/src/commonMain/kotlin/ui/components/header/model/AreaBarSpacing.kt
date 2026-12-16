package ui.components.header.model

import androidx.compose.ui.unit.Dp

/** The area bar's spacing at one window size (D-9: window breakpoints set spacing, the panel sets labels). */
data class AreaBarSpacing(
    val paddingH: Dp,
    val gap: Dp,
    val bindingPaddingH: Dp,
    val bindingGap: Dp,
    val primaryPaddingH: Dp,
)
