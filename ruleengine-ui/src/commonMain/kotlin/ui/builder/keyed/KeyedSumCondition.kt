package ui.builder.keyed

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Divider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import ui.AccentCyan
import ui.AccentRed
import ui.AccentRedSoft
import ui.Bg
import ui.BgSurface
import ui.BorderColor
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.TextOnPrimary
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.BuilderToRuleDsl
import ui.builder.OperandText
import ui.builder.OperatorOptions
import ui.builder.components.dropdown.DropdownSelector
import ui.builder.components.row.groupRail
import ui.builder.inspector.InspectorField
import ui.builder.model.BuilderOperand
import ui.builder.model.filters
import ui.builder.model.keyed.KeyedSource
import ui.builder.model.keyed.KeyedSumView
import ui.builder.model.mutable.MutableBuilderComparison
import ui.builder.model.selection.SelectionStep
import ui.components.ButtonLabel
import ui.components.StatusBadge
import ui.components.TinyButton
import ui.components.WithTooltip
import ui.components.WorkbenchButton
import ui.components.header.model.BadgeTone
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.components.input.CommitTextField
import ui.components.style.focusRing
import ui.theme.LocalWindowSize
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.LongExpressionDimens
import ui.theme.dimens.ResponsiveDimens

/**
 * C-21 summary on the row: the decision with each keyed sum folded to its key and count. On the Board, which
 * has no room for the sources, a `small` line under it says what was folded.
 */
@Suppress("FunctionNaming")
@Composable
internal fun KeyedSumSummary(comparison: MutableBuilderComparison, views: List<KeyedSumView>, withMeta: Boolean) {
    val bare = BuilderToRuleDsl.isBarePredicate(comparison = comparison)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = KeyedSumText.summary(
                left = comparison.left,
                operator = comparison.operator,
                right = if (bare) null else comparison.right,
                views = views,
            ),
            style = WorkbenchType.body.merge(other = WorkbenchType.strong),
            color = TextPrimary,
        )
        if (comparison.ignoreCase) {
            StatusBadge(label = "ignoreCase", tone = BadgeTone.INFO)
        }
    }
    if (withMeta) {
        val meta = views.joinToString(separator = " · ") { view ->
            val parts = listOf("sumByKey", KeyedSumText.sourceCount(view = view), view.key) +
                KeyedSumText.differenceTags(view = view).map { tag -> tag.lowercase() }
            parts.joinToString(separator = " · ")
        }
        Text(text = meta, style = WorkbenchType.small, color = TextSecondary)
    }
}

/**
 * C-21 under the row in the outline: the parts outside the sums (a ratio's numerator), then each sum as a group —
 * function, key, shared prefix, the source grid and the shared steps.
 *
 * The one editor of the selection opens where it belongs: under the selected source's grid when a source is
 * selected, else right under the heading (the comparison, or whatever part the trail points at).
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun KeyedSumBody(
    comparison: MutableBuilderComparison,
    views: List<KeyedSumView>,
    selectedSteps: List<SelectionStep>?,
    onSelect: (List<SelectionStep>) -> Unit,
    edits: SourceEdits,
    editor: @Composable () -> Unit,
) {
    val selectedSource = selectedSteps?.let { steps -> ExpressionShapes.selectedSource(views = views, steps = steps) }
    val editorAtHeading = selectedSteps != null && selectedSource == null
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = LongExpressionDimens.COMPLEX_RULE_MARGIN_V),
        verticalArrangement = Arrangement.spacedBy(space = columnGap()),
    ) {
        if (editorAtHeading && selectedSteps.isEmpty()) editor()
        OtherParts(comparison = comparison, views = views, selectedSteps = selectedSteps, onSelect = onSelect)
        if (editorAtHeading && selectedSteps.isNotEmpty()) editor()
        views.forEach { view ->
            val side = if (view.location.first() == SelectionStep.Left) comparison.left else comparison.right
            KeyedSumGroup(
                view = view,
                side = side,
                selected = selectedSource?.takeIf { source -> source.view == view }?.source,
                onSelect = onSelect,
                edits = edits,
                detail = if (selectedSource?.view == view) editor else null,
            )
        }
    }
}

/** The C-16 comparison editor of a keyed-sum row: "Compare" and the limit, when the limit is a written value. */
@Suppress("FunctionNaming")
@Composable
internal fun KeyedComparisonEditor(
    comparison: MutableBuilderComparison,
    views: List<KeyedSumView>,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val keyedOnLeft = views.any { view -> view.location.first() == SelectionStep.Left }
    val limit = (if (keyedOnLeft) comparison.right else comparison.left) as? BuilderOperand.Literal
    val ratio = views.any { view ->
        KeyedSumText.isDivisor(side = if (keyedOnLeft) comparison.left else comparison.right, view = view)
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        itemVerticalAlignment = Alignment.Top,
    ) {
        InspectorField(label = "Compare", modifier = Modifier) {
            DropdownSelector(
                selected = comparison.operator,
                options = OperatorOptions.COMPARISON_NUMERIC,
                label = "Compare",
                onSelected = { operator ->
                    comparison.operator = operator
                    onEdited()
                },
            )
        }
        if (limit != null) {
            val label = if (ratio) "Ratio · 0.50 means 50%" else "Limit"
            InspectorField(label = label, modifier = Modifier.widthIn(min = LongExpressionDimens.DETAIL_LABEL_MIN)) {
                CommitTextField(
                    value = limit.text,
                    placeholder = label,
                    onCommit = { text ->
                        if (!OperandText.readsAsNumber(text = text)) {
                            onMessage("Enter a number for the limit, like 0.5.")
                        } else {
                            val written = limit.copy(text = text.trim())
                            if (keyedOnLeft) comparison.right = written else comparison.left = written
                            onEdited()
                        }
                    },
                )
            }
        }
    }
}

/** Each part of the sums' side that is not a sum — a ratio's numerator — as a button that opens it. */
@Suppress("FunctionNaming")
@Composable
private fun OtherParts(
    comparison: MutableBuilderComparison,
    views: List<KeyedSumView>,
    selectedSteps: List<SelectionStep>?,
    onSelect: (List<SelectionStep>) -> Unit,
) {
    val sideStep = views.first().location.first()
    val side = if (sideStep == SelectionStep.Left) comparison.left else comparison.right
    val calc = side as? BuilderOperand.Calc ?: return
    calc.terms.forEachIndexed { index, term ->
        val location = listOf(sideStep, SelectionStep.Term(index = index))
        if (views.any { view -> view.location.take(n = location.size) == location }) return@forEachIndexed
        val label = OperandText.toLabel(operand = term.operand)
        WorkbenchButton(
            onClick = { onSelect(location) },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Edit $label" },
            restColor = TextPrimary,
            on = selectedSteps?.take(n = location.size) == location,
            alignment = Alignment.Start,
        ) { color ->
            Text(text = label, style = WorkbenchType.mono, color = color)
        }
    }
}

/** C-21 group: the sum on a C-14 rail — its header, shared prefix, sources and shared steps. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun KeyedSumGroup(
    view: KeyedSumView,
    side: BuilderOperand,
    selected: KeyedSource?,
    onSelect: (List<SelectionStep>) -> Unit,
    edits: SourceEdits,
    detail: (@Composable () -> Unit)?,
) {
    var adding by remember { mutableStateOf(value = false) }
    val undoFocus = remember { FocusRequester() }
    var focusUndo by remember { mutableStateOf(value = false) }
    val removed = edits.lastRemoved(view = view)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = LongExpressionDimens.LONG_GROUP_MARGIN_V)
            .groupRail()
            .padding(vertical = LongExpressionDimens.COMPLEX_GROUP_PADDING_V),
        verticalArrangement = Arrangement.spacedBy(space = columnGap()),
    ) {
        GroupHeader(view = view, side = side)
        if (view.prefix.isNotEmpty()) {
            LabelledCode(
                label = "Shared prefix",
                code = OperandText.pathToDsl(path = view.prefix.map { part -> part.step }) + ".",
            )
        }
        SourcesTitle(title = "Sources", count = view.sources.size, addLabel = "Add source", onAdd = { adding = true })
        removed?.let { record ->
            UndoRow(name = record.name, focus = undoFocus, onUndo = { edits.undo(view = view, record = record) })
        }
        SourceGrid(
            view = view,
            selected = selected,
            onSelect = onSelect,
            onRemove = { source -> if (edits.remove(view = view, source = source)) focusUndo = true },
        )
        SourceEdits.removalRefusal(view = view)?.let { reason ->
            Text(text = reason, style = WorkbenchType.small, color = TextSecondary)
        }
        KeyedSumText.doubleCountWarning(view = view)?.let { warning ->
            Text(text = warning, style = WorkbenchType.small, color = AccentRed)
        }
        detail?.let { editor -> SourceDetail(selected = selected?.identity, editor = editor) }
        SharedSteps(view = view)
    }
    // The × just clicked is gone with its source: focus goes on to the way back.
    LaunchedEffect(focusUndo, removed) {
        if (focusUndo && removed != null) {
            val _ = runCatching { undoFocus.requestFocus() }
            focusUndo = false
        }
    }
    if (adding) {
        AddSourceDialog(
            view = view,
            fields = remember(view) { edits.fieldsFor(view = view) },
            onAdd = { fields ->
                adding = false
                edits.add(view = view, fields = fields)
            },
            onDismiss = { adding = false },
        )
    }
}

/** `.sourcesTitle`: [title], the [count], and the primary "+ [addLabel]" at the end. */
@Suppress("FunctionNaming")
@Composable
internal fun SourcesTitle(title: String, count: Int, addLabel: String, onAdd: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        Text(text = title, style = WorkbenchType.body.merge(other = WorkbenchType.strong), color = TextPrimary)
        StatusBadge(label = "$count", tone = BadgeTone.NEUTRAL)
        Spacer(modifier = Modifier.weight(weight = 1f))
        WorkbenchButton(
            onClick = onAdd,
            modifier = Modifier,
            restColor = TextOnPrimary,
            primary = true,
            ringColor = TextOnPrimary,
            paddingH = LongExpressionDimens.ADD_SOURCE_PADDING_H,
            paddingV = LongExpressionDimens.ADD_SOURCE_PADDING_V,
        ) { color ->
            WorkbenchIcon(icon = WorkbenchIcons.Plus, contentDescription = null, tint = color)
            ButtonLabel(text = addLabel, color = color)
        }
    }
}

/**
 * `.restoreSource`: what was just removed, and the way to put it back. Removing moves focus to Undo, whose name
 * says what it undoes; the live region is for other platforms, as Compose Desktop 1.12 ignores live regions.
 */
@Suppress("FunctionNaming")
@Composable
private fun UndoRow(name: String, focus: FocusRequester, onUndo: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape = RoundedCornerShape(size = LongExpressionDimens.RESTORE_RADIUS))
            .background(color = PrimaryGlow)
            .padding(
                horizontal = LongExpressionDimens.RESTORE_PADDING_H,
                vertical = LongExpressionDimens.RESTORE_PADDING_V,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        Text(
            text = buildAnnotatedString {
                append("Removed ")
                withStyle(style = WorkbenchType.strong.toSpanStyle()) { append(name) }
                append(" from this sum")
            },
            style = WorkbenchType.small,
            color = TextPrimary,
            modifier = Modifier.weight(weight = 1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        TinyButton(
            text = "Undo",
            onClick = onUndo,
            modifier = Modifier
                .focusRequester(focusRequester = focus)
                .semantics { contentDescription = "Undo removing $name" },
        )
    }
}

/** The editor of the [selected] source, scrolled into view when another one is picked (`.pathDetail`). */
@Suppress("FunctionNaming")
@Composable
internal fun SourceDetail(selected: Any?, editor: @Composable () -> Unit) {
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(key1 = selected) {
        requester.bringIntoView()
    }
    Box(
        modifier = Modifier
            .bringIntoViewRequester(bringIntoViewRequester = requester)
            .padding(vertical = LongExpressionDimens.DETAIL_SCROLL_MARGIN),
    ) {
        editor()
    }
}

@Suppress("FunctionNaming")
@Composable
private fun GroupHeader(view: KeyedSumView, side: BuilderOperand) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (KeyedSumText.isDivisor(side = side, view = view)) {
            StatusBadge(label = "÷", tone = BadgeTone.NEUTRAL)
        }
        Text(
            text = KeyedSumText.functionName(side = side, view = view),
            style = WorkbenchType.mono.merge(other = WorkbenchType.strong),
            color = PrimaryBlue,
        )
        StatusBadge(label = "key · ${view.key}", tone = BadgeTone.NEUTRAL)
        KeyedSumText.differenceTags(view = view).forEach { tag ->
            StatusBadge(label = tag, tone = BadgeTone.WARNING)
        }
    }
}

/** The sources as `.pathChoices`. */
@Suppress("FunctionNaming")
@Composable
private fun SourceGrid(
    view: KeyedSumView,
    selected: KeyedSource?,
    onSelect: (List<SelectionStep>) -> Unit,
    onRemove: (KeyedSource) -> Unit,
) {
    val refusal = SourceEdits.removalRefusal(view = view)
    ChoiceGrid(count = view.sources.size) { index, width ->
        val source = view.sources[index]
        SourceItem(
            number = index + 1,
            source = source,
            selected = source == selected,
            width = width,
            onClick = { onSelect(view.location + SelectionStep.Argument(index = source.argument)) },
            removal = refusal,
            onRemove = { onRemove(source) },
        )
    }
}

/** `.pathChoices`: [count] items in as many columns of at least `CHOICES_MIN_WIDTH` as fit, sharing the width. */
@Suppress("FunctionNaming")
@Composable
internal fun ChoiceGrid(count: Int, item: @Composable (index: Int, width: Dp) -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val gap = LongExpressionDimens.CHOICES_GAP
        val columns = ((maxWidth + gap) / (LongExpressionDimens.CHOICES_MIN_WIDTH + gap)).toInt().coerceAtLeast(1)
        val itemWidth = (maxWidth - gap * (columns - 1)) / columns
        Column(verticalArrangement = Arrangement.spacedBy(space = gap)) {
            List(size = count) { index -> index }.chunked(size = columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(space = gap)) {
                    row.forEach { index -> item(index, itemWidth) }
                }
            }
        }
    }
}

/**
 * `.sourceItem`: its `.pathChoice` — number, the source's own name, what it writes differently — and its ×,
 * disabled with [removal] as the reason when the sum cannot lose a source.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun SourceItem(
    number: Int,
    source: KeyedSource,
    selected: Boolean,
    width: Dp,
    onClick: () -> Unit,
    removal: String?,
    onRemove: () -> Unit,
) {
    val shape = RoundedCornerShape(size = LongExpressionDimens.SOURCE_ITEM_RADIUS)
    val name = KeyedSumText.ownName(source = source)
    val difference = KeyedSumText.difference(source = source)
    val padding = if (ResponsiveDimens.isShort(window = LocalWindowSize.current)) {
        LongExpressionDimens.CHOICE_PADDING_SHORT
    } else {
        LongExpressionDimens.CHOICE_PADDING
    }
    Row(
        modifier = Modifier
            .width(width = width)
            .height(intrinsicSize = IntrinsicSize.Min)
            .clip(shape = shape)
            .background(color = BgSurface)
            .border(
                width = if (selected) LongExpressionDimens.CHOICE_SELECTED_RING else ControlDimens.BORDER,
                color = if (selected) PrimaryBlue else BorderColor,
                shape = shape,
            ),
    ) {
        WorkbenchButton(
            onClick = onClick,
            modifier = Modifier.weight(weight = 1f).semantics {
                contentDescription = "Edit source $number · $name" + difference?.let { text -> " · $text" }.orEmpty()
                this.selected = selected
            },
            restColor = AccentCyan,
            bordered = false,
            paddingH = padding,
            paddingV = padding,
            alignment = Alignment.Start,
        ) { color ->
            Text(text = "$number", style = WorkbenchType.num, color = TextSecondary)
            Column {
                Text(text = name, style = WorkbenchType.pathChoice, color = color)
                difference?.let { text ->
                    Text(
                        text = text,
                        style = WorkbenchType.pathChoiceMeta,
                        color = TextSecondary,
                        modifier = Modifier.padding(top = LongExpressionDimens.CHOICE_META_TOP),
                    )
                }
            }
        }
        Divider(color = BorderColor, modifier = Modifier.width(width = ControlDimens.BORDER).fillMaxHeight())
        RemoveSourceButton(label = "Remove $name from sum", refusal = removal, onRemove = onRemove)
    }
}

/** `.removeSource`: named [label] after what it removes, red on hover; disabled with its reason in the tooltip. */
@Suppress("FunctionNaming")
@Composable
internal fun RemoveSourceButton(label: String, refusal: String?, onRemove: () -> Unit) {
    val enabled = refusal == null
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val active = enabled && hovered
    val shape = RoundedCornerShape(
        topEnd = LongExpressionDimens.REMOVE_SOURCE_RADIUS,
        bottomEnd = LongExpressionDimens.REMOVE_SOURCE_RADIUS,
    )
    WithTooltip(text = refusal?.let { reason -> "$label. $reason" } ?: label, modifier = Modifier.fillMaxHeight()) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .alpha(alpha = if (enabled) 1f else ControlDimens.DISABLED_ALPHA)
                .clip(shape = shape)
                .background(color = if (active) AccentRedSoft else Color.Transparent)
                .focusRing(shape = shape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onRemove,
                )
                .semantics { contentDescription = label }
                .padding(
                    horizontal = LongExpressionDimens.REMOVE_SOURCE_PADDING_H,
                    vertical = LongExpressionDimens.REMOVE_SOURCE_PADDING_V,
                ),
            contentAlignment = Alignment.Center,
        ) {
            WorkbenchIcon(
                icon = WorkbenchIcons.Close,
                contentDescription = null,
                size = LongExpressionDimens.REMOVE_SOURCE_ICON,
                tint = if (active) AccentRed else TextSecondary,
            )
        }
    }
}

/** `.pathSteps`: what every source does after its own name — the collection, the filter, the leaf it reads. */
@Suppress("FunctionNaming")
@Composable
private fun SharedSteps(view: KeyedSumView) {
    val shape = RoundedCornerShape(size = LongExpressionDimens.STEPS_RADIUS)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape = shape)
            .background(color = Bg)
            .padding(all = LongExpressionDimens.STEPS_PADDING),
        verticalArrangement = Arrangement.spacedBy(space = LongExpressionDimens.STEPS_GAP),
    ) {
        if (view.optional) {
            LabelledCode(label = "Missing", code = "optional · a missing source counts as empty")
        }
        val leaf = view.suffix.lastOrNull()
        if (leaf == null) {
            LabelledCode(label = "Read", code = "each source reads its own path")
            return@Column
        }
        view.suffix.dropLast(n = 1).forEach { part -> LabelledCode(label = "Collection", code = ".${part.step.name}") }
        // The shared filter stays visible when some sources write their own: those are named, their text is on them.
        val own = view.sources.withIndex()
            .filter { (_, source) ->
                view.suffix.any { part -> source.field.path[part.index].filters != part.step.filters }
            }
            .map { (index, _) -> index + 1 }
        val except = when (own.size) {
            0 -> ""
            1 -> " · except source ${own.single()}"
            else -> " · except sources ${own.joinToString(separator = ", ")}"
        }
        LabelledCode(label = "Filter", code = KeyedSumText.sharedFilterText(view = view) + except)
        LabelledCode(label = "Read", code = ".${leaf.step.name}")
    }
}

@Suppress("FunctionNaming")
@Composable
internal fun LabelledCode(label: String, code: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(space = LongExpressionDimens.STEPS_GAP)) {
        Text(
            text = label,
            style = WorkbenchType.small,
            color = TextSecondary,
            modifier = Modifier.width(width = LongExpressionDimens.STEPS_LABEL_WIDTH),
        )
        Text(text = code, style = WorkbenchType.codeSmall, color = TextPrimary, modifier = Modifier.weight(weight = 1f))
    }
}

/** `.monthly .col { gap }`, tighter at window heights ≤ 800. */
@Composable
internal fun columnGap(): Dp {
    return if (ResponsiveDimens.isShort(window = LocalWindowSize.current)) {
        LongExpressionDimens.SHORT_COL_GAP
    } else {
        LongExpressionDimens.LONG_COL_GAP
    }
}
