package ui.builder

import ui.builder.model.BuilderRule
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode

/**
 * Small facts about a [BuilderRule] and its editor state, used by the screen that hosts the builder.
 *
 * Pure functions with no Compose in them, which is what makes `RuleEditorHelpersTest` able to pin
 * them — they were `private` inside the editor screen and unreachable from a test.
 */

/**
 * Generates a unique rule ID that does not clash with any of the [existingIds].
 */
internal fun generateUniqueRuleId(existingIds: Set<String>): String {
    var counter = existingIds.size + 1
    var candidate = "rule-$counter"
    while (candidate in existingIds) {
        counter++
        candidate = "rule-$counter"
    }
    return candidate
}

internal fun BuilderRule.isLocked(): Boolean = when (this) {
    is BuilderRule.Supported -> false
    is BuilderRule.Unsupported -> true
    BuilderRule.None -> true
}

internal fun BuilderRule.ruleId(): String = when (this) {
    is BuilderRule.Supported -> id
    is BuilderRule.Unsupported -> id
    BuilderRule.None -> ""
}

/**
 * Returns true when the existing [BuilderEditorState] no longer matches the
 * current DSL text for its rule. This detects externally-applied edits (e.g.,
 * modifications in code mode) so the builder state is rebuilt from the current
 * parse rather than showing stale conditions.
 *
 * The check compares what [BuilderToRuleDsl.generate] would produce from the
 * cached state against the actual rule text. If they differ, the state is stale.
 */
internal fun isBuilderStateStale(
    existing: BuilderEditorState?,
    currentFullText: String,
): Boolean {
    if (existing == null || existing.isLocked) return false
    val generated = BuilderToRuleDsl.generate(state = existing) ?: return true
    // Normalize both to compare: trim whitespace, unify line endings
    val generatedNorm = generated.trim().replace(oldValue = "\r\n", newValue = "\n")
    val fullNorm = currentFullText.trim().replace(oldValue = "\r\n", newValue = "\n")
    return !fullNorm.contains(other = generatedNorm)
}

/**
 * True when one list of [nodes] (top level or inside a group) mixes `and` and `or` joins.
 *
 * The parser never reads such a list: `and` binds tighter, so `a and b or c` comes back as `(a and b) or c`.
 * A state holding one — left by a join changed in Visual — must be rebuilt from the parse, or Visual would show
 * a flat list for text that Code opens as groups.
 */
internal fun hasMixedJoins(nodes: List<MutableConditionNode>): Boolean {
    val joins = nodes.drop(n = 1).map { node -> node.joinToPrevious.ifBlank { "and" } }.toSet()
    return joins.size > 1 ||
        nodes.any { node -> node is MutableConditionNode.Group && hasMixedJoins(nodes = node.nodes) }
}

/**
 * [nodes] cut at every `or`: the runs the parser binds together, because `and` binds tighter (`a and b or c` is
 * `(a and b) or c`). One run when no `or` is in the list.
 */
internal fun <T> andRuns(nodes: List<T>, joinOf: (T) -> String): List<List<T>> {
    val runs = mutableListOf<MutableList<T>>()
    nodes.forEachIndexed { index, node ->
        if (index == 0 || joinOf(node) == "or") runs += mutableListOf(node) else runs.last() += node
    }
    return runs
}
