package ui.builder.model.keyed.join

import ui.builder.model.BuilderPathDecoration
import ui.builder.model.selection.SelectionStep

/**
 * One `joinByKey(…)` and every place in a row that uses it in the same scope.
 *
 * [join] is the join itself, without the filter or members that follow it. Two or more [occurrences]
 * are a proven repetition: one edit of an input belongs to all of them. Each occurrence is the location
 * of the path operand the join starts, starting with `Left` or `Right`.
 */
data class JoinView(
    val join: BuilderPathDecoration.Join,
    val occurrences: List<List<SelectionStep>>,
)
