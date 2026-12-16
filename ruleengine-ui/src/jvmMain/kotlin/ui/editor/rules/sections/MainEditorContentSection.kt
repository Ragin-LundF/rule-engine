package ui.editor.rules.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import kotlinx.coroutines.launch
import ruleengine.core.analysis.VariableUsage
import ruleengine.dsl.parser.Parser
import ui.Bg
import ui.BorderColor
import ui.PrimaryBlue
import ui.TextMuted
import ui.TextPrimary
import ui.autocompletion.AutoCompleteDropdown
import ui.autocompletion.buildContextualCompletions
import ui.autocompletion.model.CompletionItem
import ui.components.text.currentValue
import ui.components.text.highlightedBy
import ui.components.text.rememberTextFieldStateOf
import ui.components.text.setValue
import ui.dock.ResizeGrip
import ui.dock.lineStartsOf
import ui.dock.measureNumbers
import ui.dsl.annotateRule
import ui.editor.AUTOCOMPLETE_HINT
import ui.editor.CodeEditing
import ui.editor.CodeFindBar
import ui.editor.caretAtFirstPress
import ui.editor.rules.RuleEditorState
import ui.editor.rules.autoClosingBraceDedent
import ui.editor.rules.drawTopLine
import ui.editor.rules.dslLineOpensBlock
import ui.editor.rules.isAbout
import ui.settings.SettingsController
import ui.theme.LocalWindowSize
import ui.theme.ThemeController
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.PanelDimens
import ui.workbench.diagram.DiagramModeHost
import ui.workbench.diagram.exportDiagramPng
import ui.workbench.diagram.rememberDiagramData
import ui.workbench.model.history.RowAnchor

/** The rule DSL indents four spaces per level. */
private const val DSL_INDENT = "    "

/** Main editor content: the code editor with line numbers and autocomplete, or the diagram view. */
@Suppress("FunctionNaming", "LongMethod", "CyclomaticComplexMethod")
@Composable
fun ColumnScope.MainEditorContentSection(
    state: RuleEditorState,
    diagramGraphicsLayer: GraphicsLayer,
    isDiagram: Boolean,
    chosenRuleId: String? = null,
    onOpenCondition: ((ruleId: String, anchor: RowAnchor) -> Unit)? = null,
    onOpenRule: ((ruleId: String) -> Unit)? = null,
) {
    var ruleValue by state.ruleValue
    var parsedSchema by state.parsedSchema
    var parsedActionSchema by state.parsedActionSchema
    var diagnosticsList by state.diagnosticsList
    var showAutoComplete by state.showAutoComplete
    var autoCompleteIndex by state.autoCompleteIndex
    var autoCompleteWord by state.autoCompleteWord
    var dslContext by state.dslContext
    var cursorRect by state.cursorRect

    // ── Local editor state ─────────────────────────────────────────────────────
    val editorScrollState = rememberScrollState()
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(value = null) }
    var editorFocused by remember { mutableStateOf(value = false) }
    val editorFocus = remember { FocusRequester() }
    // Focus only once the field is composed with the clicked caret: its focus handler scrolls to the caret it
    // holds, and a focus requested a frame later can still win the race against that recomposition in the app.
    var focusAtCaret by remember { mutableStateOf<Int?>(value = null) }
    LaunchedEffect(key1 = focusAtCaret) {
        if (focusAtCaret != null) {
            editorFocus.requestFocus()
            focusAtCaret = null
        }
    }
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer()
    var findOpen by remember { mutableStateOf(value = false) }
    var findRequests by remember { mutableIntStateOf(value = 0) }
    var findQuery by remember { mutableStateOf(value = "") }

    // ── Parsed rules for live diagram view ────────────────────────────────────
    val diagramView by state.diagramView
    val diagramRules = remember(ruleValue.text) {
        runCatching { Parser(input = ruleValue.text).parseRules() }.getOrElse { emptyList() }
    }

    // ── Syntax highlighting ───────────────────────────────────────────────────
    // `isDark` is a key, not incidental: the colours annotateRule bakes in come from the palette,
    // and a snapshot read inside a remember block does not invalidate that block. Without the key
    // the spans keep the palette that was active when the text last changed, so switching theme
    // left dark-mode token colours on a light background.
    // Only what belongs to the file on screen. An entry-wide validation reports every file, and each
    // diagnostic's line is relative to its own — so underlining them all would mark lines of this file
    // for problems in another.
    val openFile = state.selectedManifestRuleFile.value
    val underlined = remember(diagnosticsList, openFile) {
        diagnosticsList.filter { diagnostic -> diagnostic.isAbout(openFile = openFile) }
    }
    // The text is not a key: the field reruns the transformation on every edit itself.
    val highlighting = remember(parsedSchema, parsedActionSchema, underlined, ThemeController.isDark) {
        highlightedBy { text ->
            annotateRule(text = text, schema = parsedSchema, actions = parsedActionSchema, diagnostics = underlined)
        }
    }
    val field = rememberTextFieldStateOf(value = ruleValue) { edited ->
        // Any edit or caret move ends the shortcut's window for a stray space, as the text-input path's did.
        state.swallowShortcutSpace.value = false
        ruleValue = edited
    }

    // The editor's own edits go straight into the field, so a key pressed right after typing never works on
    // the text before it; they reach ruleValue from there like typing does.
    fun applyEdit(text: String, cursor: Int) {
        field.setValue(value = TextFieldValue(text = text, selection = TextRange(index = cursor)))
    }

    fun acceptSuggestion(item: CompletionItem) {
        val current = field.currentValue()
        val edit = CodeEditing.applySuggestion(
            text = current.text,
            wordStart = state.autoCompleteWordStart.value,
            cursor = current.selection.start,
            insertText = item.insertText,
        )
        applyEdit(text = edit.text, cursor = edit.cursor)
        showAutoComplete = false
    }

    // Variables the open buffer publishes, with the clause that writes each one. Derived from the text
    // rather than from the saved entry so a `set` clause is offered as soon as it is typed, before the
    // file is written to disk. The kind is what lets an action declaring `variable_list` be offered only
    // the accumulators.
    val variableKinds = remember(ruleValue.text) {
        runCatching {
            Parser(input = ruleValue.text).parseRules()
                .flatMap { rule -> VariableUsage.writeKindsOf(rule = rule).entries }
                .associate { entry -> entry.key to entry.value }
        }.getOrDefault(defaultValue = emptyMap())
    }
    val variableNames = remember(variableKinds) { variableKinds.keys.toList() }

    // ── Context-aware autocomplete suggestions ────────────────────────────────
    val filteredSuggestions = remember(autoCompleteWord, dslContext, parsedSchema, parsedActionSchema, variableKinds) {
        val candidates = buildContextualCompletions(
            context = dslContext,
            schema = parsedSchema,
            actionSchema = parsedActionSchema,
            variableNames = variableNames,
            variableKinds = variableKinds,
        )
        CodeEditing.filterSuggestions(
            candidates = candidates,
            word = autoCompleteWord,
            label = { item -> item.label },
            kindOrder = { item -> item.kind.ordinal },
        )
    }

    // ── Code Editor or Diagram view ───────────────────────────────
    if (isDiagram) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(shape = RoundedCornerShape(size = PanelDimens.RADIUS_6))
                .border(
                    width = ControlDimens.BORDER,
                    color = BorderColor,
                    shape = RoundedCornerShape(size = PanelDimens.RADIUS_6),
                ),
        ) {
            // Pass the capture layer down so recording happens on the
            // full-height content column, not on this clipped viewport box.
            DiagramModeHost(
                state = state,
                data = rememberDiagramData(state = state, rules = diagramRules),
                expanded = false,
                onToggleExpanded = { state.showExpandedDiagram.value = true },
                onExportPng = {
                    scope.launch { exportDiagramPng(state = state, diagramGraphicsLayer = diagramGraphicsLayer) }
                },
                captureLayer = diagramGraphicsLayer,
                chosenRuleId = chosenRuleId,
                onOpenCondition = onOpenCondition,
                onOpenRule = onOpenRule,
            )
        }
    } else {

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = CanvasDimens.CODE_COLUMN_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = openFile ?: FALLBACK_FILE_NAME,
                style = WorkbenchType.h2,
                color = TextPrimary,
                modifier = Modifier.weight(1f),
            )
            Text(text = AUTOCOMPLETE_HINT, style = WorkbenchType.small, color = TextMuted)
        }
        val lineNumberWidthDp = PanelDimens.EDITOR_LINE_NUMBER_WIDTH
        val editorPaddingDp = PanelDimens.SPACE_14
        if (findOpen) {
            val starts = remember(ruleValue.text, findQuery) {
                CodeEditing.matchStarts(text = ruleValue.text, query = findQuery)
            }
            CodeFindBar(
                query = findQuery,
                onQueryChange = { query -> findQuery = query },
                result = findResult(starts = starts, query = findQuery, selection = ruleValue.selection),
                focusRequest = findRequests,
                onNext = {
                    val selection = ruleValue.selection
                    val onMatch = selection.length == findQuery.length && selection.start in starts
                    val from = if (onMatch) selection.start + 1 else selection.start
                    val next = starts.firstOrNull { start -> start >= from } ?: starts.firstOrNull()
                    if (next != null) {
                        ruleValue = ruleValue.copy(selection = TextRange(start = next, end = next + findQuery.length))
                        textLayoutResult?.let { layout ->
                            val top = layout.getBoundingBox(offset = next).top
                            scope.launch {
                                editorScrollState.scrollTo(
                                    value = (top - editorScrollState.viewportSize / 2).toInt().coerceAtLeast(0),
                                )
                            }
                        }
                    }
                },
                onClose = {
                    findOpen = false
                    editorFocus.requestFocus()
                },
            )
        }
        val lineStarts = remember(ruleValue.text) { lineStartsOf(text = ruleValue.text) }
        val currentLine = remember(lineStarts, ruleValue.selection.start) {
            lineStarts.indexOfLast { start -> start <= ruleValue.selection.start }
        }
        val numbers = remember(lineStarts.size, measurer) {
            measureNumbers(measurer = measurer, count = lineStarts.size)
        }

        val windowHeight = LocalWindowSize.current.height
        val defaultEditorHeight = windowHeight * CanvasDimens.CODE_SOURCE_HEIGHT_FRACTION
        var editorHeight by remember { mutableStateOf(value = defaultEditorHeight) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(weight = 1f, fill = false)
                .height(height = editorHeight)
                .clip(shape = RoundedCornerShape(size = PanelDimens.RADIUS_6))
                .background(color = Bg)
                .border(
                    width = ControlDimens.BORDER,
                    color = if (editorFocused) PrimaryBlue else BorderColor,
                    shape = RoundedCornerShape(size = PanelDimens.RADIUS_6),
                ),
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // ── Line-number gutter ─────────────────────────────────
                Box(
                    modifier = Modifier
                        .width(lineNumberWidthDp)
                        .fillMaxHeight()
                        .background(color = ui.BgSurface)
                        .drawTopLine(w = PanelDimens.SPACE_0, color = BorderColor),
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize().drawBehind {
                            textLayoutResult?.let { layout ->
                                drawLineNumbers(
                                    layout = layout,
                                    numbers = numbers,
                                    lineStarts = lineStarts,
                                    currentLine = currentLine,
                                    scroll = editorScrollState.value,
                                    top = editorPaddingDp.toPx(),
                                    right = size.width - CanvasDimens.CODE_GUTTER_END_PADDING.toPx(),
                                )
                            }
                        },
                    )
                }
                // Gutter separator
                Box(Modifier.width(ControlDimens.BORDER).fillMaxHeight().background(BorderColor))

                // ── Scrollable text area ───────────────────────────────
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(editorScrollState),
                ) {
                    BasicTextField(
                        state = field,
                        inputTransformation = remember(state) { ruleInputTransformation(state = state) },
                        outputTransformation = highlighting,
                        onTextLayout = { getResult ->
                            val result = getResult()
                            if (result != null) {
                                textLayoutResult = result
                                val cursor = field.selection.start.coerceIn(0, field.text.length)
                                val _ = runCatching { cursorRect = result.getCursorRect(offset = cursor) }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = PanelDimens.EDITOR_MIN_HEIGHT)
                            .padding(all = editorPaddingDp)
                            .focusRequester(focusRequester = editorFocus)
                            .onFocusChanged { focus -> editorFocused = focus.isFocused }
                            .caretAtFirstPress(
                                isFocused = { editorFocused },
                                offsetAt = { position -> textLayoutResult?.getOffsetForPosition(position = position) },
                                onCaret = { offset ->
                                    field.edit { selection = TextRange(index = offset.coerceIn(0, length)) }
                                    focusAtCaret = offset
                                },
                            )
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when {
                                    event.key == Key.F && (event.isMetaPressed || event.isCtrlPressed) -> {
                                        findOpen = true
                                        findRequests++
                                        true
                                    }

                                    // ── Open the completion popup on demand ───────────
                                    SettingsController.autoCompleteShortcut.matches(event = event) -> {
                                        state.autoCompleteAnchor.value = state.autoCompleteWordStart.value
                                        state.swallowShortcutSpace.value =
                                            SettingsController.autoCompleteShortcut.insertsCharacter
                                        showAutoComplete = true
                                        true
                                    }

                                    // ── Autocomplete navigation ───────────────────────
                                    // Only consume direction keys when suggestions are available.
                                    event.key == Key.Escape && showAutoComplete -> {
                                        showAutoComplete = false; true
                                    }

                                    event.key == Key.DirectionDown && showAutoComplete &&
                                            filteredSuggestions.isNotEmpty() -> {
                                        autoCompleteIndex = (autoCompleteIndex + 1)
                                            .coerceAtMost(maximumValue = filteredSuggestions.size - 1)
                                        true
                                    }

                                    event.key == Key.DirectionUp && showAutoComplete &&
                                            filteredSuggestions.isNotEmpty() -> {
                                        autoCompleteIndex = (autoCompleteIndex - 1).coerceAtLeast(
                                            minimumValue = 0
                                        )
                                        true
                                    }

                                    event.key == Key.Tab && showAutoComplete &&
                                            filteredSuggestions.isNotEmpty() -> {
                                        acceptSuggestion(item = filteredSuggestions[autoCompleteIndex])
                                        true
                                    }

                                    // ── Enter: smart DSL indentation ──────────────────────
                                    event.key == Key.Enter -> {
                                        if (showAutoComplete) showAutoComplete = false
                                        val current = field.currentValue()
                                        val edit = CodeEditing.breakLine(
                                            text = current.text,
                                            selectionStart = current.selection.start,
                                            selectionEnd = current.selection.end,
                                            indentUnit = DSL_INDENT,
                                            opensBlock = { line -> dslLineOpensBlock(trimmedLine = line) },
                                        )
                                        applyEdit(text = edit.text, cursor = edit.cursor)
                                        true
                                    }
                                    // ── Tab: indent / dedent ──────────────────────────
                                    event.key == Key.Tab -> {
                                        val current = field.currentValue()
                                        val edit = if (event.isShiftPressed) {
                                            CodeEditing.dedent(
                                                text = current.text,
                                                selectionStart = current.selection.start,
                                                indentUnit = DSL_INDENT,
                                            )
                                        } else {
                                            CodeEditing.indent(
                                                text = current.text,
                                                selectionStart = current.selection.start,
                                                selectionEnd = current.selection.end,
                                                indentUnit = DSL_INDENT,
                                            )
                                        }
                                        if (edit != null) applyEdit(text = edit.text, cursor = edit.cursor)
                                        true
                                    }

                                    else -> false
                                }
                            },
                        textStyle = WorkbenchType.mono.copy(color = TextPrimary),
                        cursorBrush = SolidColor(value = PrimaryBlue),
                    )
                }
            }

            // ── Placeholder (when editor is empty) ─────────────────────
            if (field.text.isEmpty()) {
                Text(
                    text = """
                        # Write your rules here…
                        rule "example" {
                            when field > value
                            then action "result"
                        }
                    """.trimIndent(),
                    modifier = Modifier.padding(
                        start = lineNumberWidthDp + ControlDimens.BORDER + editorPaddingDp,
                        top = editorPaddingDp,
                    ),
                    style = WorkbenchType.mono.copy(color = TextMuted),
                )
            }

            // ── Autocomplete popup overlay ─────────────────────────────
            if (showAutoComplete && filteredSuggestions.isNotEmpty()) {
                val density = LocalDensity.current
                val xPos = with(receiver = density) {
                    lineNumberWidthDp + ControlDimens.BORDER + editorPaddingDp + cursorRect.left.toDp()
                }
                val yPos = with(receiver = density) {
                    editorPaddingDp + (cursorRect.bottom - editorScrollState.value).toDp()
                }
                AutoCompleteDropdown(
                    modifier = Modifier.offset(x = xPos, y = yPos),
                    suggestions = filteredSuggestions,
                    selectedIndex = autoCompleteIndex,
                    onSelect = { item -> acceptSuggestion(item = item) },
                )
            }
        }

        ResizeGrip(
            name = CODE_GRIP_NAME,
            tooltip = CODE_GRIP_TOOLTIP,
            growsDownward = true,
            onResize = { delta ->
                editorHeight = (editorHeight + delta).coerceIn(CanvasDimens.CODE_SOURCE_MIN_HEIGHT, windowHeight)
            },
            onDraggingChange = {},
            onReset = { editorHeight = defaultEditorHeight },
        )
    } // end CODE view
}

/**
 * How typed text is reshaped before it reaches the field.
 *
 * A space-based shortcut can also arrive as text input, which the key handler never sees: that one space is
 * dropped. A `}` typed on an otherwise blank line is dedented to its block.
 */
private fun ruleInputTransformation(state: RuleEditorState): InputTransformation {
    return InputTransformation {
        val typed = asCharSequence().toString()
        val stray = state.swallowShortcutSpace.value && CodeEditing.isStraySpaceInsertion(
            current = originalText.toString(),
            caret = originalSelection.start,
            candidate = typed,
        )
        state.swallowShortcutSpace.value = false
        if (stray) {
            revertAllChanges()
            return@InputTransformation
        }
        val cursor = selection.start
        val isNewChar = typed.length == originalText.length + 1
        if (isNewChar && cursor > 0 && typed[cursor - 1] == '}') {
            val (dedented, removed) = autoClosingBraceDedent(text = typed, bracePos = cursor - 1)
            if (removed > 0) {
                replace(start = 0, end = length, text = dedented)
                selection = TextRange(index = (cursor - removed).coerceAtLeast(minimumValue = 0))
            }
        }
    }
}

/** What the find field says: where the selected match stands, how many there are, or that there is none. */
private fun findResult(starts: List<Int>, query: String, selection: TextRange): String? {
    if (query.isEmpty()) return null
    if (starts.isEmpty()) return "No match"
    val current = starts.indexOf(element = selection.start).takeIf { selection.length == query.length }
    return if (current != null && current >= 0) "${current + 1} of ${starts.size}" else "${starts.size} matches"
}

private const val FALLBACK_FILE_NAME = "Rule file"
private const val CODE_GRIP_NAME = "Resize code editor"
private const val CODE_GRIP_TOOLTIP = "Drag or press Up / Down to resize · double-click or Enter to reset"

/** Each line's number right-aligned on its first row, placed by the text's own baseline so it never drifts. */
private fun DrawScope.drawLineNumbers(
    layout: TextLayoutResult,
    numbers: List<TextLayoutResult>,
    lineStarts: List<Int>,
    currentLine: Int,
    scroll: Int,
    top: Float,
    right: Float,
) {
    lineNumberOffsets(layout = layout, numbers = numbers, lineStarts = lineStarts, top = top - scroll, right = right)
        .forEachIndexed { line, offset ->
            drawText(
                textLayoutResult = numbers[line],
                color = if (line == currentLine) PrimaryBlue.copy(alpha = 0.7f) else TextMuted,
                topLeft = offset,
            )
        }
}

/** Where each number is drawn: its baseline on its line's first-row baseline. Lines past the text are left out. */
internal fun lineNumberOffsets(
    layout: TextLayoutResult,
    numbers: List<TextLayoutResult>,
    lineStarts: List<Int>,
    top: Float,
    right: Float,
): List<Offset> {
    val length = layout.layoutInput.text.length
    return lineStarts.takeWhile { start -> start <= length }.mapIndexed { line, start ->
        val baseline = layout.getLineBaseline(lineIndex = layout.getLineForOffset(offset = start))
        Offset(x = right - numbers[line].size.width, y = top + baseline - numbers[line].firstBaseline)
    }
}
