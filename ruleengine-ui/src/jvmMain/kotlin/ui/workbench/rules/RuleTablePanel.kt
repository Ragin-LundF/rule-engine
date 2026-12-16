package ui.workbench.rules

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.Divider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import ui.AccentOrange
import ui.Bg
import ui.BorderColor
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.TextMuted
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.model.BuilderRule
import ui.components.StatusBadge
import ui.components.WorkbenchButton
import ui.components.header.model.BadgeTone
import ui.components.text.SeparatorWrappedText
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.workbench.model.catalog.CatalogRule
import ui.workbench.model.catalog.tone
import ui.workbench.rules.model.TableConditionLineModel
import ui.workbench.rules.model.TableFileModel
import ui.workbench.rules.model.TableRuleModel

private const val ORDINAL_DIGITS = 2
private const val OPEN_RULES = "The open rules"

/** C-26: every rule of the entry in run order, with its status, exact conditions and branch outputs. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun RuleTablePanel(
    entryName: String,
    files: List<TableFileModel>,
    catalogRules: List<CatalogRule>,
    selectedRuleId: String,
    onRuleClick: (String) -> Unit,
    onShowInCode: (file: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusById = catalogRules.associateBy { it.id }
    val rules = remember(files) { files.flatMap { file -> file.rules } }
    val modeTags = remember(rules) { rules.map { it.rule }.modeTags() }

    Column(modifier = modifier) {
        Column(
            modifier = Modifier.padding(
                horizontal = CanvasDimens.TABLE_CELL_PADDING_H,
                vertical = CanvasDimens.TABLE_CELL_PADDING_V,
            ),
        ) {
            Text(text = "All rules", style = WorkbenchType.h1, color = TextPrimary)
            Text(
                text = "${runSummary(entryName = entryName, fileCount = files.size)}. Select a rule to edit it.",
                style = WorkbenchType.small,
                color = TextSecondary,
            )
        }
        RuleTableHeader()
        Divider(color = BorderColor, thickness = ControlDimens.BORDER)
        if (files.all { it.rules.isEmpty() && it.problem == null }) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = "No rules loaded", style = WorkbenchType.input, color = TextSecondary)
            }
        } else {
            val listState = rememberLazyListState()
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    var ordinal = 0
                    files.forEach { file ->
                        file.problem?.let { problem ->
                            item { ParseProblemRow(file = file.path, problem = problem, onShowInCode = onShowInCode) }
                        }
                        val firstOrdinal = ordinal + 1
                        itemsIndexed(file.rules) { index, row ->
                            RuleTableRow(
                                row = row,
                                ordinal = firstOrdinal + index,
                                modeTag = modeTags[firstOrdinal + index - 1],
                                status = statusById[row.rule.tableRuleId()],
                                selected = row.rule.tableRuleId() == selectedRuleId,
                                onClick = { onRuleClick(row.rule.tableRuleId()) },
                            )
                            Divider(color = BorderColor, thickness = ControlDimens.BORDER)
                        }
                        ordinal += file.rules.size
                    }
                }
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(scrollState = listState),
                    modifier = Modifier.align(alignment = Alignment.CenterEnd).fillMaxHeight(),
                )
            }
        }
    }
}

private fun runSummary(entryName: String, fileCount: Int): String {
    val files = if (fileCount == 1) "1 file" else "$fileCount files"
    return listOf(entryName, "$files in run order").filter { it.isNotBlank() }.joinToString(separator = " · ")
}

/** A file that does not parse stays in the table with the parser's reason, never silently missing. */
@Suppress("FunctionNaming")
@Composable
private fun ParseProblemRow(file: String?, problem: String, onShowInCode: (String?) -> Unit) {
    val name = file ?: OPEN_RULES
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CanvasDimens.TABLE_CELL_PADDING_H, vertical = CanvasDimens.TABLE_CELL_PADDING_V),
        verticalArrangement = Arrangement.spacedBy(space = CanvasDimens.TABLE_LINE_GAP),
    ) {
        Text(text = "⚠ $name does not parse", style = WorkbenchType.strong, color = AccentOrange)
        SeparatorWrappedText(text = problem, style = WorkbenchType.mono, color = TextSecondary)
        TableLink(
            text = "Show in Code",
            description = "Show $name in Code",
            style = WorkbenchType.small,
            onClick = { onShowInCode(file) },
        )
    }
    Divider(color = BorderColor, thickness = ControlDimens.BORDER)
}

/** C-01 flat link: the house button without border, so it carries the focus ring. */
@Suppress("FunctionNaming")
@Composable
private fun TableLink(text: String, description: String, style: TextStyle, onClick: () -> Unit) {
    WorkbenchButton(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = description },
        restColor = PrimaryBlue,
        bordered = false,
        paddingH = ControlDimens.LINK_PADDING_H,
        paddingV = ControlDimens.LINK_PADDING_V,
        minHeight = Dp.Unspecified,
    ) { color ->
        Text(text = text, style = style, color = color)
    }
}

@Suppress("FunctionNaming")
@Composable
private fun RuleTableHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(color = Bg)
            .padding(horizontal = CanvasDimens.TABLE_CELL_PADDING_H, vertical = CanvasDimens.TABLE_CELL_PADDING_V),
    ) {
        HeaderCell(text = "Rule", weight = CanvasDimens.TABLE_RULE_WEIGHT)
        HeaderCell(text = "Conditions", weight = CanvasDimens.TABLE_CONDITIONS_WEIGHT)
        HeaderCell(text = "Outcomes", weight = CanvasDimens.TABLE_OUTCOMES_WEIGHT)
    }
}

@Suppress("FunctionNaming")
@Composable
private fun RowScope.HeaderCell(text: String, weight: Float) {
    Text(
        text = text,
        style = WorkbenchType.th,
        color = TextSecondary,
        modifier = Modifier.weight(weight = weight).padding(horizontal = CanvasDimens.TABLE_CELL_PADDING_H),
    )
}

@Suppress("FunctionNaming")
@Composable
private fun RuleTableRow(
    row: TableRuleModel,
    ordinal: Int,
    modeTag: String,
    status: CatalogRule?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val background = if (selected) PrimaryGlow else Color.Transparent
    val rule = row.rule
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.selected = selected }
            .background(color = background)
            .padding(horizontal = CanvasDimens.TABLE_CELL_PADDING_H, vertical = CanvasDimens.TABLE_CELL_PADDING_V),
        verticalAlignment = Alignment.Top,
    ) {
        RuleCell(row = row, ordinal = ordinal, modeTag = modeTag, status = status, onClick = onClick)
        ConditionsCell(row = row)
        OutcomesCell(rule = rule)
    }
}

@Suppress("FunctionNaming")
@Composable
private fun RowScope.RuleCell(
    row: TableRuleModel,
    ordinal: Int,
    modeTag: String,
    status: CatalogRule?,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .weight(weight = CanvasDimens.TABLE_RULE_WEIGHT)
            .padding(horizontal = CanvasDimens.TABLE_CELL_PADDING_H),
        verticalArrangement = Arrangement.spacedBy(space = CanvasDimens.TABLE_LINE_GAP),
    ) {
        val rule = row.rule
        TableLink(
            text = rule.tableRuleId(),
            description = "Open rule ${rule.tableRuleId()}",
            style = WorkbenchType.strong.merge(other = WorkbenchType.input),
            onClick = onClick,
        )
        Text(
            text = listOfNotNull(ordinal.toString().padStart(length = ORDINAL_DIGITS, padChar = '0'), row.file)
                .joinToString(separator = " · "),
            style = WorkbenchType.small,
            color = TextMuted,
        )
        // Rendered even when empty: an undescribed rule is a gap in the exported overview, and a
        // blank cell would read as "nothing to say here" rather than "still to write".
        rule.tableDescription()?.let { description ->
            Text(
                text = description.ifBlank { "no description" },
                style = WorkbenchType.small,
                color = if (description.isBlank()) TextMuted else TextSecondary,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(space = CanvasDimens.TABLE_BADGE_GAP)) {
            status?.let { StatusBadge(label = it.status.label, tone = it.status.tone()) }
            StatusBadge(label = modeTag, tone = BadgeTone.NEUTRAL)
        }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun RowScope.ConditionsCell(row: TableRuleModel) {
    Column(
        modifier = Modifier
            .weight(weight = CanvasDimens.TABLE_CONDITIONS_WEIGHT)
            .padding(horizontal = CanvasDimens.TABLE_CELL_PADDING_H),
        verticalArrangement = Arrangement.spacedBy(space = CanvasDimens.TABLE_LINE_GAP),
    ) {
        when (val rule = row.rule) {
            is BuilderRule.Supported -> {
                val lines = rule.conditionLines()
                if (lines.isEmpty()) {
                    Text(text = "—", style = WorkbenchType.mono, color = TextMuted)
                }
                lines.forEach { line -> ConditionLine(ruleId = rule.id, line = line) }
            }

            is BuilderRule.Unsupported -> {
                Text(text = "⚠ ${rule.reason}", style = WorkbenchType.input, color = AccentOrange)
                row.sourceText?.let { text ->
                    SeparatorWrappedText(text = text, style = WorkbenchType.mono, color = TextSecondary)
                }
            }

            BuilderRule.None -> Unit
        }
    }
}

/** A long expression shows its compact comparison first; the link reveals every character of it. */
@Suppress("FunctionNaming")
@Composable
private fun ConditionLine(ruleId: String, line: TableConditionLineModel) {
    var expanded by remember(line) { mutableStateOf(value = false) }
    val compact = line.compact
    if (compact == null) {
        SeparatorWrappedText(text = line.exact, style = WorkbenchType.mono, color = TextSecondary)
        return
    }
    SeparatorWrappedText(
        text = if (expanded) line.exact else compact,
        style = WorkbenchType.mono,
        color = TextSecondary,
    )
    TableLink(
        text = if (expanded) "Show compact" else "Show full expression",
        description = "${if (expanded) "Show compact" else "Show full"} expression of rule $ruleId",
        style = WorkbenchType.small,
        onClick = { expanded = !expanded },
    )
}

@Suppress("FunctionNaming")
@Composable
private fun RowScope.OutcomesCell(rule: BuilderRule) {
    Column(
        modifier = Modifier
            .weight(weight = CanvasDimens.TABLE_OUTCOMES_WEIGHT)
            .padding(horizontal = CanvasDimens.TABLE_CELL_PADDING_H),
        verticalArrangement = Arrangement.spacedBy(space = CanvasDimens.TABLE_LINE_GAP),
    ) {
        val outcomes = (rule as? BuilderRule.Supported)?.outcomes().orEmpty()
        if (rule is BuilderRule.Supported && outcomes.isEmpty()) {
            Text(text = "—", style = WorkbenchType.mono, color = TextMuted)
        }
        outcomes.forEach { outcome ->
            StatusBadge(label = outcome.branch.label, tone = outcome.branch.tone)
            outcome.lines.forEach { line ->
                SeparatorWrappedText(text = line, style = WorkbenchType.mono, color = TextSecondary)
            }
        }
    }
}
