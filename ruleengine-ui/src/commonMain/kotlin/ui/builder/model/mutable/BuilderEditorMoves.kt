package ui.builder.model.mutable

import androidx.compose.runtime.snapshots.SnapshotStateList
import ruleengine.core.domain.dto.RuleBranch
import ui.builder.model.BuilderConditionNode

/**
 * Moving things around inside a rule: a condition into a group, a statement between branches.
 *
 * Extensions rather than members of [BuilderEditorState], and the reason is worth stating: these three
 * are the *board's* vocabulary. Every other mutation on that class is shared by both canvases, while
 * these exist because a thing can be dragged. Keeping them here says which is which, and keeps the
 * class from accumulating a method per gesture.
 *
 * All three refuse rather than corrupt. A move is two operations — detach, then insert — and a rule left
 * between them is a rule the generator would write to the file, so each one checks everything it needs
 * before it removes anything.
 */

/**
 * The id of the group holding [id], or null when it sits at the top level.
 *
 * Public because the board needs it to refuse a group dropped inside itself, which is a question
 * about ancestry and has no other answer available: the tree has no parent pointers, so walking
 * down from the root is the only way to find a node's container.
 */
fun BuilderEditorState.groupIdContaining(id: String): String? {
    return groupIdContainingIn(nodes = conditionNodes, id = id)
}

private fun groupIdContainingIn(
    nodes: SnapshotStateList<MutableConditionNode>,
    id: String,
): String? {
    for (group in nodes.filterIsInstance<MutableConditionNode.Group>()) {
        if (group.nodes.any { node -> node.id == id }) {
            return group.id
        }
        groupIdContainingIn(nodes = group.nodes, id = id)?.let { found -> return found }
    }
    return null
}

/**
 * Moves the condition [id] into the group [groupId], keeping it as one node — at the group's end, or its top with
 * [atTop].
 *
 * Returns false and changes nothing when either id is missing, when the move would put a group inside itself,
 * or when the group mixes joins ([groupJoin] is null) — the caller checks these too, but a mutation that can
 * corrupt the tree must not rely on being called correctly.
 *
 * The row arrives with the group's own join, so the group keeps meaning "all of" or "any of" these. The join it
 * had outside was a join to a *different* neighbour; carrying it in would make the group mix joins.
 */
fun BuilderEditorState.moveConditionInto(id: String, groupId: String, atTop: Boolean = false): Boolean {
    if (id == groupId) {
        return false
    }
    val target = findGroup(nodes = conditionNodes, id = groupId) ?: return false
    val join = groupJoin(group = target) ?: return false
    val moving = nodeById(nodes = conditionNodes, id = id) ?: return false
    if (moving is MutableConditionNode.Group && findGroup(nodes = moving.nodes, id = groupId) != null) {
        return false
    }
    val moved = detach(nodes = conditionNodes, id = id) ?: return false
    if (atTop && target.nodes.isNotEmpty()) {
        target.nodes.first().joinToPrevious = join
        moved.joinToPrevious = ""
        target.nodes.add(index = 0, element = moved)
    } else {
        moved.joinToPrevious = if (target.nodes.isEmpty()) "" else join
        target.nodes.add(element = moved)
    }
    return true
}

/**
 * The one join a group's rows share — `and` or `or` — or null when they mix. A group of fewer than two rows has no
 * join yet and counts as `and`, the DSL's default.
 */
fun groupJoin(group: MutableConditionNode.Group): String? {
    val joins = group.nodes.drop(n = 1).map { node -> node.joinToPrevious.ifBlank { "and" } }.distinct()
    return when (joins.size) {
        0 -> "and"
        1 -> joins.single()
        else -> null
    }
}

/** The group [id] anywhere in the tree, or null. */
fun BuilderEditorState.groupById(id: String): MutableConditionNode.Group? {
    return findGroup(nodes = conditionNodes, id = id)
}

/**
 * Moves the statement [id] from [from] to [to], keeping its kind and its contents.
 *
 * Returns false when the statement is not in [from], or when [blockedMove] refuses it — emptying a
 * `then` block produces a rule that does not parse, and the refusal is the same whether the gesture
 * was a drag or anything else.
 */
fun BuilderEditorState.moveStatement(id: String, from: RuleBranch, to: RuleBranch): Boolean {
    if (from == to || blockedMove(id = id, from = from) != null) {
        return false
    }

    val action = actionsOf(branch = from).firstOrNull { candidate -> candidate.id == id }
    if (action != null) {
        actionsOf(branch = from).remove(element = action)
        actionsOf(branch = to).add(element = action)
        return true
    }

    val variable = variablesOf(branch = from).firstOrNull { candidate -> candidate.id == id }
    if (variable != null) {
        variablesOf(branch = from).remove(element = variable)
        variablesOf(branch = to).add(element = variable)
        return true
    }

    return false
}

/**
 * Removes the node [id] from wherever it is and returns it, or null when it is not there.
 *
 * Unlike [removeIn] this keeps the node, because a move needs it back. It also leaves an emptied
 * group in place rather than deleting it: the node is about to be re-inserted, and a move that
 * removed a bracket as a side effect would change the rule's precedence rather than its layout.
 */
private fun detach(
    nodes: SnapshotStateList<MutableConditionNode>,
    id: String,
): MutableConditionNode? {
    val index = nodes.indexOfFirst { node -> node.id == id }
    if (index >= 0) {
        return nodes.removeAt(index = index)
    }
    for (group in nodes.filterIsInstance<MutableConditionNode.Group>()) {
        detach(nodes = group.nodes, id = id)?.let { found -> return found }
    }
    return null
}

private fun findGroup(
    nodes: SnapshotStateList<MutableConditionNode>,
    id: String,
): MutableConditionNode.Group? {
    for (group in nodes.filterIsInstance<MutableConditionNode.Group>()) {
        if (group.id == id) {
            return group
        }
        findGroup(nodes = group.nodes, id = id)?.let { found -> return found }
    }
    return null
}

/**
 * Replaces the row [id] with the node the formula bar parsed, keeping the row's own identity.
 *
 * The parsed node arrives with a fresh id and no join, because it came out of a synthetic one-condition
 * rule that had neither. Both are carried over from the row being replaced, and that is the whole
 * subtlety here: taking the new node's id would break every selection pointing at this row, and taking
 * its blank join would silently turn an `or` into an `and` — a different rule that still parses.
 *
 * The negation is *not* carried over. `not` is spelled in the text the author typed, so the parse is
 * already the authority on it; carrying the old flag as well would apply it twice.
 */
fun BuilderEditorState.replaceNodeFromFormula(id: String, parsed: BuilderConditionNode): Boolean {
    val existing = nodeById(nodes = conditionNodes, id = id) ?: return false
    val adopted = parsed.withIdentityOf(nodeId = existing.id, joinToPrevious = existing.joinToPrevious)

    return replaceNode(id = id, replacement = adopted.toMutable())
}

/**
 * The same node under the replaced row's id and join.
 *
 * Adjusted before the conversion rather than after it, because a [MutableConditionNode]'s id is a `val`
 * — deliberately, since a row's identity is what every selection points at and must not be reassignable.
 */
private fun BuilderConditionNode.withIdentityOf(
    nodeId: String,
    joinToPrevious: String,
): BuilderConditionNode = when (this) {
    is BuilderConditionNode.Condition -> copy(nodeId = nodeId, joinToPrevious = joinToPrevious)
    is BuilderConditionNode.Comparison -> copy(nodeId = nodeId, joinToPrevious = joinToPrevious)
    is BuilderConditionNode.Group -> copy(nodeId = nodeId, joinToPrevious = joinToPrevious)
}

private fun nodeById(
    nodes: SnapshotStateList<MutableConditionNode>,
    id: String,
): MutableConditionNode? {
    nodes.firstOrNull { node -> node.id == id }?.let { found -> return found }
    for (group in nodes.filterIsInstance<MutableConditionNode.Group>()) {
        nodeById(nodes = group.nodes, id = id)?.let { found -> return found }
    }
    return null
}

/**
 * Groups the picked rows: one row is wrapped in place at any depth; several must be neighbours in the same list —
 * the top level or one group. Returns why it refused, or null when grouped.
 *
 * Rows from different levels, or with others between them, are refused rather than pulled together: moving a row
 * past an `or` changes what the rule means. Each row keeps its own join inside the new group.
 */
fun BuilderEditorState.groupRows(ids: Set<String>): String? {
    if (ids.size == 1) {
        return if (wrapInGroup(id = ids.single())) null else "That row no longer exists."
    }
    val refusal = "Not grouped: pick rows that sit next to each other at the same level."
    val siblings = siblingsOf(id = ids.first()) ?: return refusal
    val indices = siblings.indices.filter { index -> siblings[index].id in ids }
    if (indices.size != ids.size || indices.last() - indices.first() != indices.size - 1) {
        return refusal
    }
    val rest = indices.drop(n = 1).map { index -> siblings[index] }
    wrapInGroup(id = siblings[indices.first()].id)
    val group = siblings[indices.first()] as MutableConditionNode.Group
    rest.forEach { node ->
        siblings.remove(element = node)
        group.nodes.add(element = node)
    }
    return null
}

/**
 * Removes the brackets of the group [id], at any depth: its rows take its place in the list that holds it, the first
 * with the group's own join. Returns why it refused, or null when ungrouped. The roots are a rule's condition rows or
 * the parts of a filter with `and`/`or`/`not` — the same rule holds in both.
 *
 * `and` binds tighter than `or`. So an all-AND group can always lose its brackets — next to an AND its rows join that
 * AND run, next to OR they were one run already. In the last case, though, the reader puts the brackets straight back
 * (an AND run between ORs is shown as a group), so that is refused as pointless rather than done and undone. An OR or
 * mixed group keeps its meaning only between ORs: `x and (a or b)` without brackets is `(x and a) or b`. A NOT on the
 * group would be lost with the brackets.
 */
fun SnapshotStateList<MutableConditionNode>.ungroup(id: String): String? {
    val group = findGroup(nodes = this, id = id) ?: return "That group no longer exists."
    val siblings = siblingsIn(roots = this, id = id) ?: return "That group no longer exists."
    if (group.negated) {
        return "Not ungrouped: NOT applies to the whole group and would be lost. Remove the NOT first."
    }
    val index = siblings.indexOf(element = group)
    val outer = listOfNotNull(
        group.joinToPrevious.takeIf { index > 0 },
        siblings.getOrNull(index = index + 1)?.joinToPrevious,
    ).map { join -> join.ifBlank { "and" } }
    ungroupRefusal(group = group, outer = outer)?.let { refusal -> return refusal }
    group.nodes.firstOrNull()?.joinToPrevious = group.joinToPrevious
    siblings.removeAt(index = index)
    siblings.addAll(index = index, elements = group.nodes.toList())
    return null
}

/** Why the brackets of [group], joined to its neighbours by [outer], must stay; null when they can go. */
private fun ungroupRefusal(group: MutableConditionNode.Group, outer: List<String>): String? {
    if (group.nodes.size < 2 || outer.isEmpty()) {
        return null
    }
    val inner = groupJoin(group = group)
    val onlyOrOutside = outer.all { join -> join == "or" }
    return when {
        inner == "and" && onlyOrOutside ->
            "Not ungrouped: AND already binds these rows; the brackets come back when the rule is read."

        inner == "and" || onlyOrOutside -> null

        else -> "Not ungrouped: the group ${if (inner == null) "mixes AND and OR" else "joins its rows with OR"} " +
            "but sits next to AND, so removing its brackets changes what the rule means."
    }
}

/** The list that holds [id] directly: the top level or one group's rows; null when [id] is not in the tree. */
private fun BuilderEditorState.siblingsOf(id: String): SnapshotStateList<MutableConditionNode>? {
    return siblingsIn(roots = conditionNodes, id = id)
}

private fun siblingsIn(
    roots: SnapshotStateList<MutableConditionNode>,
    id: String,
): SnapshotStateList<MutableConditionNode>? {
    if (roots.any { node -> node.id == id }) {
        return roots
    }
    val groupId = groupIdContainingIn(nodes = roots, id = id) ?: return null
    return findGroup(nodes = roots, id = groupId)?.nodes
}

/**
 * Moves the statement [id] of [branch] one place up ([by] = -1) or down (+1) inside its own list — assignments and
 * actions are two lists, written in that order, so a statement never crosses from one into the other. Returns false
 * when there is no such place.
 */
fun BuilderEditorState.shiftStatement(id: String, branch: RuleBranch, by: Int): Boolean {
    val actions = actionsOf(branch = branch)
    val actionIndex = actions.indexOfFirst { action -> action.id == id }
    if (actionIndex >= 0) {
        return actions.shift(index = actionIndex, by = by)
    }
    val variables = variablesOf(branch = branch)
    return variables.shift(index = variables.indexOfFirst { variable -> variable.id == id }, by = by)
}

/**
 * Swaps the condition [id] with its neighbour one place up ([by] = -1) or down (+1) at the same level; each place
 * keeps its join. Returns why it refused ([shiftConditionRefusal]), or null when moved.
 */
fun BuilderEditorState.shiftCondition(id: String, by: Int): String? {
    shiftConditionRefusal(id = id, by = by)?.let { refusal -> return refusal }
    val siblings = siblingsOf(id = id) ?: return NO_ROW
    val index = siblings.indexOfFirst { node -> node.id == id }
    val first = minOf(index, index + by)
    val upper = siblings[first]
    val lower = siblings[first + 1]
    val upperJoin = upper.joinToPrevious
    upper.joinToPrevious = lower.joinToPrevious
    lower.joinToPrevious = upperJoin
    siblings[first] = lower
    siblings[first + 1] = upper
    return null
}

/**
 * Why swapping [id] with its neighbour ([by] = ±1) would be refused, or null when it is safe.
 *
 * `and` binds tighter than `or`. Two rows joined by `and` sit in one `and` run, so swapping them never changes the
 * meaning. Two rows joined by `or` are only free to swap when neither is held by an `and` on its outer side: in
 * `x and a or b` (that is `(x and a) or b`), swapping `a` and `b` gives `(x and b) or a`, a different rule.
 */
fun BuilderEditorState.shiftConditionRefusal(id: String, by: Int): String? {
    val siblings = siblingsOf(id = id) ?: return NO_ROW
    val index = siblings.indexOfFirst { node -> node.id == id }
    val first = minOf(index, index + by)
    val second = first + 1
    if (first < 0 || second > siblings.lastIndex) {
        return "There is no row to swap with."
    }
    val middle = siblings[second].joinToPrevious.ifBlank { "and" }
    val outer = listOfNotNull(
        siblings[first].joinToPrevious.takeIf { first > 0 },
        siblings.getOrNull(index = second + 1)?.joinToPrevious,
    )
    if (middle == "or" && "and" in outer) {
        return "Not moved: an AND holds one of these rows, so swapping them changes what the rule means. " +
            "Group the rows first."
    }
    return null
}

private const val NO_ROW = "That row no longer exists."

private fun <T> SnapshotStateList<T>.shift(index: Int, by: Int): Boolean {
    val target = index + by
    if (index < 0 || target !in indices) {
        return false
    }
    add(index = target, element = removeAt(index = index))
    return true
}
