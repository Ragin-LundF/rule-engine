package ui.builder.components.filter

import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import ui.builder.OperatorOptions
import ui.builder.model.BuilderConditionNode
import ui.builder.model.BuilderFilter
import ui.builder.model.BuilderOperand
import ui.builder.model.asFilter
import ui.builder.model.comparisons
import ui.builder.model.compoundFilter
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.mutable.toImmutable
import ui.builder.model.mutable.toMutable
import ui.builder.model.mutable.ungroup
import ui.builder.selection.SelectionResolver

/**
 * Edits to the parts of a filter with `and`/`or`/`not`, made on the rows' own mutable nodes with their own
 * moves, so a join, a NOT or an ungroup means inside `[...]` exactly what it means in the rule's conditions.
 */
internal object FilterPartEdits {

    /**
     * Switches the join of part [id] to the part before it between `and` and `or`. Where that mixes the joins of one
     * list, the parts are grouped the way the parser reads the text (`a or b and c` is `a or (b and c)`), so the
     * drawer shows at once what Code opens.
     */
    fun toggleJoin(filter: BuilderFilter, id: String): BuilderFilter {
        val toggled = applied(filter = filter) { roots ->
            SelectionResolver.findNode(nodes = roots, id = id)?.let { node ->
                node.joinToPrevious = if (node.joinToPrevious == "or") "and" else "or"
            }
        }
        return compoundFilter(parts = asParsed(nodes = toggled.parts))
    }

    /** Puts `not` in front of part [id], or takes it away. */
    fun toggleNot(filter: BuilderFilter, id: String): BuilderFilter {
        return applied(filter = filter) { roots ->
            SelectionResolver.findNode(nodes = roots, id = id)?.let { node -> node.negated = !node.negated }
        }
    }

    /**
     * Removes the brackets of the group [id] and [write]s the result, or returns why that would change what the
     * filter means ([ungroup]) and writes nothing.
     */
    fun ungroup(filter: BuilderFilter, id: String, write: (BuilderFilter) -> Unit): String? {
        var refusal: String? = null
        val ungrouped = applied(filter = filter) { roots -> refusal = roots.ungroup(id = id) }
        if (refusal == null) {
            write(ungrouped)
        }
        return refusal
    }

    /**
     * Adds a comparison after the last part, joined by [join]: the last comparison's left side, `==` and an empty
     * value, as "+ where" starts a new filter. A single-comparison filter becomes the first of two parts.
     */
    fun addPart(filter: BuilderFilter, join: String): BuilderFilter {
        val parts = filter.parts.ifEmpty { listOf(filter.asPart()) }
        val template = filter.comparisons().values.last()
        val added = BuilderConditionNode.Comparison(
            nodeId = "",
            left = template.left,
            operator = OperatorOptions.FILTER_OPERATORS.first(),
            right = BuilderOperand.Literal(text = ""),
            joinToPrevious = join,
        )
        return compoundFilter(parts = parts + added)
    }

    /**
     * Removes part [id] and keeps what the rest means: its neighbours join with the weaker of the two joins it sat
     * between (`a or b and c` without `b` is `a or c`, as `a or (b and c)` was), a group left with one part loses its
     * brackets unless a NOT stands on them, and one plain comparison left is a simple filter again.
     */
    fun removePart(filter: BuilderFilter, id: String): BuilderFilter {
        val parts = withoutPart(nodes = filter.parts, id = id)
        val single = parts.singleOrNull()
        return when {
            single is BuilderConditionNode.Comparison && !single.negated -> single.asFilter()
            single is BuilderConditionNode.Group && !single.negated -> compoundFilter(parts = single.nodes)
            else -> compoundFilter(parts = parts)
        }
    }

    private fun withoutPart(nodes: List<BuilderConditionNode>, id: String): List<BuilderConditionNode> {
        val index = nodes.indexOfFirst { node -> node.nodeId == id }
        if (index < 0) {
            return nodes.map { node ->
                if (node is BuilderConditionNode.Group) {
                    shrunk(group = node, nodes = withoutPart(nodes = node.nodes, id = id))
                } else {
                    node
                }
            }
        }
        val rest = nodes.toMutableList()
        val removed = rest.removeAt(index = index)
        rest.getOrNull(index = index)?.let { next ->
            val join = if (index == 0) "" else weaker(first = removed.joinToPrevious, second = next.joinToPrevious)
            rest[index] = next.withJoin(join = join)
        }
        return rest
    }

    private fun asParsed(nodes: List<BuilderConditionNode>): List<BuilderConditionNode> {
        val inner = nodes.map { node ->
            if (node is BuilderConditionNode.Group) node.copy(nodes = asParsed(nodes = node.nodes)) else node
        }
        val joins = inner.drop(n = 1).map { node -> node.joinToPrevious.ifBlank { "and" } }.toSet()
        if (joins.size < 2) {
            return inner
        }
        val runs = mutableListOf<MutableList<BuilderConditionNode>>()
        inner.forEachIndexed { index, node ->
            if (index == 0 || node.joinToPrevious == "or") runs += mutableListOf(node) else runs.last() += node
        }
        return runs.mapIndexed { index, run ->
            val join = if (index == 0) "" else "or"
            // The first part of a group carries the group's join, as the mapper writes it.
            run.singleOrNull()?.withJoin(join = join) ?: BuilderConditionNode.Group(
                nodeId = "",
                nodes = listOf(run.first().withJoin(join = join)) + run.drop(n = 1),
                joinToPrevious = join,
            )
        }
    }

    private fun shrunk(group: BuilderConditionNode.Group, nodes: List<BuilderConditionNode>): BuilderConditionNode {
        val single = nodes.singleOrNull()
        if (single == null || group.negated) {
            return group.copy(nodes = nodes)
        }
        return single.withJoin(join = group.joinToPrevious)
    }

    private fun weaker(first: String, second: String): String {
        return if (first == "or" || second == "or") "or" else "and"
    }

    private fun BuilderConditionNode.withJoin(join: String): BuilderConditionNode {
        return when (this) {
            is BuilderConditionNode.Condition -> copy(joinToPrevious = join)
            is BuilderConditionNode.Comparison -> copy(joinToPrevious = join)
            is BuilderConditionNode.Group -> copy(joinToPrevious = join)
        }
    }

    private fun BuilderFilter.asPart(): BuilderConditionNode.Comparison {
        return BuilderConditionNode.Comparison(
            nodeId = "",
            left = left,
            operator = operator,
            right = right,
            ignoreCase = ignoreCase,
        )
    }

    private fun applied(
        filter: BuilderFilter,
        change: (SnapshotStateList<MutableConditionNode>) -> Unit,
    ): BuilderFilter {
        val roots = filter.parts.map { part -> part.toMutable() }.toMutableStateList()
        change(roots)
        return compoundFilter(parts = roots.map { node -> node.toImmutable() })
    }
}
