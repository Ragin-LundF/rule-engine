package ui.editor.rules.sections

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import ui.dock.lineStartsOf
import ui.dock.measureNumbers
import ui.theme.WorkbenchType
import kotlin.test.Test
import kotlin.test.assertEquals

class LineNumberOffsetsTest {

    private val measurer = TextMeasurer(
        defaultFontFamilyResolver = createFontFamilyResolver(),
        defaultLocaleList = LocaleList(languageTags = "en-US"),
        defaultDensity = Density(density = 1f),
        defaultLayoutDirection = LayoutDirection.Ltr,
    )

    @Test
    fun `every number sits on the baseline of its line, also after a wrapped line`() {
        val text = "first line that is long enough to wrap\n\nthird"
        val layout = measurer.measure(
            text = text,
            style = WorkbenchType.mono,
            constraints = Constraints(maxWidth = 120),
        )
        val lineStarts = lineStartsOf(text = text)
        val numbers = measureNumbers(measurer = measurer, count = lineStarts.size)

        val offsets = lineNumberOffsets(
            layout = layout,
            numbers = numbers,
            lineStarts = lineStarts,
            top = 0f,
            right = 40f,
        )

        assertEquals(expected = 3, actual = offsets.size)
        lineStarts.forEachIndexed { line, start ->
            val textBaseline = layout.getLineBaseline(lineIndex = layout.getLineForOffset(offset = start))
            assertEquals(
                expected = textBaseline,
                actual = offsets[line].y + numbers[line].firstBaseline,
                message = "line ${line + 1}",
            )
        }
        assertEquals(expected = true, actual = layout.lineCount > 3, message = "the first line must wrap")
    }
}
