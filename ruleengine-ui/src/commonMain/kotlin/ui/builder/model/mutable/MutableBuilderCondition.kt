package ui.builder.model.mutable

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import ui.builder.model.BuilderConditionNode
import ui.builder.model.BuilderOperand
import ui.builder.model.LiteralKind
import ui.builder.model.kindsAsRead

/**
 * Mutable editor state for a single condition row in Builder mode.
 * Changes here are reflected back to DSL text via [BuilderToRuleDsl].
 */
class MutableBuilderCondition(
    val id: String,
    field: String,
    operator: String,
    value: String,
    valueKind: LiteralKind? = null,
    valueTo: String = "",
    listItems: List<String> = emptyList(),
    listItemKinds: List<LiteralKind?> = emptyList(),
    valueType: String? = null,
    ignoreCase: Boolean = false,
    negated: Boolean = false,
    joinToPrevious: String = "",
) {
    var field by mutableStateOf(value = field)
    var operator by mutableStateOf(value = operator)
    var value by mutableStateOf(value = value)

    private val readValue: String = value
    private val readValueKind: LiteralKind? = valueKind

    /**
     * The declared type of [field], set by the editor; a typed value and typed list items (those without a
     * kind) are written by it (OQ-7, see `OperandText.typedKind`). Null when unknown: the writer guesses.
     */
    var valueType: String? by mutableStateOf(value = valueType)

    /**
     * The kind [value] was read with, as long as it still holds the text it was read with. Once the
     * author types a different value it is null, and the writer goes by [valueType].
     */
    val valueKind: LiteralKind?
        get() {
            if (codeValue != null && value == codeValue) return LiteralKind.RAW
            return readValueKind?.takeIf { value == readValue }
        }

    /** The last value written by [writeCode]; it keeps its kind as long as [value] still holds it. */
    private var codeValue: String? = null

    /** Sets [value] to [text] kept as code: written verbatim, as a list read from the file is (OQ-8). */
    fun writeCode(text: String) {
        codeValue = text
        value = text
    }

    /** Second value used only when operator is "between". */
    var valueTo by mutableStateOf(value = valueTo)

    /** List items used only when operator is "in" / "containsAny" / "containsAll". */
    val listItems: SnapshotStateList<String> = listItems.toMutableStateList()

    private val readListItems: List<BuilderOperand.Literal> = listItems.mapIndexed { index, text ->
        BuilderOperand.Literal(text = text, kind = listItemKinds.getOrNull(index))
    }

    /** The kind each of [listItems] was read with; null for an item typed or edited since (see [kindsAsRead]). */
    val listItemKinds: List<LiteralKind?>
        get() = kindsAsRead(items = listItems, read = readListItems)

    /** Case-insensitive comparison; only meaningful for text and string-set operators. */
    var ignoreCase by mutableStateOf(value = ignoreCase)

    /** Renders as `not <condition>` when true. */
    var negated by mutableStateOf(value = negated)

    /** Join word (`and` or `or`) placed before this condition in the generated DSL. */
    var joinToPrevious by mutableStateOf(value = joinToPrevious)

    fun toImmutable(): BuilderConditionNode.Condition = BuilderConditionNode.Condition(
        nodeId = id,
        field = field,
        operator = operator,
        value = value,
        valueKind = valueKind,
        valueTo = valueTo,
        listItems = listItems.toList(),
        listItemKinds = listItemKinds,
        valueType = valueType,
        ignoreCase = ignoreCase,
        negated = negated,
        joinToPrevious = joinToPrevious,
    )
}
