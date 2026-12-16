package ui.builder.model

import ui.builder.OperandText
import ui.builder.model.selection.SelectionStep

/**
 * A single `[left op right]` restriction applied to the step it belongs to.
 *
 * Both sides are [BuilderOperand]s, the same shape a comparison row uses one level up. A filter *is*
 * a comparison — the engine compiles it to the same `ComparisonCompiledExpression` — so holding its
 * left side as a plain field name is what used to lock `orders[count(items) > 2]` out of the Builder.
 *
 * The three shapes a right-hand side can take fall out of the operand kinds rather than needing
 * fields of their own: a plain literal is a [BuilderOperand.Literal], a written-out list is a
 * [BuilderOperand.ListLiteral], and the name of another field or a variable —
 * `[customerId in priorityCustomerIds]`, which must be emitted unquoted or it becomes a text
 * comparison that never matches — is a [BuilderOperand.FieldRef].
 *
 * A filter with `and`, `or` or `not` (`[a == 1 and (b == 2 or not c == 3)]`) is its [parts] instead: the
 * same joins, negation and groups a rule's condition rows use, with comparisons as leaves. Build one
 * with [compoundFilter]; its single-comparison fields are then unused placeholders.
 */
data class BuilderFilter(
    val left: BuilderOperand,
    val operator: String,
    val right: BuilderOperand,
    val ignoreCase: Boolean = false,
    val parts: List<BuilderConditionNode> = emptyList(),
)

/**
 * A filter made of [parts], each numbered by its position (`f0`, `f1.0`, …).
 *
 * Positional ids make two filters equal exactly when their trees are, which is what the keyed view's typed
 * comparison of sources relies on; and every edit goes through here, so ids never depend on edit history.
 */
fun compoundFilter(parts: List<BuilderConditionNode>): BuilderFilter {
    return BuilderFilter(
        left = BuilderOperand.Literal(text = ""),
        operator = "",
        right = BuilderOperand.Literal(text = ""),
        parts = numbered(nodes = parts, prefix = "f"),
    )
}

private fun numbered(nodes: List<BuilderConditionNode>, prefix: String): List<BuilderConditionNode> {
    return nodes.mapIndexed { index, node ->
        val id = "$prefix$index"
        when (node) {
            is BuilderConditionNode.Condition -> node.copy(nodeId = id)
            is BuilderConditionNode.Comparison -> node.copy(nodeId = id)
            is BuilderConditionNode.Group ->
                node.copy(nodeId = id, nodes = numbered(nodes = node.nodes, prefix = "$id."))
        }
    }
}

/** A filter part's comparison as a single-comparison filter, the shape the filter editor edits. */
fun BuilderConditionNode.Comparison.asFilter(): BuilderFilter {
    return BuilderFilter(left = left, operator = operator, right = right, ignoreCase = ignoreCase)
}

/**
 * Every single comparison of this filter, keyed by the [SelectionStep.Part] steps leading to it: just itself,
 * under no steps, when it is not compound.
 */
fun BuilderFilter.comparisons(): Map<List<SelectionStep>, BuilderFilter> {
    if (parts.isEmpty()) {
        return mapOf(emptyList<SelectionStep>() to this)
    }
    return partComparisons(nodes = parts, steps = emptyList())
}

private fun partComparisons(
    nodes: List<BuilderConditionNode>,
    steps: List<SelectionStep>,
): Map<List<SelectionStep>, BuilderFilter> {
    val found = LinkedHashMap<List<SelectionStep>, BuilderFilter>()
    nodes.forEachIndexed { index, node ->
        val at = steps + SelectionStep.Part(index = index)
        when (node) {
            is BuilderConditionNode.Comparison -> found[at] = node.asFilter()
            is BuilderConditionNode.Group -> found.putAll(from = partComparisons(nodes = node.nodes, steps = at))
            // The filter mapper only builds comparisons; a plain row has no place inside `[...]`.
            is BuilderConditionNode.Condition -> Unit
        }
    }
    return found
}

/**
 * The common `field op literal` restriction, which is what most call sites build.
 *
 * [value] is treated as numeric when it reads as a number, matching how a comparison row's literal
 * side decides — a filter on a price must not quote its bound.
 */
fun filter(field: String, operator: String, value: String): BuilderFilter = BuilderFilter(
    left = pathOperand(dotted = field),
    operator = operator,
    right = BuilderOperand.Literal(
        text = value,
        kind = LiteralKind.NUMBER.takeIf { OperandText.readsAsNumber(text = value) },
    ),
)

/**
 * True once the left side names something, i.e. the restriction is worth generating.
 *
 * A half-built row must not turn into `[ == "x"]`, which does not parse — so it stays visible in the
 * drawer and contributes nothing to the DSL until the author names a member. Anything other than a
 * bare path — an aggregate, arithmetic, a call — always counts.
 */
val BuilderFilter.namesAField: Boolean
    get() = parts.isNotEmpty() ||
        (left as? BuilderOperand.FieldRef)?.path?.any { step -> step.name.isNotBlank() || step.join != null } ?: true
