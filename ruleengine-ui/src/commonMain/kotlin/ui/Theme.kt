package ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Colors
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Shapes
import androidx.compose.material.Typography
import androidx.compose.material.darkColors
import androidx.compose.material.lightColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import ui.theme.PanelType
import ui.theme.ThemeController
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.SurfaceDimens

// ── Modern dark-blue palette ─────────────────────────────────────────────────
// Every token is a getter over the current theme's snapshot-state palette
// (ui.theme.ThemeController), rather than a plain val. Compose snapshot reads
// register during composition no matter where the read happens syntactically,
// so every existing usage site (including non-composable code such as
// SyntaxHighlighter.annotateRule) keeps working unchanged and recomposes when
// the theme switches.
//
// ⚠ With one exception: a read inside a `remember` block does NOT subscribe that block. remember
// re-runs only when its keys change, so anything that bakes a colour into a cached value must take
// `ThemeController.isDark` as a key. Both syntax highlighters do; they showed the previous theme's
// token colours until they did. A plain `val` at file scope is the same trap without the escape —
// it freezes at class-load, so never capture a colour getter in one.

// Neutral foundation
val Bg: Color get() = ThemeController.palette.bg
val BgSurface: Color get() = ThemeController.palette.bgSurface
val BgElevated: Color get() = ThemeController.palette.bgElevated
val BgHover: Color get() = ThemeController.palette.bgHover
val BgInput: Color get() = ThemeController.palette.bgInput
val BorderColor: Color get() = ThemeController.palette.borderColor

// Primary / info
val PrimaryBlue: Color get() = ThemeController.palette.primaryBlue
val PrimaryBlueDim: Color get() = ThemeController.palette.primaryBlueDim
val PrimaryBlueLight: Color get() = ThemeController.palette.primaryBlueLight
val PrimaryGlow: Color get() = ThemeController.palette.primaryWash

// Semantic accents
val AccentGreen: Color get() = ThemeController.palette.accentGreen
val AccentGreenSoft: Color get() = ThemeController.palette.goodWash
val AccentRed: Color get() = ThemeController.palette.accentRed
val AccentRedSoft: Color get() = ThemeController.palette.dangerWash
val AccentOrange: Color get() = ThemeController.palette.accentOrange
val AccentOrangeSoft: Color get() = ThemeController.palette.warnWash
val AccentPurple: Color get() = ThemeController.palette.accentPurple
val AccentPurpleSoft: Color get() = ThemeController.palette.purpleWash
val AccentCyan: Color get() = ThemeController.palette.accentCyan
val AccentCyanSoft: Color get() = AccentCyan.copy(alpha = 0.12f)

// Text
val TextPrimary: Color get() = ThemeController.palette.textPrimary
val TextSecondary: Color get() = ThemeController.palette.textSecondary
val TextMuted: Color get() = ThemeController.palette.textMuted
val TextOnPrimary: Color get() = ThemeController.palette.textOnPrimary

// DSL syntax highlighting colours. A number is a value like a string (`.value` in workbench.css),
// so it looks the same in a builder row and in Code.
val ColorKeyword: Color get() = PrimaryBlue
val ColorLogic: Color get() = PrimaryBlue
val ColorField: Color get() = AccentCyan
val ColorAction: Color get() = AccentPurple
val ColorString: Color get() = AccentGreen
val ColorNumber: Color get() = AccentGreen
val ColorOp: Color get() = TextSecondary

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = materialColors(),
        typography = workbenchTypography(),
        shapes = workbenchShapes,
        content = content,
    )
}

/**
 * Material's own colour slots, filled from the workbench palette.
 *
 * The two branches assign the same tokens: only `darkColors`/`lightColors` differ, because Material
 * derives a few unset slots differently depending on which it is. Every token here is a getter, so
 * both read the palette that is current when this runs.
 */
private fun materialColors(): Colors = if (ThemeController.isDark) {
    darkColors(
        background      = Bg,
        surface         = BgSurface,
        primary         = PrimaryBlue,
        primaryVariant  = PrimaryBlueDim,
        secondary       = AccentGreen,
        secondaryVariant= AccentPurple,
        error           = AccentRed,
        onBackground    = TextPrimary,
        onSurface       = TextPrimary,
        onPrimary       = TextOnPrimary,
        onSecondary     = Bg,
        onError         = Color.White,
    )
} else {
    lightColors(
        background      = Bg,
        surface         = BgSurface,
        primary         = PrimaryBlue,
        primaryVariant  = PrimaryBlueDim,
        secondary       = AccentGreen,
        secondaryVariant= AccentPurple,
        error           = AccentRed,
        onBackground    = TextPrimary,
        onSurface       = TextPrimary,
        onPrimary       = TextOnPrimary,
        onSecondary     = Bg,
        onError         = Color.White,
    )
}

/**
 * Material's text slots, filled from [WorkbenchType] so untouched `MaterialTheme.typography` call sites follow
 * the workbench styles. Each slot keeps the colour it had before; `subtitle2` has no workbench style.
 */
internal fun workbenchTypography(): Typography {
    return Typography(
        h4 = WorkbenchType.h1.copy(color = TextPrimary),
        h5 = WorkbenchType.h2.copy(color = TextPrimary),
        h6 = WorkbenchType.h3.copy(color = TextPrimary),
        subtitle1 = WorkbenchType.button.copy(color = TextPrimary),
        subtitle2 = TextStyle(
            fontWeight = FontWeight.Medium,
            fontSize   = PanelType.SUBTITLE_SIZE,
            letterSpacing = PanelType.SUBTITLE_LETTER_SPACING,
            color = TextSecondary,
        ),
        body1 = WorkbenchType.body.copy(color = TextPrimary),
        body2 = WorkbenchType.input.copy(color = TextSecondary),
        button = WorkbenchType.button,
        caption = WorkbenchType.small.copy(color = TextSecondary),
        overline = WorkbenchType.cap,
    )
}

internal val workbenchShapes = Shapes(
    small = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS),
    medium = RoundedCornerShape(size = CanvasDimens.BOX_RADIUS),
    large = RoundedCornerShape(size = SurfaceDimens.DIALOG_RADIUS),
)
