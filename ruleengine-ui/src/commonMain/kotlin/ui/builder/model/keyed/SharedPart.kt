package ui.builder.model.keyed

import ui.builder.model.BuilderPathStep

/**
 * One path step every source of a keyed sum has at the same [index], with the same member name — shown
 * once instead of once per source.
 *
 * [step] carries the decorations (filters, `orEmpty`, slices, sorts, in order) most sources write here;
 * a source that writes others lists [index] in [KeyedSource.differences].
 */
data class SharedPart(
    val index: Int,
    val step: BuilderPathStep,
)
