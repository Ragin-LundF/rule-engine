package ui.builder.model.keyed

import ui.builder.model.selection.SelectionStep

/**
 * A `sumByKey(key, source, …)` call read as one decision: the grouping [key], the steps all sources
 * share ([prefix] before the distinguishing names, [suffix] after them) and each source's own part.
 *
 * [optional] is the `optional` marker the sources share (see [SharedPart] for when a value is shared).
 *
 * [location] reaches the call from its row, starting with `Left` or `Right`. [suffix] is empty when the
 * sources have different lengths: a leaf at another depth is read in another scope, so it is not folded.
 */
data class KeyedSumView(
    val location: List<SelectionStep>,
    val key: String,
    val optional: Boolean,
    val prefix: List<SharedPart>,
    val suffix: List<SharedPart>,
    val sources: List<KeyedSource>,
)
