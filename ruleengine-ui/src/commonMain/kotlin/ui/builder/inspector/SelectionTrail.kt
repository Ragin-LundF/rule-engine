package ui.builder.inspector

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import ui.PrimaryBlue
import ui.TextSecondary
import ui.builder.OperandRules
import ui.builder.OperandText
import ui.builder.model.BuilderOperand
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.selection.SelectionStep
import ui.builder.selection.SelectionResolver
import ui.builder.selection.SelectionTarget
import ui.components.WorkbenchButton
import ui.components.text.SeparatorWrappedText
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens

/**
 * The trail from the row down to whatever is being edited, and a way back up each level.
 *
 * This is what makes depth navigable. The old builder expressed it by stacking a panel under the row
 * for every level, which pushed the row off screen and left no way to see where you were; a trail is
 * one line that says it and one click that leaves.
 *
 * Derived from the selection rather than remembered, so it cannot disagree with what the panel shows.
 */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming")
@Composable
internal fun SelectionTrail(
    anchorLabel: String,
    steps: List<SelectionStep>,
    labelAt: (Int) -> String,
    onNavigate: (List<SelectionStep>) -> Unit,
) {
    // One line of links, like the context bar's trail (C-10). The way out comes first and is named after where
    // it goes: "back" from four levels down in `abs(sum(a) - sum(b))` is ambiguous otherwise, and it stays in
    // the same place at every depth. The current level is the `on` link at the end.
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (steps.isNotEmpty()) {
            val back = if (steps.size == 1) anchorLabel else labelAt(steps.lastIndex - 1)
            TrailLink(text = "← back to $back", onClick = { onNavigate(steps.dropLast(n = 1)) })
            TrailSeparator(text = "·")
        }
        TrailLink(text = anchorLabel, onClick = { onNavigate(emptyList()) })
        steps.forEachIndexed { index, _ ->
            TrailSeparator(text = "›")
            TrailLink(
                text = labelAt(index),
                primary = index == steps.lastIndex,
                onClick = { onNavigate(steps.take(n = index + 1)) },
            )
        }
    }
}

/**
 * A trail link: mirrors the [ui.components.TinyButton] setup (keep a style change there in sync here), but
 * its label wraps between tokens, because a level can be a whole operand (`sum(ledger.sales.byMonth[…].net)`)
 * and a one-line label would cut it off.
 */
@Suppress("FunctionNaming")
@Composable
private fun TrailLink(text: String, onClick: () -> Unit, primary: Boolean = false) {
    WorkbenchButton(
        onClick = onClick,
        modifier = Modifier,
        restColor = PrimaryBlue,
        bordered = false,
        on = primary,
        paddingH = ControlDimens.LINK_PADDING_H,
        paddingV = ControlDimens.LINK_PADDING_V,
    ) { color ->
        SeparatorWrappedText(text = text, style = WorkbenchType.button, color = color)
    }
}

/** A separator between two links; not read out, the links say where they go. */
@Suppress("FunctionNaming")
@Composable
private fun TrailSeparator(text: String) {
    Text(
        text = text,
        style = WorkbenchType.small,
        color = TextSecondary,
        modifier = Modifier.clearAndSetSemantics {},
    )
}

/**
 * The whole expression tree of the selected row, with the current position marked.
 *
 * Orientation while drilled in. A trail says how you got here; this says what else is here — which is
 * the thing the old one-panel-at-a-time expansion could never show, because only one side of a
 * comparison could be open at once.
 */
@Suppress("FunctionNaming")
@Composable
internal fun ExpressionOutline(
    state: BuilderEditorState,
    anchorId: String,
    steps: List<SelectionStep>,
    onNavigate: (List<SelectionStep>) -> Unit,
) {
    val lines = outlineOf(state = state, anchorId = anchorId)
    if (lines.size < 2) {
        return
    }
    InspectorSection(title = "Structure")
    Column(modifier = Modifier.fillMaxWidth()) {
        lines.forEach { line ->
            InspectorLine(
                text = line.label,
                selected = line.steps == steps,
                onClick = { onNavigate(line.steps) },
                indent = line.depth,
            )
        }
    }
}

/** One line of the outline: what it is, how deep, and the selection that reaches it. */
private data class OutlineLine(
    val label: String,
    val depth: Int,
    val steps: List<SelectionStep>,
)

/**
 * Flattens a row's operand tree into lines.
 *
 * Walks the model directly rather than through the resolver: the resolver answers "what is at this
 * path", and this needs the mirror question, "what paths are there".
 */
private fun outlineOf(state: BuilderEditorState, anchorId: String): List<OutlineLine> {
    val target = SelectionResolver.resolveCondition(
        state = state,
        conditionId = anchorId,
        steps = emptyList(),
    ) ?: return emptyList()

    val lines = mutableListOf<OutlineLine>()
    when (target) {
        is SelectionTarget.Comparison -> {
            lines += OutlineLine(
                label = "${target.comparison.operator}  (comparison)",
                depth = 0,
                steps = emptyList(),
            )
            appendOperand(
                operand = target.comparison.left,
                steps = listOf(SelectionStep.Left),
                depth = 1,
                lines = lines,
            )
            appendOperand(
                operand = target.comparison.right,
                steps = listOf(SelectionStep.Right),
                depth = 1,
                lines = lines,
            )
        }

        is SelectionTarget.Condition -> lines += OutlineLine(
            label = "${target.condition.field} ${target.condition.operator}",
            depth = 0,
            steps = emptyList(),
        )

        else -> Unit
    }
    return lines
}

private fun appendOperand(
    operand: BuilderOperand,
    steps: List<SelectionStep>,
    depth: Int,
    lines: MutableList<OutlineLine>,
) {
    when (operand) {
        is BuilderOperand.Aggregate -> {
            lines += OutlineLine(label = "Σ ${operand.function}", depth = depth, steps = steps)
            operand.path.forEachIndexed { index, step ->
                lines += OutlineLine(
                    label = "◇ ${step.name}",
                    depth = depth + 1,
                    steps = steps + SelectionStep.Segment(index = index),
                )
            }
        }

        is BuilderOperand.Call -> {
            lines += OutlineLine(label = "ƒ ${operand.function}", depth = depth, steps = steps)
            operand.args.forEachIndexed { index, arg ->
                appendOperand(
                    operand = arg,
                    steps = steps + SelectionStep.Argument(index = index),
                    depth = depth + 1,
                    lines = lines,
                )
            }
        }

        is BuilderOperand.Calc -> {
            lines += OutlineLine(label = "± calculation", depth = depth, steps = steps)
            operand.terms.forEachIndexed { index, term ->
                appendOperand(
                    operand = term.operand,
                    steps = steps + SelectionStep.Term(index = index),
                    depth = depth + 1,
                    lines = lines,
                )
            }
        }

        is BuilderOperand.FieldRef -> lines += OutlineLine(
            label = "◇ ${OperandText.pathToDsl(path = operand.path)}",
            depth = depth,
            steps = steps,
        )

        is BuilderOperand.Literal -> lines += OutlineLine(
            label = "# ${OperandText.toDsl(operand = operand)}",
            depth = depth,
            steps = steps,
        )

        is BuilderOperand.ListLiteral -> lines += OutlineLine(
            label = "# list of ${operand.items.size}",
            depth = depth,
            steps = steps,
        )

        // One line and no children: nothing inside code-only text can be selected.
        is BuilderOperand.Raw -> lines += OutlineLine(
            label = "${OperandRules.OperandKind.CODE.badge} ${operand.dsl}",
            depth = depth,
            steps = steps,
        )
    }
}

/** A short label for one step of a trail, given what it points at. */
internal fun stepLabel(step: SelectionStep, target: SelectionTarget?): String {
    val fallback = when (step) {
        SelectionStep.Left -> "left"
        SelectionStep.Right -> "right"
        SelectionStep.Value -> "value"
        SelectionStep.Extraction -> "extract"
        is SelectionStep.Argument -> "arg ${step.index + 1}"
        is SelectionStep.Term -> "term ${step.index + 1}"
        is SelectionStep.Segment -> "step ${step.index + 1}"
        is SelectionStep.Filter -> "where ${step.index + 1}"
        is SelectionStep.Part -> "part ${step.index + 1}"
    }
    return when (target) {
        is SelectionTarget.Operand -> OperandText.toLabel(operand = target.operand).ifBlank { fallback }
        is SelectionTarget.Segment -> target.segment.name.ifBlank { fallback }
        is SelectionTarget.Filter -> "[ ${OperandText.filterToDsl(filter = target.filter)} ]"
        else -> fallback
    }
}
