package ui.builder.keyed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ui.AccentCyan
import ui.TextPrimary
import ui.builder.BuilderToRuleDsl
import ui.builder.OperandRules
import ui.builder.OperandText
import ui.builder.code.LocalCodeSupport
import ui.builder.code.LocalCopyText
import ui.builder.components.dropdown.DropdownSelector
import ui.builder.inspector.InspectorField
import ui.builder.inspector.InspectorToggle
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathStep
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.filters
import ui.builder.model.keyed.SelectedKeyedSource
import ui.builder.model.mutable.MutableBuilderComparison
import ui.builder.model.names
import ui.builder.model.orEmpty
import ui.builder.model.selection.SelectionStep
import ui.builder.model.withFilters
import ui.components.SecondaryButton
import ui.components.TinyButton
import ui.components.text.SeparatorWrappedText
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.LongExpressionDimens

/**
 * C-21 detail editor of one keyed-sum source: its full path, which collection it reads, its filter, its missing
 * policy, and the ways out — "Copy full path", "Copy expression" (the whole row as the file writes it) and
 * "Show in Code →".
 *
 * Every choice rewrites this source only, through [write]; the other sources keep their text byte for byte.
 * Add and remove belong to the source grid (T6.3).
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun SourceDetailEditor(
    selected: SelectedKeyedSource,
    comparison: MutableBuilderComparison,
    negated: Boolean,
    steps: List<SelectionStep>,
    ruleId: String,
    fields: BuilderCatalog,
    write: (BuilderOperand) -> Unit,
    onEdited: () -> Unit,
) {
    val field = selected.source.field
    val path = field.path

    fun update(newPath: List<BuilderPathStep>) {
        write(field.copy(path = newPath))
        onEdited()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP),
    ) {
        Text(
            text = "Source ${selected.number} · ${KeyedSumText.ownName(source = selected.source)}",
            style = WorkbenchType.body.merge(other = WorkbenchType.strong),
            color = TextPrimary,
        )
        SeparatorWrappedText(
            text = OperandText.toDsl(operand = field),
            style = WorkbenchType.mono,
            color = AccentCyan,
            copyTo = LocalCopyText.current,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
            itemVerticalAlignment = Alignment.Top,
        ) {
            CollectionSelect(selected = selected, fields = fields, onPath = ::update)
            FilterSelect(selected = selected, onPath = ::update)
        }
        missingPolicyIndex(selected = selected)?.let { index ->
            // `optional` before the source says the same for the whole source, so it checks the box too;
            // clearing the box clears both.
            InspectorToggle(
                label = "Treat a missing collection as empty · " + if (field.optional) "optional" else "orEmpty",
                checked = path[index].orEmpty || field.optional,
                onCheckedChange = { checked ->
                    val guarded = SourceSettings.withOrEmpty(path = path, index = index, on = checked)
                    write(field.copy(optional = false, path = guarded))
                    onEdited()
                },
            )
        }
        SourceActions(
            field = field,
            comparison = comparison,
            negated = negated,
            steps = steps,
            ruleId = ruleId,
        )
    }
}

/** "Copy full path", "Copy expression" (the row as the file writes it) and "Show in Code →". */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun SourceActions(
    field: BuilderOperand.FieldRef,
    comparison: MutableBuilderComparison,
    negated: Boolean,
    steps: List<SelectionStep>,
    ruleId: String,
) {
    val codeSupport = LocalCodeSupport.current
    val copy = LocalCopyText.current
    val rowText = BuilderToRuleDsl.renderComparisonLine(comparison = comparison)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        SecondaryButton(text = "Copy full path", onClick = { copy(OperandText.toDsl(operand = field)) })
        SecondaryButton(
            text = "Copy expression",
            onClick = {
                val written = codeSupport.rowSource(ruleId, rowText) ?: rowText
                copy(if (negated) "not $written" else written)
            },
        )
        TinyButton(
            text = "Show in Code →",
            onClick = {
                val range = BuilderToRuleDsl.rangeInRow(comparison = comparison, steps = steps)
                if (range == null) codeSupport.openCode() else codeSupport.showInCode(ruleId, rowText, range)
            },
        )
    }
}

/**
 * The collection this source reads, among its siblings in the schema: the step that names the source. Only
 * siblings whose leaf and key resolve the same way are offered, and none another source already reads.
 */
@Suppress("FunctionNaming")
@Composable
private fun CollectionSelect(
    selected: SelectedKeyedSource,
    fields: BuilderCatalog,
    onPath: (List<BuilderPathStep>) -> Unit,
) {
    if (selected.source.own.isEmpty()) return
    val path = selected.source.field.path
    val depth = selected.view.prefix.size
    val current = path[depth].name
    val taken = selected.view.sources.filter { other -> other != selected.source }.map { other ->
        other.field.path.getOrNull(index = depth)?.name
    }
    val options = OperandRules.segmentOptions(fields = fields, path = path, depth = depth)
        .map { info -> info.id }
        .filter { name ->
            val free = name !in taken
            name == current ||
                free && SourceSettings.readsLikeSource(
                    fields = fields,
                    path = path,
                    depth = depth,
                    name = name,
                    key = selected.view.key,
                )
        }
    val parent = path.take(n = depth).names.joinToString(separator = ".")
    InspectorField(
        label = if (parent.isEmpty()) "Collection" else "Collection in $parent",
        modifier = Modifier.widthIn(min = LongExpressionDimens.DETAIL_LABEL_MIN),
    ) {
        DropdownSelector(
            selected = current,
            options = (options + current).distinct(),
            label = "Collection",
            onSelected = { name ->
                onPath(path.mapIndexed { index, step -> if (index == depth) step.copy(name = name) else step })
            },
        )
    }
}

/**
 * The filter on the first step any source filters, chosen among the filters the sources write there or none:
 * moving one source to the other filter is one choice, and the text is the filter as the DSL writes it.
 */
@Suppress("FunctionNaming")
@Composable
private fun FilterSelect(selected: SelectedKeyedSource, onPath: (List<BuilderPathStep>) -> Unit) {
    val index = filteredStepIndex(selected = selected) ?: return
    val path = selected.source.field.path
    val choices = SourceSettings.filterChoices(view = selected.view, index = index)
    val current = SourceSettings.filtersText(filters = path[index].filters)
    InspectorField(
        label = "Filter on ${path[index].name}",
        modifier = Modifier.widthIn(min = LongExpressionDimens.DETAIL_LABEL_MIN),
    ) {
        DropdownSelector(
            selected = current,
            options = choices.keys.toList(),
            label = "Filter",
            onSelected = { text ->
                val filters = choices[text].orEmpty()
                onPath(path.mapIndexed { at, step -> if (at == index) step.withFilters(filters = filters) else step })
            },
        )
    }
}

private fun filteredStepIndex(selected: SelectedKeyedSource): Int? {
    return SourceSettings.filteredStepIndex(view = selected.view, size = selected.source.field.path.size)
}

private fun missingPolicyIndex(selected: SelectedKeyedSource): Int? {
    return SourceSettings.missingPolicyIndex(view = selected.view, size = selected.source.field.path.size)
}
