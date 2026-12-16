package ui.builder.selection

import ui.builder.OperandRules
import ui.builder.model.BuilderFilter
import ui.builder.model.BuilderOperand
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.mutable.MutableBuilderComparison
import ui.builder.model.typedAgainst

/**
 * Keeps each side's typed values written by the declared type of the *other* side, as it is now (OQ-7).
 *
 * Applied after every write to a comparison or filter side, so `200` typed against a text field and the
 * field then switched to a number writes `200`, not the `"200"` it was typed as. Read values keep their
 * kind whatever the other side becomes.
 */
object SideTypes {

    fun retype(comparison: MutableBuilderComparison, catalog: BuilderCatalog) {
        val left = comparison.left
        val right = comparison.right
        comparison.left = left.typedAgainst(type = declaredType(operand = right, catalog = catalog))
        comparison.right = right.typedAgainst(type = declaredType(operand = left, catalog = catalog))
    }

    fun retyped(filter: BuilderFilter, catalog: BuilderCatalog): BuilderFilter {
        return filter.copy(
            left = filter.left.typedAgainst(type = declaredType(operand = filter.right, catalog = catalog)),
            right = filter.right.typedAgainst(type = declaredType(operand = filter.left, catalog = catalog)),
        )
    }

    /** The declared type of [operand] when it is a field path the catalog knows, else null. */
    private fun declaredType(operand: BuilderOperand, catalog: BuilderCatalog): String? {
        val field = operand as? BuilderOperand.FieldRef ?: return null
        return OperandRules.fieldAt(fields = catalog, path = field.path)?.type
    }
}
