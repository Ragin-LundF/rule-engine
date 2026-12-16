package ui.builder.model.keyed

import ui.builder.model.BuilderOperand

/**
 * Who a keyed-sum source is, independent of its position: the source as written plus how many identical
 * sources come before it. Survives inserting, removing and reordering other sources; an edit of the
 * source makes it a new source.
 */
data class KeyedSourceIdentity(
    val field: BuilderOperand.FieldRef,
    val occurrence: Int,
)
