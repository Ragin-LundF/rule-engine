package ui.builder.keyed.join

import androidx.compose.runtime.Composable
import ui.builder.BuilderToRuleDsl
import ui.builder.code.LocalCodeSupport
import ui.builder.inspector.InspectorAnchor
import ui.builder.keyed.ExpressionShapes
import ui.builder.model.keyed.join.CodeTargetModel
import ui.builder.model.keyed.join.JoinView
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableBuilderComparison
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.selection.SelectionStep
import ui.builder.selection.SelectionResolver

/**
 * Shows the [JoinInputEditor] when [steps] select a named input of a join at [anchor], and says whether it did. A
 * condition row's join view sits in the outline, so the input is edited alone there, like a keyed-sum source; a
 * statement's join view is drawn here, with the input's editor in it.
 */
@Suppress("LongParameterList")
@Composable
internal fun joinInputEditorShown(
    state: BuilderEditorState,
    anchor: InspectorAnchor,
    steps: List<SelectionStep>,
    onSelect: (List<SelectionStep>) -> Unit,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
): Boolean {
    val views = joinsAt(state = state, anchor = anchor).first
    val (view, index) = views.firstNotNullOfOrNull { view ->
        JoinRewrites.selectedInput(view = view, steps = steps)?.let { index -> view to index }
    } ?: return false
    val edits = joinEdits(
        state = state, anchor = anchor, steps = steps, onSelect = onSelect, onEdited = onEdited, onMessage = onMessage,
    )
    val editor = @Composable {
        JoinInputEditor(
            view = view,
            index = index,
            codeTarget = codeTargetOf(state = state, anchor = anchor, view = view, index = index, steps = steps),
            ruleId = state.ruleId,
            edits = edits,
        )
    }
    if (anchor is InspectorAnchor.Statement) {
        JoinBody(views = views, selectedSteps = steps, onSelect = onSelect, edits = edits, editor = editor)
    } else {
        editor()
    }
    return true
}

/** The join view of a statement's value (C-21), under its editor; nothing for a condition row or without a join. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun StatementJoins(
    state: BuilderEditorState,
    anchor: InspectorAnchor,
    steps: List<SelectionStep>,
    onSelect: (List<SelectionStep>) -> Unit,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
) {
    if (anchor !is InspectorAnchor.Statement) return
    val views = joinsAt(state = state, anchor = anchor).first
    if (views.isEmpty()) return
    val edits = joinEdits(
        state = state, anchor = anchor, steps = steps, onSelect = onSelect, onEdited = onEdited, onMessage = onMessage,
    )
    JoinBody(views = views, selectedSteps = steps, onSelect = onSelect, edits = edits, editor = {})
}

@Suppress("LongParameterList")
@Composable
private fun joinEdits(
    state: BuilderEditorState,
    anchor: InspectorAnchor,
    steps: List<SelectionStep>,
    onSelect: (List<SelectionStep>) -> Unit,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
): JoinEdits {
    return JoinEdits(
        state = state,
        anchor = anchor,
        support = LocalCodeSupport.current,
        selectedSteps = steps,
        onSelect = onSelect,
        onEdited = onEdited,
        onMessage = onMessage,
    )
}

/** The joins at [anchor] and, for a condition row, its comparison: a statement's are in the value it assigns. */
private fun joinsAt(
    state: BuilderEditorState,
    anchor: InspectorAnchor,
): Pair<List<JoinView>, MutableBuilderComparison?> {
    return when (anchor) {
        is InspectorAnchor.Condition -> {
            val row = SelectionResolver.findNode(nodes = state.conditionNodes, id = anchor.conditionId)
                as? MutableConditionNode.ComparisonLeaf ?: return emptyList<JoinView>() to null
            ExpressionShapes.joins(left = row.inner.left, right = row.inner.right) to row.inner
        }

        is InspectorAnchor.Statement -> {
            val assignment = state.variablesOf(branch = anchor.branch).firstOrNull { it.id == anchor.statementId }
            val views = assignment?.let { variable ->
                ExpressionShapes.joins(operand = variable.expression, location = listOf(SelectionStep.Value))
            }.orEmpty()
            views to null
        }
    }
}

/** The row text of the join input's row and where the input sits in it, for "Show in Code". */
private fun codeTargetOf(
    state: BuilderEditorState,
    anchor: InspectorAnchor,
    view: JoinView,
    index: Int,
    steps: List<SelectionStep>,
): CodeTargetModel? {
    return when (anchor) {
        is InspectorAnchor.Condition -> {
            val row = joinsAt(state = state, anchor = anchor).second ?: return null
            CodeTargetModel(
                rowText = BuilderToRuleDsl.renderComparisonLine(comparison = row),
                range = BuilderToRuleDsl.rangeInRow(comparison = row, steps = steps),
            )
        }

        is InspectorAnchor.Statement -> {
            val variable = state.variablesOf(branch = anchor.branch).firstOrNull { it.id == anchor.statementId }
                ?: return null
            CodeTargetModel(
                rowText = BuilderToRuleDsl.renderVariable(variable = variable),
                range = BuilderToRuleDsl.joinInputRangeInVariable(
                    variable = variable,
                    steps = view.occurrences.first(),
                    join = view.join,
                    index = index,
                ),
            )
        }
    }
}
