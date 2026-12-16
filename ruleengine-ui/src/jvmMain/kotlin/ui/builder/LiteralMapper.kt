package ui.builder

import ruleengine.dsl.ast.literal.BetweenLiteral
import ruleengine.dsl.ast.literal.BooleanLiteral
import ruleengine.dsl.ast.literal.ExtractionRefLiteral
import ruleengine.dsl.ast.literal.ListLiteral
import ruleengine.dsl.ast.literal.LiteralAst
import ruleengine.dsl.ast.literal.NumberLiteral
import ruleengine.dsl.ast.literal.StringLiteral
import ruleengine.dsl.ast.literal.VariableRefLiteral
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathStep
import ui.builder.model.LiteralKind
import ui.builder.model.LiteralValue

// The literal half of the AST mapping, split from `ValueExpressionMapper` because a literal is read
// three different ways depending on who is asking: as an operand by a comparison or a filter, as a
// decomposed `LiteralValue` by a plain condition row, and as plain text by a list item.

/**
 * Maps a literal to the operand that renders it back.
 *
 * The one place a literal enters the operand model, shared by comparison sides, assignment values and
 * filter predicates — which is what keeps `[status in ["paid", "sent"]]` and
 * `status in ["paid", "sent"]` reading the same list through the same code.
 *
 * [BetweenLiteral] returns null: no operand holds two bounds, and `between` has no comparison form.
 */
internal fun literalToOperand(lit: LiteralAst): BuilderOperand? {
    return when (lit) {
        is StringLiteral -> BuilderOperand.Literal(text = lit.value, kind = LiteralKind.TEXT)
        is NumberLiteral -> BuilderOperand.Literal(text = lit.value, kind = LiteralKind.NUMBER)
        is BooleanLiteral -> BuilderOperand.Literal(text = lit.value.toString(), kind = LiteralKind.BOOLEAN)
        is ListLiteral -> lit.items
            .map { item -> listItem(lit = item) ?: return null }
            .let { items -> BuilderOperand.ListLiteral(items = items.map { item -> item.text }, readItems = items) }
        // A variable read rides on the path operand, the same way `VariableRefAst` does: a single
        // segment named `$total` is written out verbatim and survives the round-trip as itself.
        is VariableRefLiteral -> BuilderOperand.FieldRef(path = listOf(BuilderPathStep(name = "\$${lit.name}")))
        else -> null
    }
}

/** A literal decomposed for a plain condition row, which holds `between` bounds and lists apart. */
internal fun literalToValue(lit: LiteralAst): LiteralValue? {
    return when (lit) {
        is StringLiteral -> LiteralValue(value = lit.value, kind = LiteralKind.TEXT)
        is NumberLiteral -> LiteralValue(value = lit.value, kind = LiteralKind.NUMBER)
        is BooleanLiteral -> LiteralValue(value = lit.value.toString(), kind = LiteralKind.BOOLEAN)
        // An item a list row cannot hold (a nested list) gives null: the caller keeps the list as written.
        is ListLiteral -> {
            val items = lit.items.map { item -> listItem(lit = item) ?: return null }
            LiteralValue(
                value = "",
                listItems = items.map { item -> item.text },
                listItemKinds = items.map { item -> item.kind },
            )
        }
        is BetweenLiteral -> LiteralValue(value = lit.low, valueTo = lit.high)
        is VariableRefLiteral -> LiteralValue(value = "\$${lit.name}", kind = LiteralKind.VARIABLE)
        // `$1` — the capture group of the action's own `extract` clause, written back bare by its kind.
        is ExtractionRefLiteral -> LiteralValue(value = "\$${lit.groupIndex}", kind = LiteralKind.VARIABLE)
        else -> null
    }
}

/** A list item as its text and the kind it was written with. */
private fun listItem(lit: LiteralAst): BuilderOperand.Literal? {
    return when (lit) {
        is StringLiteral -> BuilderOperand.Literal(text = lit.value, kind = LiteralKind.TEXT)
        is NumberLiteral -> BuilderOperand.Literal(text = lit.value, kind = LiteralKind.NUMBER)
        is BooleanLiteral -> BuilderOperand.Literal(text = lit.value.toString(), kind = LiteralKind.BOOLEAN)
        is VariableRefLiteral -> BuilderOperand.Literal(text = "\$${lit.name}", kind = LiteralKind.VARIABLE)
        else -> null
    }
}
