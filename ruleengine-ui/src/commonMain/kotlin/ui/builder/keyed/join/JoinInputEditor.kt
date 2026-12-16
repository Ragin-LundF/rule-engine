package ui.builder.keyed.join

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.AccentCyan
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.OperandRules
import ui.builder.OperandText
import ui.builder.code.LocalCodeSupport
import ui.builder.code.LocalCopyText
import ui.builder.components.dropdown.DropdownSelector
import ui.builder.inspector.InspectorField
import ui.builder.keyed.SourceSettings
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.keyed.join.CodeTargetModel
import ui.builder.model.keyed.join.JoinView
import ui.builder.model.names
import ui.components.SecondaryButton
import ui.components.TinyButton
import ui.components.input.CommitTextField
import ui.components.text.SeparatorWrappedText
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.LongExpressionDimens

/**
 * C-21 detail editor of one named join input: its name, its full path and the collection it reads. Each change
 * goes through [edits] to every use of the join at once, and a rename to every name that reads the input.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun JoinInputEditor(
    view: JoinView,
    index: Int,
    codeTarget: CodeTargetModel?,
    ruleId: String,
    edits: JoinEdits,
) {
    val input = view.join.inputs[index]
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP),
    ) {
        Text(
            text = "Input ${index + 1} · ${input.alias}",
            style = WorkbenchType.body.merge(other = WorkbenchType.strong),
            color = TextPrimary,
        )
        SeparatorWrappedText(
            text = OperandText.toDsl(operand = input.source),
            style = WorkbenchType.mono,
            color = AccentCyan,
            copyTo = LocalCopyText.current,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
            itemVerticalAlignment = Alignment.Top,
        ) {
            InspectorField(label = "Name", modifier = Modifier.widthIn(min = LongExpressionDimens.DETAIL_LABEL_MIN)) {
                CommitTextField(
                    value = input.alias,
                    placeholder = "Name",
                    onCommit = { name -> edits.rename(view = view, index = index, name = name) },
                    modifier = Modifier.semantics { contentDescription = "Name of input ${index + 1}" },
                )
            }
            CollectionSelect(view = view, index = index, fields = edits.fieldsFor(view = view), edits = edits)
        }
        if (view.occurrences.size > 1) {
            Text(
                text = "Updates ${input.alias} in all ${view.occurrences.size} uses of this join.",
                style = WorkbenchType.small,
                color = TextSecondary,
            )
        }
        InputActions(
            view = view,
            index = index,
            codeTarget = codeTarget,
            ruleId = ruleId,
            edits = edits,
        )
    }
}

/**
 * "Copy full path", "Show in Code →" and "Remove input", disabled where the DSL needs the input. Code selects the
 * input's range in [codeTarget]; where the row has none, Code just opens.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun InputActions(
    view: JoinView,
    index: Int,
    codeTarget: CodeTargetModel?,
    ruleId: String,
    edits: JoinEdits,
) {
    val codeSupport = LocalCodeSupport.current
    val copy = LocalCopyText.current
    val input = view.join.inputs[index]
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        SecondaryButton(text = "Copy full path", onClick = { copy(OperandText.toDsl(operand = input.source)) })
        TinyButton(
            text = "Show in Code →",
            onClick = {
                if (codeTarget?.range == null) {
                    codeSupport.openCode()
                } else {
                    codeSupport.showInCode(ruleId, codeTarget.rowText, codeTarget.range)
                }
            },
        )
        SecondaryButton(
            text = "Remove input ${input.alias}",
            onClick = { edits.remove(view = view, index = index) },
            enabled = edits.removalRefusal(view = view, index = index) == null,
            flat = true,
            danger = true,
        )
    }
}

/**
 * The collection the input reads, among its siblings in the schema: the step where the inputs' paths part, or the
 * collection before the leaf when they read the same path. Only siblings that keep the leaf and the key readable
 * are offered.
 */
@Suppress("FunctionNaming")
@Composable
private fun CollectionSelect(view: JoinView, index: Int, fields: BuilderCatalog, edits: JoinEdits) {
    val source = view.join.inputs[index].source
    val path = source.path
    val depth = collectionDepth(view = view, size = path.size) ?: return
    val current = path[depth].name
    val options = OperandRules.segmentOptions(fields = fields, path = path, depth = depth)
        .map { info -> info.id }
        .filter { name ->
            val readable = SourceSettings.readsLikeSource(
                fields = fields,
                path = path,
                depth = depth,
                name = name,
                key = view.join.key,
            )
            name == current || readable
        }
    val parent = path.take(n = depth).names.joinToString(separator = ".")
    InspectorField(
        label = if (parent.isEmpty()) "Collection" else "Collection in $parent",
        modifier = Modifier.widthIn(min = LongExpressionDimens.DETAIL_LABEL_MIN),
    ) {
        DropdownSelector(
            selected = current,
            options = (options + current).distinct(),
            label = "Collection of input ${index + 1}",
            onSelected = { name ->
                val renamed = path.mapIndexed { at, step -> if (at == depth) step.copy(name = name) else step }
                edits.replaceSource(view = view, index = index, source = source.copy(path = renamed))
            },
        )
    }
}

/** The first step where the inputs' paths name different members, else the step before the leaf. */
private fun collectionDepth(view: JoinView, size: Int): Int? {
    val paths = view.join.inputs.map { input -> input.source.path.names }
    val parting = (0 until size - 1).firstOrNull { at ->
        paths.map { names -> names.getOrNull(index = at) }.distinct().size > 1
    }
    return parting ?: (size - 2).takeIf { at -> at >= 0 }
}
