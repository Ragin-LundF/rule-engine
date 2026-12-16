package ui.components.text

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import org.jetbrains.skiko.hostOs
import ui.AccentCyan
import ui.theme.WorkbenchType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** R7 "Keep every character reachable": wrapped between tokens, copied and read out exactly. */
@OptIn(ExperimentalTestApi::class)
class SeparatorWrappedTextTest {

    @Test
    fun `a long path wraps only at its separators`() {
        var layout: TextLayoutResult? = null
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                val measurer = rememberTextMeasurer()
                layout = measurer.measure(
                    text = SeparatorBreaks.hinted(text = AnnotatedString(text = LONG_PATH)),
                    style = WorkbenchType.mono,
                    constraints = Constraints(maxWidth = NARROW_PX),
                )
            }
            waitForIdle()
        }
        val result = requireNotNull(layout)
        assertTrue(actual = result.lineCount > 2, message = "the path should wrap at $NARROW_PX px")
        val shown = result.layoutInput.text.text
        (0 until result.lineCount - 1).forEach { line ->
            val end = result.getLineEnd(lineIndex = line)
            assertEquals(
                expected = SeparatorBreaks.HINT,
                actual = shown[end - 1],
                message = "line $line breaks inside a name: '${shown.substring(startIndex = 0, endIndex = end)}'",
            )
        }
    }

    @Test
    fun `copying a wrapped condition of more than 1000 characters gives the exact text`() {
        val copied = mutableListOf<String>()
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                SeparatorWrappedText(
                    text = LONG_CONDITION,
                    style = WorkbenchType.mono,
                    modifier = Modifier.width(width = with(LocalDensity.current) { NARROW_PX.toDp() }),
                    copyTo = { text -> copied.add(text) },
                )
            }
            // One accessible text, without hints.
            val node = onNodeWithText(text = LONG_CONDITION)
            node.performMouseInput {
                moveTo(position = Offset(x = 1f, y = 1f))
                press()
                moveTo(position = Offset(x = width - 1f, y = height - 1f))
                release()
            }
            node.performKeyInput {
                withKeyDown(key = if (hostOs.isMacOS) Key.MetaLeft else Key.CtrlLeft) { pressKey(key = Key.C) }
            }
            waitForIdle()
        }
        assertTrue(actual = LONG_CONDITION.length > 1000)
        assertTrue(actual = copied.isNotEmpty())
        // Compose Desktop 1.12 copies on both key-down and key-up; every copy must be the exact text.
        assertEquals(expected = setOf(LONG_CONDITION), actual = copied.toSet())
    }

    @Test
    fun `hints keep every style on its characters`() {
        val styled = buildAnnotatedString {
            append(text = "sum(")
            withStyle(style = SpanStyle(color = AccentCyan)) { append(text = "a.b[x]") }
            append(text = ")")
        }
        val shown = SeparatorBreaks.hinted(text = styled)

        assertEquals(expected = "sum(\u200Ba\u200B.b\u200B[x])", actual = shown.text)
        val styledText = shown.spanStyles.joinToString(separator = "") { span ->
            shown.text.substring(startIndex = span.start, endIndex = span.end)
        }
        assertEquals(expected = "a.b[x]", actual = SeparatorBreaks.stripped(text = styledText))
        assertEquals(expected = styled.text, actual = SeparatorBreaks.stripped(text = shown.text))
    }

    @Test
    fun `a text that holds a zero-width space itself gets no hints, so nothing of it is stripped`() {
        val own = AnnotatedString(text = "\"a\u200Bb\".c")

        assertEquals(expected = own, actual = SeparatorBreaks.hinted(text = own))
        assertFalse(actual = SeparatorBreaks.hinted(text = AnnotatedString(text = "a.b")).text == "a.b")
    }

    @Test
    fun `a decimal number is never split at its point`() {
        val shown = SeparatorBreaks.hinted(text = AnnotatedString(text = "ratio < 0.075 and a.b")).text

        assertEquals(expected = "ratio < 0.075 and a${SeparatorBreaks.HINT}.b", actual = shown)
    }

    private companion object {
        const val WIDTH = 600
        const val HEIGHT = 3000
        const val NARROW_PX = 240

        const val LONG_PATH = "ledger.sales.store.byMonth[monthKey in ledger.closedMonths].net/" +
            "reports/byRegion/north.east.totals"

        /** A synthetic keyed sum: every source names its own collection and filter. */
        val LONG_CONDITION = "sum(sumByKey(\"monthKey\", " +
            (1..12).joinToString(separator = ", ") { n ->
                "ledger.sales.channel$n.byMonth[monthKey in ledger.closedMonths and monthKey != \"m$n\"].net"
            } + ")) > 0"
    }
}
