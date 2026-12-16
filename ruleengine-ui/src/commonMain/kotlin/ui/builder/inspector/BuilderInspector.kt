package ui.builder.inspector

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ruleengine.core.domain.dto.RuleBranch
import ui.builder.BuilderToRuleDsl
import ui.builder.OperandRules
import ui.builder.OperandText
import ui.builder.OperatorOptions
import ui.builder.RowForm
import ui.builder.keyed.ExpressionShapes
import ui.builder.keyed.KeyedComparisonEditor
import ui.builder.keyed.SourceDetailEditor
import ui.builder.keyed.join.StatementJoins
import ui.builder.keyed.join.joinInputEditorShown
import ui.builder.model.BuilderFilter
import ui.builder.model.BuilderPathStep
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.CatalogActionInfo
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableBuilderComparison
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.selection.SelectionStep
import ui.builder.selection.ResolutionScope
import ui.builder.selection.SelectionResolver
import ui.builder.selection.SelectionTarget
import ui.components.SectionDivider

/**
 * The builder's single editing surface.
 *
 * Everything selected inside a rule is edited here — a row, either side of it, an argument, a term, a
 * path segment, a `where` filter, an action, an assignment, an `extract` clause. One panel, because the
 * alternative is what the builder used to do: a panel per level, opened underneath the row, one at a
 * time, with the row itself pushed off screen by the time you reached the fourth.
 *
 * Depth is navigation. [steps] says where in the row's operand tree the editor is pointed;
 * [onSelect] moves it. Nothing expands.
 *
 * Every edit calls [onDslChange] with freshly generated rule text, because the Builder's contract is
 * that the file is regenerated on every keystroke — see `BuilderToRuleDsl`.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun BuilderInspector(
    state: BuilderEditorState,
    anchor: InspectorAnchor,
    steps: List<SelectionStep>,
    fields: BuilderCatalog,
    actions: List<CatalogActionInfo>,
    onSelect: (List<SelectionStep>) -> Unit,
    onSelectNode: (String) -> Unit,
    onDslChange: (String) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val target = resolve(state = state, anchor = anchor, steps = steps, catalog = fields)

    val emit = { emitEdit(state = state, anchor = anchor, onDslChange = onDslChange) }

    // No scroll and no padding of its own: the editor opens under the row in the outline, whose C-16 frame
    // pads it and which already scrolls — a vertical scroll inside a vertical scroll has no height to measure
    // against. A caller that hosts it in a panel of its own adds both there.
    // A keyed sum's row is read in its own view (C-21): a source opens its detail editor alone — the trail
    // already names where it sits — and the expression outline would repeat the view.
    val row = comparisonRowOf(state = state, anchor = anchor)
    val keyed = row?.let { leaf -> ExpressionShapes.keyedSums(left = leaf.inner.left, right = leaf.inner.right) }
        .orEmpty()
    val joinInput = joinInputEditorShown(
        state = state, anchor = anchor, steps = steps, onSelect = onSelect, onEdited = emit, onMessage = onMessage,
    )
    if (joinInput) return
    val keyedSource = ExpressionShapes.selectedSource(views = keyed, steps = steps)
    if (row != null && keyedSource != null && target is SelectionTarget.Operand) {
        SourceDetailEditor(
            selected = keyedSource,
            comparison = row.inner,
            negated = row.negated,
            steps = steps,
            ruleId = state.ruleId,
            fields = target.scope.catalog,
            write = target.write,
            onEdited = emit,
        )
        return
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (steps.isNotEmpty()) {
            InspectorTrail(state = state, anchor = anchor, steps = steps, fields = fields, onSelect = onSelect)
        }

        if (target == null) {
            InspectorNote(
                text = "That selection no longer exists — it was edited away. Pick a row to carry on.",
                warning = true,
            )
            return@Column
        }

        TargetEditor(
            target = target,
            state = state,
            fields = fields,
            actions = actions,
            steps = steps,
            onEdited = emit,
            onSelect = onSelect,
            onSelectNode = onSelectNode,
            onMessage = onMessage,
        )

        StatementJoins(
            state = state, anchor = anchor, steps = steps, onSelect = onSelect, onEdited = emit, onMessage = onMessage,
        )
        if (anchor is InspectorAnchor.Condition && keyed.isEmpty()) {
            ExpressionOutline(
                state = state,
                anchorId = anchor.conditionId,
                steps = steps,
                onNavigate = onSelect,
            )
        }
    }
}

/**
 * Dispatches to the editor for whatever the selection resolved to.
 *
 * Split in two along the line the selection itself draws: a *row* target is anchored and mutable in
 * place, while a *leaf* target came out of the walk with a setter attached.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun TargetEditor(
    target: SelectionTarget,
    state: BuilderEditorState,
    fields: BuilderCatalog,
    actions: List<CatalogActionInfo>,
    steps: List<SelectionStep>,
    onEdited: () -> Unit,
    onSelect: (List<SelectionStep>) -> Unit,
    onSelectNode: (String) -> Unit,
    onMessage: (String) -> Unit,
) {
    val drill: (SelectionStep) -> Unit = { step -> onSelect(steps + step) }
    when (target) {
        is SelectionTarget.Condition -> ConditionEditor(
            condition = target.condition,
            state = state,
            fields = fields,
            onEdited = onEdited,
            onSelect = { next -> onSelect(steps + next) },
            onMessage = onMessage,
        )

        is SelectionTarget.Comparison -> ComparisonTargetEditor(
            comparison = target.comparison,
            state = state,
            fields = fields,
            onEdited = onEdited,
            onSelect = { next -> onSelect(steps + next) },
            onMessage = onMessage,
        )

        is SelectionTarget.Group -> GroupEditor(
            group = target.group,
            state = state,
            onEdited = onEdited,
            onSelectNode = onSelectNode,
            onMessage = onMessage,
        )

        is SelectionTarget.Action -> ActionEditor(
            action = target.action,
            actions = actions,
            fields = fields,
            state = state,
            onEdited = onEdited,
            onDrill = drill,
            onMessage = onMessage,
        )

        is SelectionTarget.Assignment -> AssignmentEditor(
            assignment = target.assignment,
            fields = fields,
            state = state,
            onEdited = onEdited,
            onDrill = drill,
            onMessage = onMessage,
        )

        // A leaf carries the catalog its own names resolve against — the element's inside a `where` —
        // so it deliberately does not take the ambient `fields`.
        else -> LeafTargetEditor(
            target = target,
            steps = steps,
            onEdited = onEdited,
            onSelect = onSelect,
        )
    }
}

/** The targets the selection walk returns with a setter: an operand, a segment, a filter, an extract. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun LeafTargetEditor(
    target: SelectionTarget,
    steps: List<SelectionStep>,
    onEdited: () -> Unit,
    onSelect: (List<SelectionStep>) -> Unit,
) {
    val drill: (SelectionStep) -> Unit = { step -> onSelect(steps + step) }
    when (target) {
        is SelectionTarget.Operand -> OperandEditor(
            operand = target.operand,
            fields = target.scope.catalog,
            write = target.write,
            onEdited = onEdited,
            onDrill = drill,
            // A path inside this operand starts at its own root, so the filter of its segment at
            // `depth` is two steps down from here.
            onDrillFilter = { depth, index ->
                onSelect(steps + SelectionStep.Segment(index = depth) + SelectionStep.Filter(index = index))
            },
        )

        is SelectionTarget.Segment -> SegmentEditor(
            segment = target.segment,
            write = target.write,
            scope = target.scope,
            onEdited = onEdited,
            // The selection already ends at this segment, so only the filter step is appended.
            onDrillFilter = { _, index -> onSelect(steps + SelectionStep.Filter(index = index)) },
        )

        is SelectionTarget.Filter -> FilterEditor(
            filter = target.filter,
            write = target.write,
            onEdited = onEdited,
            onDrill = { more -> onSelect(steps + more) },
            // A part's own editor writes back only its comparison, so new parts are added in the whole filter.
            canAddParts = steps.lastOrNull() is SelectionStep.Filter,
        )

        is SelectionTarget.Extraction -> ExtractionEditor(
            extraction = target.extraction,
            fields = target.scope.catalog,
            write = target.write,
            onEdited = onEdited,
        )

        else -> InspectorNote(text = "Nothing to edit here.")
    }
}

/**
 * One path segment on its own, reached by drilling from a path.
 *
 * The same card the path list renders, so a segment looks the same whether it is read in place or
 * opened on its own.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun SegmentEditor(
    segment: BuilderPathStep,
    write: (BuilderPathStep) -> Unit,
    scope: ResolutionScope,
    onEdited: () -> Unit,
    onDrillFilter: (depth: Int, filterIndex: Int) -> Unit,
) {
    DslEcho(text = OperandText.pathToDsl(path = listOf(segment)))
    PathSteps(
        path = listOf(segment),
        fields = scope.catalog,
        onPathChanged = { updated ->
            updated.firstOrNull()?.let { first ->
                write(first)
                onEdited()
            }
        },
        onDrillFilter = onDrillFilter,
        // The segments in front of this one, so the card resolves at its real depth rather than
        // against the schema's top-level fields.
        prefix = scope.prefix,
        // `write` replaces this one step; an appended segment would be dropped on the way back.
        canAppend = false,
    )
}

/**
 * One `where` restriction: a comparison one level down, so its sides are operands too — or, with `and`/`or`/`not`,
 * its parts ([FilterPartsEditor]).
 */
@Suppress("FunctionNaming")
@Composable
private fun FilterEditor(
    filter: BuilderFilter,
    write: (BuilderFilter) -> Unit,
    onEdited: () -> Unit,
    onDrill: (List<SelectionStep>) -> Unit,
    canAddParts: Boolean,
) {
    if (filter.parts.isNotEmpty()) {
        FilterPartsEditor(filter = filter, write = write, onEdited = onEdited, onDrill = onDrill)
        return
    }

    fun update(value: BuilderFilter) {
        write(value)
        onEdited()
    }

    DslEcho(text = "[ ${OperandText.filterToDsl(filter = filter)} ]")

    InspectorSection(title = "Left")
    OperandCard(
        operand = filter.left,
        onDrill = { onDrill(listOf(SelectionStep.Left)) },
        label = "a member of the element — or a document field, which the element shadows",
    )
    InspectorField(label = "Operator") {
        InspectorOptions(
            options = OperatorOptions.FILTER_OPERATORS,
            selected = filter.operator,
            onSelect = { selected -> update(OperandRules.withFilterOperator(filter = filter, operator = selected)) },
        )
    }
    InspectorSection(title = "Right")
    OperandCard(
        operand = filter.right,
        onDrill = { onDrill(listOf(SelectionStep.Right)) },
        label = if (filter.operator == OperatorOptions.IN) {
            "a written-out list, or the bare name of another field — a bare name stays a membership " +
                "test rather than becoming text"
        } else {
            null
        },
    )
    InspectorToggle(
        label = "ignoreCase",
        checked = filter.ignoreCase,
        // A read flag on another operator stays clearable.
        enabled = filter.ignoreCase || OperandRules.filterSupportsIgnoreCase(operator = filter.operator),
        onCheckedChange = { value -> update(filter.copy(ignoreCase = value)) },
        hint = "compare text without regard to case; only with == and !=",
    )
    if (canAddParts) {
        AddFilterPart(filter = filter, update = ::update)
    }
}

/** What the selection is anchored on — a row, or a statement in one branch. */
sealed interface InspectorAnchor {
    /** A condition row, by id. */
    data class Condition(val conditionId: String) : InspectorAnchor

    /** An action or assignment row of one branch. */
    data class Statement(val branch: RuleBranch, val statementId: String) : InspectorAnchor
}

private fun resolve(
    state: BuilderEditorState,
    anchor: InspectorAnchor,
    steps: List<SelectionStep>,
    catalog: BuilderCatalog = BuilderCatalog.Empty,
): SelectionTarget? {
    return when (anchor) {
        is InspectorAnchor.Condition -> SelectionResolver.resolveCondition(
            state = state,
            conditionId = anchor.conditionId,
            steps = steps,
            catalog = catalog,
        )

        is InspectorAnchor.Statement -> SelectionResolver.resolveStatement(
            state = state,
            branch = anchor.branch,
            statementId = anchor.statementId,
            steps = steps,
            catalog = catalog,
        )
    }
}

private fun anchorLabel(state: BuilderEditorState, anchor: InspectorAnchor): String {
    val target = resolve(state = state, anchor = anchor, steps = emptyList())
    return when (target) {
        is SelectionTarget.Condition -> target.condition.field.ifBlank { "condition" }
        is SelectionTarget.Comparison -> "comparison"
        is SelectionTarget.Group -> "( group )"
        is SelectionTarget.Action -> target.action.name.ifBlank { "action" }
        is SelectionTarget.Assignment -> target.assignment.name.ifBlank { "assignment" }
        else -> "row"
    }
}

private fun emitEdit(state: BuilderEditorState, anchor: InspectorAnchor, onDslChange: (String) -> Unit) {
    // Re-derive the row's form first: an operand edit can have made a comparison expressible as a
    // simple condition, and the two must never disagree with the text.
    if (anchor is InspectorAnchor.Condition) {
        RowForm.normalizeRow(state = state, rowId = anchor.conditionId)
    }
    BuilderToRuleDsl.generate(state = state)?.let(onDslChange)
}

private fun comparisonRowOf(state: BuilderEditorState, anchor: InspectorAnchor): MutableConditionNode.ComparisonLeaf? {
    val condition = anchor as? InspectorAnchor.Condition ?: return null
    return SelectionResolver.findNode(nodes = state.conditionNodes, id = condition.conditionId)
        as? MutableConditionNode.ComparisonLeaf
}

@Suppress("FunctionNaming")
@Composable
private fun InspectorTrail(
    state: BuilderEditorState,
    anchor: InspectorAnchor,
    steps: List<SelectionStep>,
    fields: BuilderCatalog,
    onSelect: (List<SelectionStep>) -> Unit,
) {
    SelectionTrail(
        anchorLabel = anchorLabel(state = state, anchor = anchor),
        steps = steps,
        labelAt = { index ->
            stepLabel(
                step = steps[index],
                target = resolve(state = state, anchor = anchor, steps = steps.take(n = index + 1), catalog = fields),
            )
        },
        onNavigate = onSelect,
    )
    SectionDivider()
}

/** A keyed-sum row (C-21) edits only its comparison here; its sums are edited in their own view. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun ComparisonTargetEditor(
    comparison: MutableBuilderComparison,
    state: BuilderEditorState,
    fields: BuilderCatalog,
    onEdited: () -> Unit,
    onSelect: (List<SelectionStep>) -> Unit,
    onMessage: (String) -> Unit,
) {
    val keyed = ExpressionShapes.keyedSums(left = comparison.left, right = comparison.right)
    if (keyed.isNotEmpty()) {
        KeyedComparisonEditor(comparison = comparison, views = keyed, onEdited = onEdited, onMessage = onMessage)
        return
    }
    ComparisonEditor(
        comparison = comparison,
        state = state,
        fields = fields,
        onEdited = onEdited,
        onSelect = onSelect,
        onMessage = onMessage,
    )
}
