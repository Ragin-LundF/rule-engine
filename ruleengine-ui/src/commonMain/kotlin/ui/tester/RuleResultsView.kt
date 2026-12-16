package ui.tester

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Divider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import ui.AccentCyan
import ui.AccentGreen
import ui.AccentPurple
import ui.BorderColor
import ui.TextPrimary
import ui.TextSecondary
import ui.components.ButtonLabel
import ui.components.PanelCard
import ui.components.StatusBadge
import ui.components.TinyButton
import ui.components.WorkbenchButton
import ui.components.accentRail
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.tester.model.RuleMatchStatus
import ui.tester.model.RuleResult
import ui.tester.model.displayLabel
import ui.tester.model.filter.ResultFilter
import ui.tester.model.label
import ui.tester.model.rowKey
import ui.tester.model.tone
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens

/** The empty "Variables set" / "Actions emitted" list. */
private const val NOTHING = "—"

/**
 * C-25 results: the run's outputs first (what it set, what it emitted, each with the rule that did it), then
 * the seven filters with their counts, then one divided row per rule that opens its condition flow.
 *
 * Rules that did not match are gray, not red: in a rule set built from mutually exclusive pairs roughly half
 * must stay silent, and red is left to mean an actual error.
 *
 * A plain [Column], because both call sites already scroll and a nested scroll container would get an
 * unbounded height.
 *
 * @param onOpenRule opens a rule in the Builder; null hides the rule links.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RuleResultsView(
    results: List<RuleResult>,
    modifier: Modifier = Modifier,
    onOpenRule: ((ruleId: String) -> Unit)? = null,
) {
    if (results.isEmpty()) return

    var filter by remember { mutableStateOf(ResultFilter.ALL) }
    var expandedRowKeys by remember { mutableStateOf(emptySet<String>()) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.BLOCK_GAP),
    ) {
        OutputsBox(results = results, onOpenRule = onOpenRule)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
            verticalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
        ) {
            ResultFilter.entries.forEach { entry ->
                FilterButton(
                    filter = entry,
                    count = results.count { result -> entry.admits(result) },
                    on = entry == filter,
                    onClick = { filter = entry },
                )
            }
        }
        val shown = results.filter { result -> filter.admits(result) }
        if (shown.isEmpty()) {
            Text(
                text = "No rules under \"${filter.label}\" in this run.",
                style = WorkbenchType.small,
                color = TextSecondary,
            )
        }
        Column {
            shown.forEach { result ->
                Divider(color = BorderColor, thickness = ControlDimens.BORDER)
                RuleResultRow(
                    result = result,
                    expanded = result.rowKey in expandedRowKeys,
                    onToggle = { expandedRowKeys = expandedRowKeys.toggled(key = result.rowKey) },
                    onOpenRule = onOpenRule,
                )
            }
        }
    }
}

private fun Set<String>.toggled(key: String): Set<String> {
    return if (key in this) this - key else this + key
}

@Composable
private fun FilterButton(filter: ResultFilter, count: Int, on: Boolean, onClick: () -> Unit) {
    WorkbenchButton(
        onClick = onClick,
        modifier = Modifier.semantics { toggleableState = ToggleableState(value = on) },
        restColor = TextSecondary,
        bordered = false,
        on = on,
    ) { color ->
        ButtonLabel(text = "${filter.label} $count", color = color)
    }
}

/** `.box.section` with the two outputs of the run, each line followed by the rule that produced it. */
@Composable
private fun OutputsBox(results: List<RuleResult>, onOpenRule: ((String) -> Unit)?) {
    val matched = results.any { result -> result.status == RuleMatchStatus.MATCHED }
    PanelCard(modifier = Modifier.fillMaxWidth(), accent = if (matched) AccentGreen else null) {
        OutputGroup(
            title = "Variables set",
            lines = results.flatMap { result -> result.assignments.map { line -> result to line } },
            onOpenRule = onOpenRule,
        )
        OutputGroup(
            title = "Actions emitted",
            lines = results.flatMap { result -> result.actions.map { line -> result to line } },
            onOpenRule = onOpenRule,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OutputGroup(title: String, lines: List<Pair<RuleResult, String>>, onOpenRule: ((String) -> Unit)?) {
    Text(
        text = title,
        style = WorkbenchType.h3,
        color = TextPrimary,
        modifier = Modifier.padding(vertical = ControlDimens.ROW_GAP).semantics { heading() },
    )
    if (lines.isEmpty()) {
        Text(text = NOTHING, style = WorkbenchType.body, color = TextSecondary)
    }
    lines.forEach { (result, line) ->
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = line, style = WorkbenchType.mono, color = TextPrimary)
            RuleLink(result = result, onOpenRule = onOpenRule)
        }
    }
}

@Composable
private fun RuleLink(result: RuleResult, onOpenRule: ((String) -> Unit)?) {
    if (onOpenRule == null) {
        Text(text = result.displayLabel, style = WorkbenchType.small, color = TextSecondary)
        return
    }
    TinyButton(text = result.displayLabel, onClick = { onOpenRule(result.ruleId) })
}

/** `.divide.section`: the rule's flat full-width button, and below it the flow while open. */
@Composable
private fun RuleResultRow(
    result: RuleResult,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenRule: ((String) -> Unit)?,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = ControlDimens.ROW_GAP)) {
        WorkbenchButton(
            onClick = onToggle,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { toggleableState = ToggleableState(value = expanded) },
            restColor = TextPrimary,
            bordered = false,
        ) { color ->
            // The member is part of the label: a scoped run repeats every rule once per member.
            Text(
                text = result.displayLabel,
                style = WorkbenchType.mono,
                color = color,
                modifier = Modifier.weight(weight = 1f),
            )
            if (result.actions.isNotEmpty()) {
                Text(text = "${result.actions.size} action(s)", style = WorkbenchType.small, color = TextSecondary)
            }
            StatusBadge(label = result.status.label(), tone = result.status.tone(), inButton = true)
            WorkbenchIcon(
                icon = if (expanded) WorkbenchIcons.Down else WorkbenchIcons.Next,
                contentDescription = null,
                tint = color,
            )
        }
        if (expanded) {
            RuleFlow(result = result, onOpenRule = onOpenRule)
        }
    }
}

/** `.flow`: a rail on the start edge, the conditions, then the outputs and the link to the rule. */
@Composable
private fun RuleFlow(result: RuleResult, onOpenRule: ((String) -> Unit)?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = CanvasDimens.FLOW_MARGIN_START, top = CanvasDimens.FLOW_ITEM_MARGIN_V)
            .flowRail(color = if (result.traceRows.isEmpty()) BorderColor else AccentCyan)
            .padding(start = CanvasDimens.FLOW_PADDING_START),
        verticalArrangement = Arrangement.spacedBy(space = CanvasDimens.FLOW_ITEM_MARGIN_V),
    ) {
        if (result.traceRows.isEmpty()) {
            Text(text = noConditionsNote(result = result), style = WorkbenchType.small, color = TextSecondary)
        } else {
            TraceView(rows = result.traceRows)
        }
        val outputs = (result.assignments.map { line -> "set $line" } + result.actions).joinToString(separator = " · ")
        Text(
            text = "↳ ${outputs.ifEmpty { "No output" }}",
            style = WorkbenchType.mono,
            color = TextPrimary,
            modifier = Modifier.outputRail(hasOutput = outputs.isNotEmpty()),
        )
        if (onOpenRule != null) {
            TinyButton(text = "Open ${result.ruleId}", onClick = { onOpenRule(result.ruleId) })
        }
    }
}

private fun noConditionsNote(result: RuleResult): String {
    return if (result.status == RuleMatchStatus.NOT_EVALUATED) {
        "An earlier rule stopped the run."
    } else {
        "No traced conditions for this rule."
    }
}

/** The rail is cyan while it runs along traced conditions (fields), neutral otherwise. */
private fun Modifier.flowRail(color: Color): Modifier {
    return drawBehind {
        drawRect(color = color, size = Size(width = CanvasDimens.FLOW_RAIL.toPx(), height = size.height))
    }.padding(start = CanvasDimens.FLOW_RAIL)
}

private fun Modifier.outputRail(hasOutput: Boolean): Modifier {
    if (!hasOutput) {
        return this
    }
    return accentRail(color = AccentPurple, shape = RectangleShape)
        .padding(start = CanvasDimens.ACCENT_RAIL_WIDTH + ControlDimens.ROW_GAP)
}
