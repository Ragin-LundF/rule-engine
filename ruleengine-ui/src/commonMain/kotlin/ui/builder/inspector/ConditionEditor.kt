package ui.builder.inspector

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ui.builder.BuilderToRuleDsl
import ui.builder.OperandRules
import ui.builder.OperandText
import ui.builder.OperatorOptions
import ui.builder.RowForm
import ui.builder.code.LocalCodeSupport
import ui.builder.components.dropdown.DropdownSelector
import ui.builder.components.editor.TypedValueEditor
import ui.builder.components.row.removeCondition
import ui.builder.components.row.ungroupOrRefuse
import ui.builder.model.BuilderOperand
import ui.builder.model.LiteralKind
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.CatalogFieldInfo
import ui.builder.model.catalog.fieldAtPath
import ui.builder.model.catalog.scalarPaths
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableBuilderComparison
import ui.builder.model.mutable.MutableBuilderCondition
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.selection.SelectionStep
import ui.builder.selection.SideTypes
import ui.components.SecondaryButton
import ui.components.TinyButton
import ui.components.ToggleButton
import ui.theme.dimens.ControlDimens

/**
 * C-16: the editor for one condition row — simple or computed. Fields on one line (Left value, Operator,
 * "Right value · DSL"), then NOT, ignoreCase, "Expression options…" and "Remove condition".
 *
 * There is no "make it a comparison" button here, and no way back either, because neither is a thing
 * the author does: they pick what a *side* is (under "Expression options…"), and the row's DSL form
 * follows. `RowForm` states that rule; this renders it.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun ConditionEditor(
    condition: MutableBuilderCondition,
    state: BuilderEditorState,
    fields: BuilderCatalog,
    onEdited: () -> Unit,
    onSelect: (List<SelectionStep>) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scalarFields = fields.scalarPaths()
    // Exact match first, then a resolution. The two differ for a spelling `scalarPaths` does not
    // enumerate but the engine accepts — an alias standing in for the last segment of a dotted path,
    // `reports.income.SPENDING_TO_INCOME_RATIO`. Falling through to "text" there gave the row the
    // wrong operator list and marked a declared field as one the schema does not have.
    val fieldInfo = scalarFields.firstOrNull { it.id == condition.field }
        ?: fields.fieldAtPath(segments = condition.field.split(PATH_SEPARATOR))
    val fieldType = fieldInfo?.type ?: "text"
    val blocked = RowForm.blockedPromotion(condition = condition)
    var expressionOptions by remember(condition.id) { mutableStateOf(value = false) }

    fun promote(kind: OperandRules.OperandKind, side: SelectionStep) {
        promoteSide(
            condition = condition,
            state = state,
            fields = fields,
            kind = kind,
            side = side,
            onEdited = onEdited,
            onSelect = onSelect,
            onMessage = onMessage,
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP),
    ) {
        SimpleFieldsRow(
            condition = condition,
            scalarFields = scalarFields,
            fieldInfo = fieldInfo,
            fieldType = fieldType,
            onEdited = onEdited,
        )
        val textish = OperatorOptions.isTextType(fieldType = fieldType) || fieldType == "string_set"
        EditorOptionsRow(
            negated = condition.negated,
            onNegatedChange = { value ->
                condition.negated = value
                onEdited()
            },
            ignoreCase = condition.ignoreCase,
            ignoreCaseReason = if (textish) {
                null
            } else {
                "Only meaningful on text — folding case leaves a $fieldType untouched."
            },
            onIgnoreCaseChange = { value ->
                condition.ignoreCase = value
                onEdited()
            },
            expressionOptions = expressionOptions,
            onExpressionOptions = { expressionOptions = !expressionOptions },
            onRemove = {
                removeCondition(state = state, id = condition.id, onEdited = onEdited, onMessage = onMessage)
            },
        )
        if (expressionOptions) {
            ExpressionKinds(
                left = OperandRules.OperandKind.FIELD,
                right = if (condition.valueKind == LiteralKind.RAW) null else OperandRules.OperandKind.VALUE,
                disabledReason = blocked,
                onSelect = ::promote,
            )
        }
    }
}

/**
 * The paths offered for a row, with the author's own spelling kept when it is one the enumeration does
 * not produce but the engine resolves. Without it a legal path is shown as an off-list value.
 */
private fun fieldOptions(scalarFields: List<CatalogFieldInfo>, selected: String): List<String> {
    val ids = scalarFields.map { field -> field.id }
    return if (selected.isBlank() || selected in ids) ids else ids + selected
}

/** How a dotted path is spelled, both in the DSL and in a flat schema key. */
private const val PATH_SEPARATOR: Char = '.'

/** A simple condition's Left value, Operator and Right value. */
@Suppress("FunctionNaming")
@Composable
private fun SimpleFieldsRow(
    condition: MutableBuilderCondition,
    scalarFields: List<CatalogFieldInfo>,
    fieldInfo: CatalogFieldInfo?,
    fieldType: String,
    onEdited: () -> Unit,
) {
    EditorFieldsRow { slot ->
        LeftValueField(condition = condition, scalarFields = scalarFields, slot = slot, onEdited = onEdited)
        OperatorField(
            condition = condition,
            fieldInfo = fieldInfo,
            fieldType = fieldType,
            slot = slot,
            onEdited = onEdited,
        )
        RightValueField(
            condition = condition,
            fieldInfo = fieldInfo,
            fieldType = fieldType,
            slot = slot,
            onEdited = onEdited,
        )
    }
}

/** Where [EditorFieldsRow] puts one field: its modifier for a value or the operator, and its label lines. */
private class FieldSlot(val value: Modifier, val operator: Modifier, val labelLines: Int)

/**
 * C-16's first row: the three labelled fields side by side, the operator narrower than the two values. Narrower
 * than [ControlDimens.EDITOR_FIELDS_MIN_WIDTH] (the side Inspector) they stack, each at full width, so no label
 * breaks inside a word and no select shrinks to "mo…".
 */
@Suppress("FunctionNaming")
@Composable
private fun EditorFieldsRow(content: @Composable (FieldSlot) -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth < ControlDimens.EDITOR_FIELDS_MIN_WIDTH) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP),
            ) {
                content(FieldSlot(value = Modifier.fillMaxWidth(), operator = Modifier.fillMaxWidth(), labelLines = 1))
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
            ) {
                content(
                    FieldSlot(
                        value = Modifier.weight(weight = VALUE_WEIGHT),
                        operator = Modifier.weight(weight = OPERATOR_WEIGHT),
                        labelLines = SIDE_BY_SIDE_LABEL_LINES,
                    ),
                )
            }
        }
    }
}

/** The left side of a simple condition: the field it names. */
@Suppress("FunctionNaming")
@Composable
private fun LeftValueField(
    condition: MutableBuilderCondition,
    scalarFields: List<CatalogFieldInfo>,
    slot: FieldSlot,
    onEdited: () -> Unit,
) {
    InspectorField(
        label = "Left value",
        hint = "${scalarFields.size} comparable paths",
        modifier = slot.value,
        labelLines = slot.labelLines,
    ) {
        DropdownSelector(
            label = "Left value",
            selected = condition.field,
            options = fieldOptions(scalarFields = scalarFields, selected = condition.field),
            onSelected = { selected ->
                condition.field = selected
                val chosen = scalarFields.firstOrNull { it.id == selected }
                condition.valueType = chosen?.type
                val allowed = OperatorOptions.forCatalogField(
                    fieldId = selected,
                    fieldType = chosen?.type ?: "text",
                    schemaOperators = chosen?.operators ?: emptyList(),
                )
                if (condition.operator !in allowed) {
                    condition.operator = allowed.firstOrNull() ?: condition.operator
                }
                onEdited()
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The right side of a simple condition: the typed value, or the code-only note for a list kept as written. */
@Suppress("FunctionNaming")
@Composable
private fun RightValueField(
    condition: MutableBuilderCondition,
    fieldInfo: CatalogFieldInfo?,
    fieldType: String,
    slot: FieldSlot,
    onEdited: () -> Unit,
) {
    InspectorField(
        label = "Right value · DSL",
        hint = fieldInfo?.format?.ifBlank { null },
        modifier = slot.value,
        labelLines = slot.labelLines,
    ) {
        if (condition.valueKind == LiteralKind.RAW) {
            CodeListEditor(condition = condition, onEdited = onEdited)
            return@InspectorField
        }
        TypedValueEditor(
            condition = condition,
            onChanged = {
                condition.valueType = fieldInfo?.type
                onEdited()
            },
            fieldType = fieldType,
            valueHint = fieldInfo?.format.orEmpty(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A list the row cannot hold, edited as code and read back as the value of this very condition. */
@Suppress("FunctionNaming")
@Composable
private fun CodeListEditor(condition: MutableBuilderCondition, onEdited: () -> Unit) {
    val support = LocalCodeSupport.current
    CodeTextEditor(
        text = condition.value,
        reason = RowForm.CODE_ONLY_LIST_REASON,
        read = { draft -> support.readConditionValue(condition.field, condition.operator, draft) },
        onRead = { value ->
            if (value != condition.value) {
                condition.writeCode(text = value)
                onEdited()
            }
        },
        label = null,
    )
}

/** The operator select, always including the one the row actually has. */
@Suppress("FunctionNaming")
@Composable
private fun OperatorField(
    condition: MutableBuilderCondition,
    fieldInfo: CatalogFieldInfo?,
    fieldType: String,
    slot: FieldSlot,
    onEdited: () -> Unit,
) {
    val allowed = OperatorOptions.forCatalogField(
        fieldId = condition.field,
        fieldType = fieldType,
        schemaOperators = fieldInfo?.operators ?: emptyList(),
    )
    // A row can legitimately carry a symbolic operator the type's named list does not include — it
    // arrived from a comparison. Dropping it from the list would show nothing as selected.
    val shown = if (condition.operator in allowed || condition.operator.isBlank()) {
        allowed
    } else {
        allowed + condition.operator
    }
    OperatorSelect(
        options = shown,
        selected = condition.operator,
        hint = "what a $fieldType allows",
        slot = slot,
        onSelect = { selected ->
            condition.operator = selected
            onEdited()
        },
    )
}

/** The "Operator" field of both row editors. */
@Suppress("FunctionNaming")
@Composable
private fun OperatorSelect(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    slot: FieldSlot,
    hint: String? = null,
) {
    InspectorField(
        label = "Operator",
        hint = hint,
        modifier = slot.operator,
        labelLines = slot.labelLines,
    ) {
        DropdownSelector(
            label = "Operator",
            selected = selected,
            options = options,
            onSelected = onSelect,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * C-16's second row: the NOT toggle, `ignoreCase` (disabled where it changes nothing, the reason in a note under
 * the row), "Expression options…", and "Remove condition" at the end.
 */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun EditorOptionsRow(
    negated: Boolean,
    onNegatedChange: (Boolean) -> Unit,
    ignoreCase: Boolean,
    ignoreCaseReason: String?,
    onIgnoreCaseChange: (Boolean) -> Unit,
    expressionOptions: Boolean,
    onExpressionOptions: () -> Unit,
    onRemove: () -> Unit,
) {
    // Wraps in the side Inspector instead of cutting "Expression options…" off.
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        ToggleButton(label = "NOT", checked = negated, onCheckedChange = onNegatedChange)
        ToggleButton(
            label = "ignoreCase",
            checked = ignoreCase,
            // A read flag stays clearable.
            enabled = ignoreCase || ignoreCaseReason == null,
            disabledReason = ignoreCaseReason,
            onCheckedChange = onIgnoreCaseChange,
        )
        TinyButton(
            text = if (expressionOptions) "Hide expression options" else "Expression options…",
            onClick = onExpressionOptions,
        )
        Spacer(modifier = Modifier.weight(weight = 1f))
        SecondaryButton(text = "Remove condition", onClick = onRemove, flat = true, danger = true)
    }
    // Visible, not only in the tooltip: a disabled button takes no keyboard focus, so a tooltip alone hides it.
    ignoreCaseReason?.let { reason -> InspectorNote(text = "ignoreCase: $reason") }
}

/**
 * "Expression options…": what each side is. Picking a computed kind turns a simple condition into a
 * comparison; a null side is one that cannot be switched (code-only text).
 */
@Suppress("FunctionNaming")
@Composable
private fun ExpressionKinds(
    left: OperandRules.OperandKind?,
    right: OperandRules.OperandKind?,
    onSelect: (OperandRules.OperandKind, SelectionStep) -> Unit,
    disabledReason: String? = null,
) {
    EditorFieldsRow { slot ->
        left?.let { kind ->
            InspectorField(label = "Left value is", modifier = slot.value) {
                OperandKindPicker(
                    current = kind,
                    disabledReason = disabledReason,
                    onSelect = { picked -> onSelect(picked, SelectionStep.Left) },
                )
            }
        }
        right?.let { kind ->
            InspectorField(label = "Right value is", modifier = slot.value) {
                OperandKindPicker(
                    current = kind,
                    disabledReason = disabledReason,
                    onSelect = { picked -> onSelect(picked, SelectionStep.Right) },
                )
            }
        }
    }
}

/**
 * C-16 for a comparison row: two operand cards around a symbolic operator.
 *
 * The row goes back to a simple condition on its own once both sides are plain again — `RowForm`
 * re-derives after every operand edit — so there is nothing to press for that either.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun ComparisonEditor(
    comparison: MutableBuilderComparison,
    state: BuilderEditorState,
    fields: BuilderCatalog,
    onEdited: () -> Unit,
    onSelect: (List<SelectionStep>) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expressionOptions by remember(comparison.id) { mutableStateOf(value = false) }

    fun setSide(side: SelectionStep, value: BuilderOperand) {
        if (side == SelectionStep.Left) comparison.left = value else comparison.right = value
        SideTypes.retype(comparison = comparison, catalog = fields)
        onEdited()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP),
    ) {
        ComparisonFieldsRow(comparison = comparison, fields = fields, onEdited = onEdited, onSelect = onSelect)
        val ignoreCaseAllowed = OperandRules.supportsIgnoreCase(
            left = comparison.left,
            right = comparison.right,
            fields = fields,
        )
        EditorOptionsRow(
            negated = comparison.negated,
            onNegatedChange = { value ->
                comparison.negated = value
                onEdited()
            },
            ignoreCase = comparison.ignoreCase,
            ignoreCaseReason = if (ignoreCaseAllowed) {
                null
            } else {
                "Only for text: a number, a boolean or a list has no case."
            },
            onIgnoreCaseChange = { value ->
                comparison.ignoreCase = value
                onEdited()
            },
            expressionOptions = expressionOptions,
            onExpressionOptions = { expressionOptions = !expressionOptions },
            onRemove = {
                removeCondition(state = state, id = comparison.id, onEdited = onEdited, onMessage = onMessage)
            },
        )
        if (expressionOptions) {
            ExpressionKinds(
                left = OperandRules.kindOf(operand = comparison.left),
                right = OperandRules.kindOf(operand = comparison.right),
                onSelect = { kind, side ->
                    val previous = if (side == SelectionStep.Left) comparison.left else comparison.right
                    setSide(
                        side = side,
                        value = OperandRules.defaultOperand(kind = kind, fields = fields, previous = previous),
                    )
                    onSelect(listOf(side))
                },
            )
            InspectorNote(
                text = "Symbolic spellings only: a computed operand takes the value-expression path, and a " +
                    "named operator there would be read as a plain field comparison. Make the left a plain " +
                    "Field and the right a plain Value and this row becomes a simple condition again.",
            )
        }
    }
}

/** A comparison's fields: each side as a card that drills into it, the symbolic operator between. */
@Suppress("FunctionNaming")
@Composable
private fun ComparisonFieldsRow(
    comparison: MutableBuilderComparison,
    fields: BuilderCatalog,
    onEdited: () -> Unit,
    onSelect: (List<SelectionStep>) -> Unit,
) {
    EditorFieldsRow { slot ->
        InspectorField(label = "Left value", modifier = slot.value) {
            OperandCard(
                operand = comparison.left,
                onDrill = { onSelect(listOf(SelectionStep.Left)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        OperatorSelect(
            options = OperandRules.operatorsFor(left = comparison.left, right = comparison.right, fields = fields),
            selected = comparison.operator,
            onSelect = { selected ->
                comparison.operator = selected
                onEdited()
            },
            slot = slot,
        )
        InspectorField(label = "Right value · DSL", modifier = slot.value) {
            OperandCard(
                operand = comparison.right,
                onDrill = { onSelect(listOf(SelectionStep.Right)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Share of the fields row for a value; the operator takes [OPERATOR_WEIGHT] (`select` is narrower in C-16). */
private const val VALUE_WEIGHT: Float = 1f

private const val OPERATOR_WEIGHT: Float = 0.6f

/** A simple condition's three fields all carry hints; two lines each keeps their controls level. */
private const val SIDE_BY_SIDE_LABEL_LINES: Int = 2

/** A parenthesised group: how it joins, whether it is negated, and what is inside it. */
@Suppress("FunctionNaming")
@Composable
internal fun GroupEditor(
    group: MutableConditionNode.Group,
    state: BuilderEditorState,
    onEdited: () -> Unit,
    onSelectNode: (String) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        InspectorField(label = "Join to the row above") {
            InspectorOptions(
                options = listOf("and", "or"),
                selected = group.joinToPrevious.ifBlank { "and" },
                onSelect = { selected ->
                    group.joinToPrevious = selected
                    onEdited()
                },
            )
        }
        InspectorToggle(
            label = "not",
            checked = group.negated,
            onCheckedChange = { value ->
                group.negated = value
                onEdited()
            },
            hint = "negate the whole group",
        )
        InspectorSection(title = "${group.nodes.size} conditions inside")
        group.nodes.forEach { node ->
            InspectorLine(
                text = nodeSummary(node = node),
                selected = false,
                onClick = { onSelectNode(node.id) },
            )
        }
        InspectorActions {
            TinyButton(
                text = "Ungroup",
                onClick = {
                    ungroupOrRefuse(state = state, groupId = group.id, onEdited = onEdited, onMessage = onMessage)
                },
            )
            TinyButton(
                text = "+ condition inside",
                onClick = {
                    state.addConditionInside(groupId = group.id)
                    onEdited()
                },
            )
        }
        if (group.nodes.isEmpty()) {
            InspectorNote(
                text = "An empty group renders as () and does not parse — it is dropped when its last " +
                    "row goes.",
                warning = true,
            )
        }
    }
}

/**
 * Switches a side of a simple condition to a computed kind, promoting the row.
 *
 * Refuses — with the reason — when the operator has no value-expression spelling, rather than
 * reinterpreting it. `equals` is the one that converts silently, because `==` means the same thing.
 */
@Suppress("LongParameterList")
private fun promoteSide(
    condition: MutableBuilderCondition,
    state: BuilderEditorState,
    fields: BuilderCatalog,
    kind: OperandRules.OperandKind,
    side: SelectionStep,
    onEdited: () -> Unit,
    onSelect: (List<SelectionStep>) -> Unit,
    onMessage: (String) -> Unit,
) {
    val staysSimple = (side == SelectionStep.Left && kind == OperandRules.OperandKind.FIELD) ||
        (side == SelectionStep.Right && kind == OperandRules.OperandKind.VALUE)
    if (staysSimple) {
        return
    }
    val blocked = RowForm.blockedPromotion(condition = condition)
    if (blocked != null) {
        onMessage(blocked)
        return
    }
    val comparison = RowForm.toComparison(condition = condition)
    val previous = if (side == SelectionStep.Left) comparison.left else comparison.right
    val replacement = OperandRules.defaultOperand(kind = kind, fields = fields, previous = previous)
    if (side == SelectionStep.Left) {
        comparison.left = replacement
    } else {
        comparison.right = replacement
    }
    SideTypes.retype(comparison = comparison, catalog = fields)
    val replaced = state.replaceNode(
        id = condition.id,
        replacement = MutableConditionNode.ComparisonLeaf(inner = comparison),
    )
    if (replaced) {
        onEdited()
        onSelect(listOf(side))
    }
}

private fun nodeSummary(node: MutableConditionNode): String {
    return when (node) {
        is MutableConditionNode.Leaf -> BuilderToRuleDsl.renderConditionLine(cond = node.inner)

        is MutableConditionNode.ComparisonLeaf -> if (BuilderToRuleDsl.isBarePredicate(comparison = node.inner)) {
            OperandText.toLabel(operand = node.inner.left)
        } else {
            OperandText.toLabel(operand = node.inner.left) + " ${node.inner.operator} " +
                OperandText.toLabel(operand = node.inner.right)
        }

        is MutableConditionNode.Group -> "( ${node.nodes.size} conditions )"
    }
}
