package ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * The workbench text styles (design-tokens.md §3, values from workbench.css). No style carries a colour:
 * the call site adds it, so a style never freezes the theme.
 *
 * An unspecified line height means CSS `normal` or `inherit`: a style passed to `Text(style = …)` is not
 * merged with `LocalTextStyle`, so it falls back to the font's natural line height.
 *
 * Every style with a line height keeps the CSS line box on a single line too (see [CSS_LINE_BOX]).
 */
object WorkbenchType {

    private val BODY_LINE = 1.48.em
    private val CONTROL_LINE = 1.3.em
    private val CODE_LINE = 1.65.em

    // CSS gives a single line its full line height, centred; Compose trims it to the glyphs by default.
    // Harmless on an unspecified line height: Compose applies it only together with one.
    private val CSS_LINE_BOX = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    )

    val body: TextStyle get() = sans(size = 14.sp, weight = FontWeight.Normal)
    val h1: TextStyle get() = sans(size = 25.sp, weight = FontWeight.Bold, lineHeight = 1.26.em, spacing = (-0.7).sp)
    val h2: TextStyle get() = sans(size = 17.sp, weight = FontWeight.Bold, spacing = (-0.3).sp)
    val h3: TextStyle get() = sans(size = 14.sp, weight = FontWeight.Bold)
    val small: TextStyle get() = sans(size = 12.sp, weight = FontWeight.Normal)
    val button: TextStyle get() = sans(size = 13.sp, weight = FontWeight(550), lineHeight = CONTROL_LINE)

    /** `.trail button`: the button style at the trail's 12 px. */
    val trailButton: TextStyle get() = sans(size = 12.sp, weight = FontWeight(550), lineHeight = CONTROL_LINE)
    val input: TextStyle get() = sans(size = 13.sp, weight = FontWeight.Normal)
    val tag: TextStyle get() = sans(size = 11.sp, weight = FontWeight(650))

    /** A tag inside a button inherits the button's line height. */
    val tagInButton: TextStyle get() = sans(size = 11.sp, weight = FontWeight(650), lineHeight = CONTROL_LINE)

    /** Uppercase: see [isUppercase]. */
    val cap: TextStyle get() = sans(size = 11.sp, weight = FontWeight(650), spacing = 1.1.sp)

    /** Uppercase: see [isUppercase]. */
    val th: TextStyle get() = sans(size = 11.sp, weight = FontWeight.Bold)
    val brand: TextStyle get() = sans(size = 16.sp, weight = FontWeight(720), spacing = (-0.45).sp)
    val railLabel: TextStyle get() = sans(size = 11.5.sp, weight = FontWeight(550), lineHeight = CONTROL_LINE)
    val navRule: TextStyle get() = sans(size = 13.sp, weight = FontWeight.Medium, lineHeight = CONTROL_LINE)
    val navRuleSelected: TextStyle get() = sans(size = 13.sp, weight = FontWeight(650), lineHeight = CONTROL_LINE)
    val navRuleMeta: TextStyle get() = sans(size = 11.5.sp, weight = FontWeight.Normal, lineHeight = CONTROL_LINE)
    val footer: TextStyle get() = sans(size = 11.5.sp, weight = FontWeight.Normal)
    val num: TextStyle get() = mono(size = 12.sp, weight = FontWeight.Normal, lineHeight = 18.sp)
    val mono: TextStyle get() = mono(size = 13.sp, weight = FontWeight.Normal, lineHeight = CODE_LINE)
    val token: TextStyle get() = mono(size = 13.sp, weight = FontWeight(550), lineHeight = CODE_LINE)
    val tokenMuted: TextStyle get() = mono(size = 13.sp, weight = FontWeight.Medium, lineHeight = CODE_LINE)
    val join: TextStyle get() = sans(size = 11.sp, weight = FontWeight.Bold, lineHeight = CONTROL_LINE)

    /** `.strong`: only the weight; size, line height and family come from the surrounding text. */
    val strong: TextStyle get() = TextStyle(fontWeight = FontWeight(650))
    val logicTitle: TextStyle get() = sans(size = 11.sp, weight = FontWeight(750), spacing = 1.sp)
    val leaf: TextStyle get() = mono(size = 13.sp, weight = FontWeight(550))
    val leafOperator: TextStyle get() = mono(size = 12.sp, weight = FontWeight(550))
    val treeTitle: TextStyle get() = mono(size = 17.sp, weight = FontWeight(650))
    val nodeTitle: TextStyle get() = mono(size = 15.sp, weight = FontWeight(650))
    val flowNodeTitle: TextStyle get() = mono(size = 13.sp, weight = FontWeight(650))
    val ord: TextStyle get() = mono(size = 12.sp, weight = FontWeight.SemiBold)
    val treeMeta: TextStyle get() = sans(size = 12.sp, weight = FontWeight.Normal, lineHeight = 1.45.em)

    // `.pathChoice` sets the `font` shorthand, which resets the button's 550 to normal.
    val pathChoice: TextStyle get() = mono(size = 12.5.sp, weight = FontWeight.Normal, lineHeight = 1.5.em)
    val pathChoiceMeta: TextStyle get() = mono(size = 11.sp, weight = FontWeight.Normal, lineHeight = 1.6.em)
    val lineNumber: TextStyle get() = mono(size = 11.sp, weight = FontWeight.Normal, lineHeight = CODE_LINE)
    val calculationSummary: TextStyle get() = sans(size = 13.sp, weight = FontWeight(550))
    val codeSmall: TextStyle get() = mono(size = 12.sp, weight = FontWeight.Normal, lineHeight = CODE_LINE)

    /**
     * CSS `text-transform: uppercase` (`cap`, `th`). A [TextStyle] has no casing, so the call site
     * uppercases the text it shows in one of these styles.
     */
    fun isUppercase(style: TextStyle): Boolean {
        val uncoloured = style.copy(color = Color.Unspecified)
        return uncoloured == cap || uncoloured == th
    }

    private fun sans(
        size: TextUnit,
        weight: FontWeight,
        lineHeight: TextUnit = BODY_LINE,
        spacing: TextUnit = 0.sp,
    ): TextStyle {
        return TextStyle(
            fontFamily = FontFamily.Default,
            fontSize = size,
            fontWeight = weight,
            lineHeight = lineHeight,
            letterSpacing = spacing,
            lineHeightStyle = CSS_LINE_BOX,
        )
    }

    private fun mono(size: TextUnit, weight: FontWeight, lineHeight: TextUnit = TextUnit.Unspecified): TextStyle {
        return TextStyle(
            fontFamily = FontFamily.Monospace,
            fontSize = size,
            fontWeight = weight,
            lineHeight = lineHeight,
            letterSpacing = 0.sp,
            lineHeightStyle = CSS_LINE_BOX,
        )
    }
}
