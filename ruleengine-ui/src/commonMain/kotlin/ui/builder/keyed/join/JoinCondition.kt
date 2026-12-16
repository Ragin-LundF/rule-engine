package ui.builder.keyed.join

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Divider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import ui.AccentCyan
import ui.Bg
import ui.BgSurface
import ui.BorderColor
import ui.PrimaryBlue
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.OperandText
import ui.builder.components.dropdown.DropdownSelector
import ui.builder.components.row.groupRail
import ui.builder.keyed.ChoiceGrid
import ui.builder.keyed.LabelledCode
import ui.builder.keyed.RemoveSourceButton
import ui.builder.keyed.SourceDetail
import ui.builder.keyed.SourcesTitle
import ui.builder.keyed.columnGap
import ui.builder.model.keyed.join.JoinFilterPart
import ui.builder.model.keyed.join.JoinView
import ui.builder.model.pathOrNull
import ui.builder.model.selection.SelectionStep
import ui.components.StatusBadge
import ui.components.WorkbenchButton
import ui.components.header.model.BadgeTone
import ui.theme.LocalWindowSize
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.LongExpressionDimens
import ui.theme.dimens.ResponsiveDimens

/**
 * C-21 join variant under the row in the outline: each join as a group — `joinByKey`, its key, its named inputs
 * with their full paths, and the filter on its rows: what every use shares and what only the first adds.
 *
 * The one editor of the selection opens under the input grid when an input is selected, else right under the
 * row, as in the keyed-sum view.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun JoinBody(
    views: List<JoinView>,
    selectedSteps: List<SelectionStep>?,
    onSelect: (List<SelectionStep>) -> Unit,
    edits: JoinEdits,
    editor: @Composable () -> Unit,
) {
    val selected = selectedSteps?.let { steps ->
        views.firstNotNullOfOrNull { view ->
            JoinRewrites.selectedInput(view = view, steps = steps)?.let { index -> view to index }
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = LongExpressionDimens.COMPLEX_RULE_MARGIN_V),
        verticalArrangement = Arrangement.spacedBy(space = columnGap()),
    ) {
        if (selectedSteps != null && selected == null) editor()
        views.forEach { view ->
            JoinGroup(
                view = view,
                selected = selected?.takeIf { (selectedView, _) -> selectedView == view }?.second,
                onSelect = onSelect,
                edits = edits,
                detail = editor,
            )
        }
    }
}

/** C-21 join group on a C-14 rail: header, the named inputs, the selected input's editor, the steps. */
@Suppress("FunctionNaming")
@Composable
private fun JoinGroup(
    view: JoinView,
    selected: Int?,
    onSelect: (List<SelectionStep>) -> Unit,
    edits: JoinEdits,
    detail: @Composable () -> Unit,
) {
    val refusals = view.join.inputs.indices.map { index -> edits.removalRefusal(view = view, index = index) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = LongExpressionDimens.LONG_GROUP_MARGIN_V)
            .groupRail()
            .padding(vertical = LongExpressionDimens.COMPLEX_GROUP_PADDING_V),
        verticalArrangement = Arrangement.spacedBy(space = columnGap()),
    ) {
        JoinHeader(view = view, edits = edits)
        SourcesTitle(
            title = "Named inputs",
            count = view.join.inputs.size,
            addLabel = "Add input",
            onAdd = { edits.add(view = view) },
        )
        ChoiceGrid(count = view.join.inputs.size) { index, width ->
            InputItem(
                view = view,
                index = index,
                selected = index == selected,
                width = width,
                onClick = { onSelect(JoinRewrites.inputSteps(view = view, index = index)) },
                refusal = refusals[index],
                onRemove = { edits.remove(view = view, index = index) },
            )
        }
        // A disabled × says why on hover; the reason is also written out for keyboard and screen-reader users.
        refusals.filterNotNull().distinct().forEach { reason ->
            Text(text = reason, style = WorkbenchType.small, color = TextSecondary)
        }
        if (selected != null) {
            SourceDetail(selected = view.join.inputs[selected], editor = detail)
        }
        JoinSteps(view = view, edits = edits)
    }
}

/** `joinByKey`, the key as a select of the members every input's collection holds, and the counts. */
@Suppress("FunctionNaming")
@Composable
private fun JoinHeader(view: JoinView, edits: JoinEdits) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "joinByKey",
            style = WorkbenchType.mono.merge(other = WorkbenchType.strong),
            color = PrimaryBlue,
        )
        Text(text = "key", style = WorkbenchType.small, color = TextSecondary)
        DropdownSelector(
            selected = view.join.key,
            options = JoinRewrites.keyOptions(join = view.join, fields = edits.fieldsFor(view = view)),
            label = "Key of the join",
            onSelected = { key -> edits.setKey(view = view, key = key) },
            modifier = Modifier.width(width = LongExpressionDimens.DETAIL_LABEL_MIN),
        )
        StatusBadge(label = "${view.join.inputs.size} named inputs", tone = BadgeTone.NEUTRAL)
        if (view.occurrences.size > 1) {
            StatusBadge(label = "used ${view.occurrences.size} times", tone = BadgeTone.NEUTRAL)
        }
    }
}

/** `.sourceItem` of an input: number, alias and full path, and its ×, disabled with [refusal] as the reason. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun InputItem(
    view: JoinView,
    index: Int,
    selected: Boolean,
    width: Dp,
    onClick: () -> Unit,
    refusal: String?,
    onRemove: () -> Unit,
) {
    val input = view.join.inputs[index]
    val path = OperandText.toDsl(operand = input.source)
    val shape = RoundedCornerShape(size = LongExpressionDimens.SOURCE_ITEM_RADIUS)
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
                contentDescription = "Edit input ${index + 1} · ${input.alias} · $path"
                this.selected = selected
            },
            restColor = AccentCyan,
            bordered = false,
            paddingH = padding,
            paddingV = padding,
            alignment = Alignment.Start,
        ) { color ->
            Text(text = "${index + 1}", style = WorkbenchType.num, color = TextSecondary)
            Column {
                Text(text = input.alias, style = WorkbenchType.pathChoice, color = color)
                Text(
                    text = path,
                    style = WorkbenchType.pathChoiceMeta,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = LongExpressionDimens.CHOICE_META_TOP),
                )
            }
        }
        Divider(color = BorderColor, modifier = Modifier.width(width = ControlDimens.BORDER).fillMaxHeight())
        RemoveSourceButton(label = "Remove input ${input.alias}", refusal = refusal, onRemove = onRemove)
    }
}

/**
 * `.pathSteps`, join variant: the filter on the rows — with two or more uses, what all of them share and each part
 * only some write, labelled with those uses and each single comparison with its own operator — then the ordering
 * and slice of the rows and what the path reads after the join.
 */
@Suppress("FunctionNaming")
@Composable
private fun JoinSteps(view: JoinView, edits: JoinEdits) {
    val shape = RoundedCornerShape(size = LongExpressionDimens.STEPS_RADIUS)
    val operands = edits.operandsOf(view = view)
    val (shared, own) = JoinRewrites.splitParts(
        usesParts = operands.map { operand -> JoinRewrites.filterParts(operand = operand) },
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape = shape)
            .background(color = Bg)
            .padding(all = LongExpressionDimens.STEPS_PADDING),
        verticalArrangement = Arrangement.spacedBy(space = LongExpressionDimens.STEPS_GAP),
    ) {
        LabelledCode(label = if (operands.size < 2) "Filter" else "Every use", code = partsText(parts = shared))
        own.forEach { part ->
            val first = part.parts.first()
            OwnPart(
                label = JoinRewrites.usesLabel(view = view, uses = part.uses),
                part = first,
                operators = first.comparison?.let { comparison ->
                    JoinRewrites.operatorOptions(
                        operand = operands[part.uses.first()],
                        comparison = comparison,
                        fields = edits.fieldsFor(view = view),
                    )
                }.orEmpty(),
                onOperator = { operator -> edits.setOperator(view = view, part = part, operator = operator) },
            )
        }
        operands.mapNotNull { operand -> JoinRewrites.orderAndSlice(operand = operand) }.distinct().forEach { text ->
            LabelledCode(label = "Rows", code = text)
        }
        operands.mapNotNull { operand -> operand.pathOrNull?.getOrNull(index = 1)?.name }.distinct().forEach { name ->
            LabelledCode(label = "Read", code = ".$name")
        }
    }
}

/** An amber part only some uses write: who writes it, its text, and an operator select for a single comparison. */
@Suppress("FunctionNaming")
@Composable
private fun OwnPart(label: String, part: JoinFilterPart, operators: List<String>, onOperator: (String) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = LongExpressionDimens.STEPS_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        StatusBadge(label = label, tone = BadgeTone.WARNING)
        Text(text = part.text, style = WorkbenchType.codeSmall, color = TextPrimary)
        part.comparison?.let { comparison ->
            DropdownSelector(
                selected = comparison.operator,
                options = operators,
                label = "Operator of ${part.text}",
                onSelected = onOperator,
                modifier = Modifier.width(width = ControlDimens.TERM_OPERATOR_WIDTH),
            )
        }
    }
}

private fun partsText(parts: List<JoinFilterPart>): String {
    return parts.joinToString(separator = " and ") { part -> part.text }.ifEmpty { "no filter" }
}
