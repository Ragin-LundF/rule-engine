package ui.builder

import ruleengine.dsl.ast.ValueExpressionRenderer
import ruleengine.dsl.ast.condition.AndAst
import ruleengine.dsl.ast.condition.ComparisonExpressionAst
import ruleengine.dsl.ast.condition.ConditionAst
import ruleengine.dsl.ast.condition.ExpressionAst
import ruleengine.dsl.ast.condition.NotAst
import ruleengine.dsl.ast.condition.OrAst
import ui.builder.model.BuilderConditionNode
import ui.builder.model.BuilderFilter
import ui.builder.model.compoundFilter
import ui.builder.model.pathOperand

// The `[...]` half of the value-expression mapping, split from `ValueExpressionMapper` so neither
// file has to be read whole to follow the other. A filter's shape is its own subject: which of the
// two spellings the parser chose, and how a legacy predicate's flat field name becomes an operand.

/**
 * Maps a filter expression: a single comparison, or an `and`/`or`/`not` tree of them (see [mapCompoundFilter]).
 * Null when a part has no Builder form; the path holding the filter is then kept as raw text.
 *
 * Both sides go through [mapValueExpression], so a filter may hold whatever a comparison row may
 * hold — an aggregate (`orders[count(items) > 2]`), arithmetic (`orders[total * 2 > 100]`), a
 * further filtered path (`orders[items[paid == true].total > 2]`), a call, a dotted path into the
 * element (`parcels[origin.hub == "HAM"]`), a written-out list, or the name of a field or variable.
 *
 * The engine resolves those names against the element with the document behind it, which is what
 * `OperandRules.filterCatalog` mirrors for the editor.
 */
internal fun mapFilter(expr: ExpressionAst): BuilderFilter? {
    return when (expr) {
        is AndAst, is OrAst, is NotAst -> mapCompoundFilter(expr = expr)
        is ComparisonExpressionAst, is ConditionAst -> mapComparisonFilter(expr = expr)
    }
}

/**
 * An `and`/`or`/`not` filter as parts, through the rows' own tree mapping, so joins, negation and groups read
 * exactly as a rule's condition rows do.
 *
 * Null for a part with no Builder form ([unmappableFilterPart]); everything else maps losslessly.
 */
private fun mapCompoundFilter(expr: ExpressionAst): BuilderFilter? {
    if (unmappableFilterPart(expr = expr) != null) {
        return null
    }
    val parts = RuleAstToBuilderMapper.collectNodes(expr = expr, joinToPrevious = "") { leaf, join ->
        val filter = checkNotNull(value = mapComparisonFilter(expr = leaf)) { "checked by unmappableFilterPart" }
        BuilderConditionNode.Comparison(
            nodeId = "",
            left = filter.left,
            operator = filter.operator,
            right = filter.right,
            ignoreCase = filter.ignoreCase,
            joinToPrevious = join,
        )
    }
    return compoundFilter(parts = parts)
}

/** What in a filter's tree has no Builder form — a comparison whose value no operand holds — or null. */
internal fun unmappableFilterPart(expr: ExpressionAst): String? {
    return when (expr) {
        is AndAst -> expr.children.firstNotNullOfOrNull { child -> unmappableFilterPart(expr = child) }
        is OrAst -> expr.children.firstNotNullOfOrNull { child -> unmappableFilterPart(expr = child) }
        is NotAst -> unmappableFilterPart(expr = expr.child)
        is ComparisonExpressionAst -> null
        is ConditionAst -> unmappableLiteral(lit = expr.value).takeIf { literalToOperand(lit = expr.value) == null }
    }
}

/** One comparison, in either of the parser's two spellings. */
private fun mapComparisonFilter(expr: ExpressionAst): BuilderFilter? {
    return when (expr) {
        is ComparisonExpressionAst -> BuilderFilter(
            left = mapValueExpression(expr = expr.left),
            operator = ValueExpressionRenderer.symbol(operator = expr.operator),
            right = mapValueExpression(expr = expr.right),
            ignoreCase = expr.ignoreCase,
        )

        // The legacy spelling, which the parser produces for every operator that does not force the
        // modern path. Its left side is a flat field string rather than a path AST, so it becomes a path
        // operand here — the same shape the modern form arrives in.
        is ConditionAst -> literalToOperand(lit = expr.value)?.let { right ->
            BuilderFilter(
                left = pathOperand(dotted = expr.field),
                operator = RuleAstToBuilderMapper.normalizeOperator(operator = expr.operator),
                right = right,
                ignoreCase = expr.ignoreCase,
            )
        }

        else -> null
    }
}
