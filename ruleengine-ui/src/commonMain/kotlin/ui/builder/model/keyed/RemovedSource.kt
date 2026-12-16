package ui.builder.model.keyed

import ui.builder.model.BuilderOperand
import ui.builder.model.selection.SelectionStep

/**
 * A source removed from a keyed sum, kept for Undo: the [field] exactly as it was written — filters, missing
 * policy and all — and the [argument] it held in the sum at [location] of the row [conditionId]. [name] is how the
 * sum named it then, for "Removed <name> from this sum".
 */
data class RemovedSource(
    val conditionId: String,
    val location: List<SelectionStep>,
    val argument: Int,
    val field: BuilderOperand.FieldRef,
    val name: String,
)
