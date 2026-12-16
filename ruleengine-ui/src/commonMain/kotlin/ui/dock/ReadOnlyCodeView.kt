package ui.dock

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.TextPrimary
import ui.TextSecondary
import ui.theme.ThemeController
import ui.theme.WorkbenchType
import ui.theme.dimens.DockDimens
import ui.theme.dimens.ShellDimens

/**
 * A file, shown and not editable.
 *
 * The one genuinely new primitive in the dock, because nothing in the module rendered highlighted text
 * without also letting it be typed into. `SelectionContainer` + `Text` rather than a
 * `BasicTextField(readOnly = true)`, for four reasons that all point the same way:
 *
 * - a text field takes focus, so clicking the preview would pull focus off the row or the editor the
 *   reader was working in, and a caret in a surface that cannot be typed into reads as a bug;
 * - the previewed text is regenerated on every edit, and rebuilding a `TextFieldValue` per
 *   recomposition is the failure `YamlEditorPane` already documents at length;
 * - a text field owns its own scrolling and fights the horizontal scroll a long DSL line needs, while
 *   `Text` composes with both;
 * - scrolling the marked line into view is `onTextLayout` plus `getLineTop`, which is direct here and
 *   would mean writing a selection into the value there.
 *
 * Selection and copy still work — that is what `SelectionContainer` is for. The dock's header carries a
 * copy button as well, for the whole file at once.
 *
 * Line numbers and the active line's fill are *drawn* behind the one `Text` from its layout (C-24), not
 * composed per line: a copied range is then the file's text and never its numbering, a line that wraps keeps its
 * number on its first row and its fill over all of them, and a file's worth of lines stays one node.
 */
@Suppress("FunctionNaming")
@Composable
internal fun ReadOnlyCodeView(
    text: String,
    annotate: (String) -> AnnotatedString,
    highlights: List<DockHighlight>,
    modifier: Modifier = Modifier,
) {
    // Keyed on the theme as well as on the inputs. `annotate` reads the palette through
    // `ThemeController`, and a colour read inside `remember` does not subscribe to it — so without
    // `isDark` in the key the preview would keep last theme's colours until the text next changed.
    val annotated = remember(text, annotate, ThemeController.isDark) { annotate(text) }
    val marked = remember(annotated, highlights) { annotated.withDockHighlights(highlights = highlights) }
    val lineStarts = remember(text) { lineStartsOf(text = text) }
    val active = remember(lineStarts, highlights) { activeLines(lineStarts = lineStarts, highlights = highlights) }
    val wrap = LocalDockWrap.current

    val measurer = rememberTextMeasurer()
    val numbers = remember(lineStarts.size, measurer) { measureNumbers(measurer = measurer, count = lineStarts.size) }
    val vertical = rememberScrollState()
    val horizontal = rememberScrollState()
    var layout by remember { mutableStateOf<TextLayoutResult?>(value = null) }

    // The point of marking the active line is lost if it is three screens down in a long file.
    val density = LocalDensity.current
    val firstActive = active.minOrNull()
    val markOffset = firstActive?.let { line ->
        markOffsetInLine(lineStarts = lineStarts, line = line, highlights = highlights)
    }
    LaunchedEffect(key1 = layout, key2 = firstActive, key3 = wrap) {
        val result = layout ?: return@LaunchedEffect
        val line = firstActive ?: return@LaunchedEffect
        if (lineStarts[line] > result.layoutInput.text.length) return@LaunchedEffect
        with(density) {
            val top = result.getLineTop(lineIndex = result.getLineForOffset(offset = lineStarts[line]))
            vertical.animateScrollTo(
                value = (top + DockDimens.PREVIEW_PADDING_V.toPx() - DockDimens.ACTIVE_LINE_SCROLL_TOP.toPx())
                    .toInt().coerceAtLeast(minimumValue = 0),
            )
            val x = result.getHorizontalPosition(
                offset = lineStarts[line] + (markOffset ?: 0),
                usePrimaryDirection = true,
            )
            val left = (x - DockDimens.ACTIVE_LINE_SCROLL_LEFT.toPx()).toInt().coerceAtLeast(minimumValue = 0)
            horizontal.animateScrollTo(value = if (wrap) 0 else left)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val viewport = maxWidth
        val scrolling = Modifier.horizontalScroll(state = horizontal)
        Box(modifier = Modifier.verticalScroll(state = vertical).padding(vertical = DockDimens.PREVIEW_PADDING_V)) {
            SelectionContainer {
                Text(
                    text = marked,
                    style = WorkbenchType.mono,
                    color = TextPrimary,
                    softWrap = wrap,
                    onTextLayout = { result -> layout = result },
                    modifier = (if (wrap) Modifier.fillMaxWidth() else scrolling.widthIn(min = viewport))
                        .drawBehind {
                            layout?.let { result ->
                                drawGutter(result = result, lineStarts = lineStarts, active = active, numbers = numbers)
                            }
                        }
                        .padding(
                            start = TEXT_INSET_START,
                            end = TEXT_INSET_END,
                        ),
                )
            }
        }
    }
}

/**
 * The active lines' fill with its start bar, then each line's number on the line's first row. Behind the text, so
 * the syntax colours stay on top.
 */
private fun DrawScope.drawGutter(
    result: TextLayoutResult,
    lineStarts: List<Int>,
    active: Set<Int>,
    numbers: List<TextLayoutResult>,
) {
    val length = result.layoutInput.text.length
    lineStarts.forEachIndexed { line, start ->
        if (start > length) return
        val end = if (line + 1 < lineStarts.size) lineStarts[line + 1] - 1 else length
        val firstRow = result.getLineForOffset(offset = start)
        if (line in active) {
            val top = result.getLineTop(lineIndex = firstRow)
            val lastRow = result.getLineForOffset(offset = end.coerceAtLeast(minimumValue = start))
            val height = result.getLineBottom(lineIndex = lastRow) - top
            drawRect(color = PrimaryGlow, topLeft = Offset(x = 0f, y = top), size = Size(size.width, height))
            drawRect(
                color = PrimaryBlue,
                topLeft = Offset(x = 0f, y = top),
                size = Size(ShellDimens.SELECTED_BAR.toPx(), height),
            )
        }
        val number = numbers[line]
        drawText(
            textLayoutResult = number,
            color = TextSecondary,
            topLeft = Offset(
                x = NUMBER_INSET.toPx(),
                y = result.getLineBaseline(lineIndex = firstRow) - number.firstBaseline,
            ),
        )
    }
}

// shortcut: every line number is measured and drawn, fine for rule files; limit it to the visible rows for huge ones.
internal fun measureNumbers(measurer: TextMeasurer, count: Int): List<TextLayoutResult> {
    return List(size = count) { index ->
        measurer.measure(text = (index + 1).toString(), style = WorkbenchType.lineNumber, softWrap = false)
    }
}

/** Where the drilled-in part starts within [line], so the horizontal scroll can bring it into view; null when none. */
private fun markOffsetInLine(lineStarts: List<Int>, line: Int, highlights: List<DockHighlight>): Int? {
    val start = lineStarts[line]
    val end = if (line + 1 < lineStarts.size) lineStarts[line + 1] else Int.MAX_VALUE
    return highlights
        .filter { highlight ->
            highlight.kind == DockHighlightKind.OCCURRENCE && highlight.range.first in start until end
        }
        .minOfOrNull { highlight -> highlight.range.first - start }
}

// The fill stays full width; the preview's horizontal padding insets only the numbers and the text.
private val NUMBER_INSET = DockDimens.PREVIEW_PADDING_H + DockDimens.LINE_PADDING_H
private val TEXT_INSET_START = NUMBER_INSET + DockDimens.LINE_NUMBER_WIDTH
private val TEXT_INSET_END = NUMBER_INSET
