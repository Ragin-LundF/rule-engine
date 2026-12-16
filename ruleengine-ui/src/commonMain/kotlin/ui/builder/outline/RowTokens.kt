package ui.builder.outline

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import ui.AccentCyan
import ui.AccentGreen
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.BuilderToRuleDsl
import ui.builder.OperandText
import ui.builder.RowForm
import ui.builder.code.LocalCodeSupport
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathStep
import ui.builder.model.LiteralKind
import ui.builder.model.filters
import ui.builder.model.join
import ui.builder.model.mutable.MutableBuilderComparison
import ui.builder.model.mutable.MutableBuilderCondition
import ui.builder.model.namesAField
import ui.builder.model.orEmpty
import ui.builder.model.selection.SelectionStep
import ui.builder.model.slice
import ui.builder.model.sort
import ui.components.StatusBadge
import ui.components.header.model.BadgeTone
import ui.components.style.focusRing
import ui.components.text.SeparatorWrappedText
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens

/** Marks text the Builder keeps as written and cannot edit. */
internal const val CODE_ONLY_FLAG = "code only"

/**
 * A condition row rendered as one line of clickable tokens.
 *
 * The row carries no controls. Every part of it is a target that selects — and the Inspector is what
 * edits — so a row is exactly as tall as its text however deep the expression inside it goes. The old
 * rows held eight controls of equal visual weight (`⠿ NOT field ▾ operator ▾ value ☐ ignoreCase ƒ ×`),
 * which is what made the three parts carrying the meaning indistinguishable from the five that did not.
 *
 * Clicking a sub-expression selects *that* sub-expression, not just the row: the aggregate inside
 * `abs(sum(a) - sum(b))` is one click away, and the Inspector opens on it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming")
@Composable
internal fun ConditionTokens(
    condition: MutableBuilderCondition,
    onSelect: (List<SelectionStep>) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = CanvasDimens.ROW_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Token(
            text = condition.field.ifBlank { "…" },
            color = AccentCyan,
            selected = false,
            onClick = { onSelect(emptyList()) },
        )
        Token(
            text = condition.operator,
            color = TextSecondary,
            selected = false,
            onClick = { onSelect(emptyList()) },
            style = WorkbenchType.tokenMuted,
        )
        if (condition.valueKind == LiteralKind.RAW) {
            CodeOnlyChip(
                text = conditionValueText(condition = condition),
                reason = RowForm.CODE_ONLY_LIST_REASON,
                selected = false,
                onClick = { onSelect(emptyList()) },
            )
        } else {
            Token(
                text = conditionValueText(condition = condition),
                color = valueColour(condition = condition),
                selected = false,
                onClick = { onSelect(emptyList()) },
            )
        }
        if (condition.ignoreCase) {
            StatusBadge(label = "ignoreCase", tone = BadgeTone.INFO)
        }
    }
}

/**
 * A comparison row: the two operands around the operator, each drillable. A bare predicate
 * (`every(orders[paid == true])`) shows only its call, as the author wrote it and as the file will say.
 */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming")
@Composable
internal fun ComparisonTokens(
    comparison: MutableBuilderComparison,
    selectedSteps: List<SelectionStep>?,
    onSelect: (List<SelectionStep>) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = CanvasDimens.ROW_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        OperandTokens(
            operand = comparison.left,
            steps = listOf(SelectionStep.Left),
            selectedSteps = selectedSteps,
            onSelect = onSelect,
        )
        if (BuilderToRuleDsl.isBarePredicate(comparison = comparison)) {
            return@FlowRow
        }
        Token(
            text = comparison.operator,
            color = TextSecondary,
            selected = false,
            onClick = { onSelect(emptyList()) },
            style = WorkbenchType.tokenMuted,
        )
        OperandTokens(
            operand = comparison.right,
            steps = listOf(SelectionStep.Right),
            selectedSteps = selectedSteps,
            onSelect = onSelect,
        )
        if (comparison.ignoreCase) {
            StatusBadge(label = "ignoreCase", tone = BadgeTone.INFO)
        }
    }
}

/**
 * One operand, as tokens, with each level addressable.
 *
 * Renders the DSL the operand generates rather than a summary, so the row stays learnable: what is on
 * screen is what the file will say.
 */
@Suppress("FunctionNaming")
@Composable
internal fun OperandTokens(
    operand: BuilderOperand,
    steps: List<SelectionStep>,
    selectedSteps: List<SelectionStep>?,
    onSelect: (List<SelectionStep>) -> Unit,
) {
    val isSelected = selectedSteps.marks(steps = steps)
    when (operand) {
        is BuilderOperand.FieldRef -> PathTokens(
            path = operand.path,
            steps = steps,
            selectedSteps = selectedSteps,
            onSelect = onSelect,
        )

        is BuilderOperand.Literal -> Token(
            text = OperandText.toDsl(operand = operand).ifBlank { "…" },
            color = AccentGreen,
            selected = isSelected,
            onClick = { onSelect(steps) },
        )

        is BuilderOperand.ListLiteral -> Token(
            text = OperandText.toDsl(operand = operand),
            color = AccentGreen,
            selected = isSelected,
            onClick = { onSelect(steps) },
        )

        is BuilderOperand.Aggregate -> {
            Token(
                text = "${operand.function}(",
                color = PrimaryBlue,
                selected = isSelected,
                onClick = { onSelect(steps) },
            )
            PathTokens(
                path = operand.path,
                steps = steps,
                selectedSteps = selectedSteps,
                onSelect = onSelect,
            )
            Punctuation(text = ")")
        }

        is BuilderOperand.Call -> CallTokens(
            call = operand,
            steps = steps,
            selected = isSelected,
            selectedSteps = selectedSteps,
            onSelect = onSelect,
        )

        is BuilderOperand.Calc -> CalcTokens(
            calc = operand,
            steps = steps,
            selectedSteps = selectedSteps,
            onSelect = onSelect,
        )

        // One target for the whole text: nothing inside it can be selected, only the part itself.
        is BuilderOperand.Raw -> CodeOnlyChip(
            text = operand.dsl,
            reason = operand.reason,
            selected = isSelected,
            onClick = { onSelect(steps) },
        )
    }
}

/**
 * C-17: text the Builder keeps as written, coloured as code and tagged "Code only". Selecting it opens the
 * editor under the row, where the text is edited as code; a screen reader hears why it is code only.
 */
@Suppress("FunctionNaming")
@Composable
private fun CodeOnlyChip(text: String, reason: String, selected: Boolean, onClick: () -> Unit) {
    Token(
        text = LocalCodeSupport.current.highlight(text),
        color = TextPrimary,
        selected = selected,
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = "$CODE_ONLY_FLAG: $reason" },
    )
    StatusBadge(label = "Code only", tone = BadgeTone.WARNING)
}

/**
 * A function call: its name, then its arguments, each of which is an operand in its own right.
 *
 * Split out of [OperandTokens] for length only — an argument recurses straight back into it, so a
 * call nested inside a call is drawn by the same two functions taking turns.
 */
@Suppress("FunctionNaming")
@Composable
private fun CallTokens(
    call: BuilderOperand.Call,
    steps: List<SelectionStep>,
    selected: Boolean,
    selectedSteps: List<SelectionStep>?,
    onSelect: (List<SelectionStep>) -> Unit,
) {
    Token(
        text = "${call.function}(",
        color = PrimaryBlue,
        selected = selected,
        onClick = { onSelect(steps) },
    )
    call.args.forEachIndexed { index, arg ->
        if (index > 0) {
            Punctuation(text = ",")
        }
        OperandTokens(
            operand = arg,
            steps = steps + SelectionStep.Argument(index = index),
            selectedSteps = selectedSteps,
            onSelect = onSelect,
        )
    }
    Punctuation(text = ")")
}

/**
 * A calculation: its terms with the arithmetic between them.
 *
 * The brackets are drawn from the model's own `parenthesized` flag rather than inferred from
 * precedence, because that flag is what the generator writes — so what is on screen is what the file
 * will say, including a redundant pair the author put there on purpose.
 */
@Suppress("FunctionNaming")
@Composable
private fun CalcTokens(
    calc: BuilderOperand.Calc,
    steps: List<SelectionStep>,
    selectedSteps: List<SelectionStep>?,
    onSelect: (List<SelectionStep>) -> Unit,
) {
    if (calc.parenthesized) {
        Punctuation(text = "(")
    }
    calc.terms.forEachIndexed { index, term ->
        if (index > 0) {
            Punctuation(text = term.operator)
        }
        OperandTokens(
            operand = term.operand,
            steps = steps + SelectionStep.Term(index = index),
            selectedSteps = selectedSteps,
            onSelect = onSelect,
        )
    }
    if (calc.parenthesized) {
        Punctuation(text = ")")
    }
}

/**
 * A path, one token per segment, with what each segment carries shown beside it.
 *
 * The badges and filters are the point: a silent filter, or a silent truncation that decides which elements the
 * filter then sees, is exactly what a reader must not have to open anything to discover. A filter is shown as
 * the text writes it, so a filter changed in Code never looks like the one before.
 */
@Suppress("FunctionNaming")
@Composable
private fun PathTokens(
    path: List<BuilderPathStep>,
    steps: List<SelectionStep>,
    selectedSteps: List<SelectionStep>?,
    onSelect: (List<SelectionStep>) -> Unit,
) {
    path.forEachIndexed { depth, segment ->
        if (depth > 0) {
            Punctuation(text = ".")
        }
        val segmentSteps = steps + SelectionStep.Segment(index = depth)
        Token(
            text = segment.join?.let { join -> OperandText.joinLabel(join = join) } ?: segment.name.ifBlank { "…" },
            color = if (segment.name.startsWith(prefix = "$")) PrimaryBlue else AccentCyan,
            selected = selectedSteps.marks(steps = segmentSteps),
            onClick = { onSelect(segmentSteps) },
        )
        if (segment.orEmpty) {
            StatusBadge(tone = BadgeTone.INFO, label = "or empty")
        }
        segment.sort?.let { ordering ->
            StatusBadge(
                tone = BadgeTone.INFO,
                label = "↕${ordering.member ?: "values"}${if (ordering.descending) "↓" else "↑"}",
            )
        }
        segment.slice?.let { bound ->
            StatusBadge(tone = BadgeTone.INFO, label = "${if (bound.fromEnd) "last" else "first"} ${bound.count}")
        }
        segment.filters.forEachIndexed { index, filter ->
            if (!filter.namesAField) return@forEachIndexed
            val filterSteps = segmentSteps + SelectionStep.Filter(index = index)
            Token(
                text = "[${OperandText.filterToDsl(filter = filter)}]",
                color = TextPrimary,
                selected = selectedSteps.marks(steps = filterSteps),
                onClick = { onSelect(filterSteps) },
            )
        }
    }
}

/**
 * A clickable token. Hover and a selected *part* are shown on the token, so the target is obvious; a selected *row*
 * is shown by the row's own background (C-13 `.selected`), never by one of its tokens.
 */
@Suppress("FunctionNaming")
@Composable
private fun Token(
    text: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    style: TextStyle = WorkbenchType.token,
) {
    Token(text = AnnotatedString(text = text), color = color, selected = selected, onClick = onClick, style = style)
}

/** [Token] for text carrying its own colours; [color] colours the rest. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun Token(
    text: AnnotatedString,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    style: TextStyle = WorkbenchType.token,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    SeparatorWrappedText(
        text = text,
        style = style,
        color = if (hovered) PrimaryBlue else color,
        modifier = modifier
            .clip(shape = shape)
            .background(color = if (selected || hovered) PrimaryGlow else Color.Transparent)
            .focusRing(shape = shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = CanvasDimens.ROW_TOKEN_PADDING_H, vertical = CanvasDimens.ROW_BUTTON_PADDING_V),
    )
}

/** The opened part marks every token inside it: a token at [steps] is marked when it is that part or lies within it. */
private fun List<SelectionStep>?.marks(steps: List<SelectionStep>): Boolean {
    return !isNullOrEmpty() && steps.size >= size && steps.subList(fromIndex = 0, toIndex = size) == this
}

/** Structural punctuation — not a target, because there is nothing behind it to edit. */
@Suppress("FunctionNaming")
@Composable
private fun Punctuation(text: String) {
    Text(text = text, style = WorkbenchType.tokenMuted, color = TextSecondary)
}

/** The value side of a simple condition, rendered the way the DSL will write it. */
internal fun conditionValueText(condition: MutableBuilderCondition): String {
    if (condition.listItems.isEmpty() && condition.value.isBlank() && condition.valueTo.isBlank()) {
        return "…"
    }
    return OperandText.conditionValueToDsl(condition = condition.toImmutable())
}

/** A value reads as data in one colour (`.value`); a part kept as written reads as code. */
internal fun valueColour(condition: MutableBuilderCondition): Color {
    return if (condition.valueKind == LiteralKind.RAW) TextPrimary else AccentGreen
}

/**
 * C-15: a statement as one token button — its first word (the action, `set`, `add`, `extract`) as written, the rest
 * as a value — and the "Code only" tag when part of it is kept as written.
 */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming")
@Composable
internal fun StatementTokens(text: String, codeOnly: Boolean, onClick: () -> Unit) {
    val head = text.substringBefore(delimiter = " ")
    val tokens = buildAnnotatedString {
        append(text = head)
        withStyle(style = SpanStyle(color = AccentGreen)) { append(text = text.removePrefix(prefix = head)) }
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = CanvasDimens.ROW_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Token(text = tokens, color = TextPrimary, selected = false, onClick = onClick)
        if (codeOnly) {
            StatusBadge(label = "Code only", tone = BadgeTone.WARNING)
        }
    }
}
