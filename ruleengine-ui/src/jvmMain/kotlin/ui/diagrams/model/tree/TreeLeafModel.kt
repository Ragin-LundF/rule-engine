package ui.diagrams.model.tree

import ruleengine.core.domain.dto.ConditionVerdict

/**
 * One condition leaf of a rule tree or a trace: the text the DSL writes, split at its operator.
 *
 * [operator] and [right] stay empty for a bare predicate and for a trace row, whose engine label is one
 * piece of text and is shown whole in [left]. [meta] is the short form of a long left operand. [verdict] and
 * [actual] are only set in a trace.
 */
data class TreeLeafModel(
    val left: String,
    val operator: String = "",
    val right: String = "",
    val negated: Boolean = false,
    val meta: String? = null,
    val verdict: ConditionVerdict? = null,
    val actual: String? = null,
) {
    /** The condition as one line, for the accessible name. */
    val text: String
        get() = listOf(left, operator, right).filter { part -> part.isNotBlank() }.joinToString(separator = " ")
}
