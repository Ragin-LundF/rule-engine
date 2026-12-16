package ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import ui.TextPrimary
import ui.TextSecondary
import ui.workbenchShapes
import ui.workbenchTypography
import kotlin.test.Test
import kotlin.test.assertEquals

/** The executable copy of design-tokens.md §3 (text styles, Material slots and shapes). */
class WorkbenchTypeTest {

    private class Row(
        val name: String,
        val style: TextStyle,
        val size: TextUnit,
        val weight: Int,
        val lineHeight: TextUnit,
        val spacing: TextUnit = 0.sp,
        val family: FontFamily? = FontFamily.Default,
        val uppercase: Boolean = false,
    )

    private val mono = FontFamily.Monospace
    private val normal = TextUnit.Unspecified
    private val cssLineBox = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    )

    private val rows = listOf(
        Row(name = "body", style = WorkbenchType.body, size = 14.sp, weight = 400, lineHeight = 1.48.em),
        Row(
            name = "h1",
            style = WorkbenchType.h1,
            size = 25.sp,
            weight = 700,
            lineHeight = 1.26.em,
            spacing = (-0.7).sp,
        ),
        Row(
            name = "h2",
            style = WorkbenchType.h2,
            size = 17.sp,
            weight = 700,
            lineHeight = 1.48.em,
            spacing = (-0.3).sp,
        ),
        Row(name = "h3", style = WorkbenchType.h3, size = 14.sp, weight = 700, lineHeight = 1.48.em),
        Row(name = "small", style = WorkbenchType.small, size = 12.sp, weight = 400, lineHeight = 1.48.em),
        Row(name = "button", style = WorkbenchType.button, size = 13.sp, weight = 550, lineHeight = 1.3.em),
        Row(name = "input", style = WorkbenchType.input, size = 13.sp, weight = 400, lineHeight = 1.48.em),
        Row(name = "tag", style = WorkbenchType.tag, size = 11.sp, weight = 650, lineHeight = 1.48.em),
        Row(name = "trailButton", style = WorkbenchType.trailButton, size = 12.sp, weight = 550, lineHeight = 1.3.em),
        Row(name = "tagInButton", style = WorkbenchType.tagInButton, size = 11.sp, weight = 650, lineHeight = 1.3.em),
        Row(
            name = "cap",
            style = WorkbenchType.cap,
            size = 11.sp,
            weight = 650,
            lineHeight = 1.48.em,
            spacing = 1.1.sp,
            uppercase = true,
        ),
        Row(name = "th", style = WorkbenchType.th, size = 11.sp, weight = 700, lineHeight = 1.48.em, uppercase = true),
        Row(
            name = "brand",
            style = WorkbenchType.brand,
            size = 16.sp,
            weight = 720,
            lineHeight = 1.48.em,
            spacing = (-0.45).sp,
        ),
        Row(name = "railLabel", style = WorkbenchType.railLabel, size = 11.5.sp, weight = 550, lineHeight = 1.3.em),
        Row(name = "navRule", style = WorkbenchType.navRule, size = 13.sp, weight = 500, lineHeight = 1.3.em),
        Row(
            name = "navRuleSelected",
            style = WorkbenchType.navRuleSelected,
            size = 13.sp,
            weight = 650,
            lineHeight = 1.3.em,
        ),
        Row(name = "navRuleMeta", style = WorkbenchType.navRuleMeta, size = 11.5.sp, weight = 400, lineHeight = 1.3.em),
        Row(name = "footer", style = WorkbenchType.footer, size = 11.5.sp, weight = 400, lineHeight = 1.48.em),
        Row(name = "num", style = WorkbenchType.num, size = 12.sp, weight = 400, lineHeight = 18.sp, family = mono),
        Row(name = "mono", style = WorkbenchType.mono, size = 13.sp, weight = 400, lineHeight = 1.65.em, family = mono),
        Row(
            name = "token",
            style = WorkbenchType.token,
            size = 13.sp,
            weight = 550,
            lineHeight = 1.65.em,
            family = mono,
        ),
        Row(
            name = "tokenMuted",
            style = WorkbenchType.tokenMuted,
            size = 13.sp,
            weight = 500,
            lineHeight = 1.65.em,
            family = mono,
        ),
        Row(name = "join", style = WorkbenchType.join, size = 11.sp, weight = 700, lineHeight = 1.3.em),
        Row(
            name = "strong",
            style = WorkbenchType.strong,
            size = TextUnit.Unspecified,
            weight = 650,
            lineHeight = normal,
            spacing = TextUnit.Unspecified,
            family = null,
        ),
        Row(
            name = "logicTitle",
            style = WorkbenchType.logicTitle,
            size = 11.sp,
            weight = 750,
            lineHeight = 1.48.em,
            spacing = 1.sp,
        ),
        Row(name = "leaf", style = WorkbenchType.leaf, size = 13.sp, weight = 550, lineHeight = normal, family = mono),
        Row(
            name = "leafOperator",
            style = WorkbenchType.leafOperator,
            size = 12.sp,
            weight = 550,
            lineHeight = normal,
            family = mono,
        ),
        Row(
            name = "treeTitle",
            style = WorkbenchType.treeTitle,
            size = 17.sp,
            weight = 650,
            lineHeight = normal,
            family = mono,
        ),
        Row(
            name = "nodeTitle",
            style = WorkbenchType.nodeTitle,
            size = 15.sp,
            weight = 650,
            lineHeight = normal,
            family = mono,
        ),
        Row(
            name = "flowNodeTitle",
            style = WorkbenchType.flowNodeTitle,
            size = 13.sp,
            weight = 650,
            lineHeight = normal,
            family = mono,
        ),
        Row(name = "ord", style = WorkbenchType.ord, size = 12.sp, weight = 600, lineHeight = normal, family = mono),
        Row(name = "treeMeta", style = WorkbenchType.treeMeta, size = 12.sp, weight = 400, lineHeight = 1.45.em),
        Row(
            name = "pathChoice",
            style = WorkbenchType.pathChoice,
            size = 12.5.sp,
            weight = 400,
            lineHeight = 1.5.em,
            family = mono,
        ),
        Row(
            name = "pathChoiceMeta",
            style = WorkbenchType.pathChoiceMeta,
            size = 11.sp,
            weight = 400,
            lineHeight = 1.6.em,
            family = mono,
        ),
        Row(
            name = "lineNumber",
            style = WorkbenchType.lineNumber,
            size = 11.sp,
            weight = 400,
            lineHeight = 1.65.em,
            family = mono,
        ),
        Row(
            name = "calculationSummary",
            style = WorkbenchType.calculationSummary,
            size = 13.sp,
            weight = 550,
            lineHeight = 1.48.em,
        ),
        Row(
            name = "codeSmall",
            style = WorkbenchType.codeSmall,
            size = 12.sp,
            weight = 400,
            lineHeight = 1.65.em,
            family = mono,
        ),
    )

    @Test
    fun everyTextStyleMatchesTheTokenTable() {
        rows.forEach { row ->
            assertEquals(expected = row.size, actual = row.style.fontSize, message = "${row.name} size")
            assertEquals(expected = row.weight, actual = row.style.fontWeight?.weight, message = "${row.name} weight")
            assertEquals(expected = row.lineHeight, actual = row.style.lineHeight, message = "${row.name} line height")
            assertEquals(
                expected = row.spacing,
                actual = row.style.letterSpacing,
                message = "${row.name} letter spacing",
            )
            assertEquals(expected = row.family, actual = row.style.fontFamily, message = "${row.name} family")
            assertEquals(
                // `.strong` only sets a weight: it must not override the surrounding text's line box.
                expected = if (row.style == WorkbenchType.strong) null else cssLineBox,
                actual = row.style.lineHeightStyle,
                message = "${row.name} keeps the CSS line box on a single line",
            )
            assertEquals(
                expected = row.uppercase,
                actual = WorkbenchType.isUppercase(style = row.style),
                message = "${row.name} case",
            )
            assertEquals(
                expected = row.uppercase,
                actual = WorkbenchType.isUppercase(style = row.style.copy(color = Color.Red)),
                message = "${row.name} case with a call-site colour",
            )
            assertEquals(
                expected = Color.Unspecified,
                actual = row.style.color,
                message = "${row.name} carries no colour",
            )
        }
    }

    @Test
    fun materialSlotsFollowTheWorkbenchStylesAndKeepTheirColours() {
        val typography = workbenchTypography()
        val slots = listOf(
            Triple(first = typography.body1, second = WorkbenchType.body, third = TextPrimary),
            Triple(first = typography.h4, second = WorkbenchType.h1, third = TextPrimary),
            Triple(first = typography.h5, second = WorkbenchType.h2, third = TextPrimary),
            Triple(first = typography.h6, second = WorkbenchType.h3, third = TextPrimary),
            Triple(first = typography.caption, second = WorkbenchType.small, third = TextSecondary),
            Triple(first = typography.button, second = WorkbenchType.button, third = Color.Unspecified),
            Triple(first = typography.subtitle1, second = WorkbenchType.button, third = TextPrimary),
            Triple(first = typography.body2, second = WorkbenchType.input, third = TextSecondary),
            Triple(first = typography.overline, second = WorkbenchType.cap, third = Color.Unspecified),
        )

        slots.forEach { (slot, style, colour) ->
            assertEquals(expected = style.copy(color = colour), actual = slot)
        }
    }

    @Test
    fun materialShapesFollowTheRadiusTokens() {
        assertEquals(expected = RoundedCornerShape(size = 7.dp), actual = workbenchShapes.small)
        assertEquals(expected = RoundedCornerShape(size = 10.dp), actual = workbenchShapes.medium)
        assertEquals(expected = RoundedCornerShape(size = 14.dp), actual = workbenchShapes.large)
    }
}
