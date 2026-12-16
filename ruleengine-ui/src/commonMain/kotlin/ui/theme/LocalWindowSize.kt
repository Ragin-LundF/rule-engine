package ui.theme

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.DpSize

/**
 * The window content size, read once at the shell root (design-tokens.md §1: `vw`/`vh` are fractions of the
 * window, never of a panel). `ui.theme.dimens.ResponsiveDimens` takes it as `window`. Throws when not
 * provided, so a missing provider can never pick a wrong breakpoint; component tests provide a `DpSize`.
 */
val LocalWindowSize: ProvidableCompositionLocal<DpSize> = compositionLocalOf {
    error("LocalWindowSize is not provided: WorkbenchShell provides it at its root")
}
