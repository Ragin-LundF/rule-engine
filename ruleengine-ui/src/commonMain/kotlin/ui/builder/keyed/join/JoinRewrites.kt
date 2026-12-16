package ui.builder.keyed.join

import ui.builder.OperandRules
import ui.builder.OperandText
import ui.builder.keyed.KeyedSumText
import ui.builder.model.BuilderConditionNode
import ui.builder.model.BuilderFilter
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathDecoration
import ui.builder.model.BuilderPathStep
import ui.builder.model.asFilter
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.compoundFilter
import ui.builder.model.filters
import ui.builder.model.join
import ui.builder.model.keyed.join.JoinFilterPart
import ui.builder.model.keyed.join.JoinOwnPart
import ui.builder.model.keyed.join.JoinView
import ui.builder.model.pathOrNull
import ui.builder.model.selection.SelectionStep
import ui.builder.model.withFilters
import ui.builder.model.withJoin
import ui.builder.model.withPath
import ui.util.replaceAt

/**
 * Pure rewrites of a path that starts with a `joinByKey(…)`: its inputs, and every name that reads an input.
 *
 * An input's alias is a member of the joined rows, so it is read only inside the join's own path: by the filter on
 * the rows, by the ordering member and by the step after the join. A filter of another collection inside that
 * filter resolves against its own elements and the document, never the rows, so it is not entered.
 */
internal object JoinRewrites {

    /** `joinByKey` takes the key and at least two inputs. */
    private const val MIN_INPUTS = 2

    private val IDENTIFIER = Regex(pattern = "[A-Za-z_][A-Za-z0-9_]*")

    const val TOO_FEW = "joinByKey needs at least two named inputs. Add another before removing one."

    /** The input [steps] select: the view's first occurrence, its join step, the input's position. */
    fun selectedInput(view: JoinView, steps: List<SelectionStep>): Int? {
        val location = view.occurrences.first()
        if (steps.size != location.size + 2 || steps.take(n = location.size) != location) {
            return null
        }
        val input = steps.last() as? SelectionStep.Argument ?: return null
        val onJoin = steps[location.size] == SelectionStep.Segment(index = 0)
        return input.index.takeIf { index -> onJoin && index < view.join.inputs.size }
    }

    /** The steps that select input [index] of [view]. */
    fun inputSteps(view: JoinView, index: Int): List<SelectionStep> {
        return view.occurrences.first() + SelectionStep.Segment(index = 0) + SelectionStep.Argument(index = index)
    }

    /** The join [operand]'s path starts with, or null. */
    fun joinOf(operand: BuilderOperand): BuilderPathDecoration.Join? {
        return operand.pathOrNull?.firstOrNull()?.join
    }

    /** [operand], a path starting with a join, with that join replaced; the rest of the path is kept. */
    fun withJoin(operand: BuilderOperand, join: BuilderPathDecoration.Join): BuilderOperand {
        val path = operand.pathOrNull ?: return operand
        return operand.withPath(path = path.replaceAt(index = 0, value = path.first().withJoin(join = join)))
    }

    /**
     * [operand] with the row member [from] — an input's alias or the key — renamed to [to] in the join and wherever
     * its path reads it; [namesReadBy] reads a code-only part's names.
     */
    fun renamed(
        operand: BuilderOperand,
        from: String,
        to: String,
        namesReadBy: (String) -> List<String>,
    ): BuilderOperand {
        val path = operand.pathOrNull ?: return operand
        val join = path.first().join ?: return operand
        val inputs = join.inputs.map { input -> if (input.alias == from) input.copy(alias = to) else input }
        val key = if (join.key == from) to else join.key
        val rows = rewriteReads(path = path, reads = Reads(namesReadBy = namesReadBy) { if (it == from) to else it })
        return withJoin(operand = operand.withPath(path = rows), join = join.copy(key = key, inputs = inputs))
    }

    /** True when the path of [operand] reads the row member [name] after its join. */
    fun reads(operand: BuilderOperand, name: String, namesReadBy: (String) -> List<String>): Boolean {
        var found = false
        val reads = Reads(namesReadBy = namesReadBy) { read ->
            if (read == name) found = true
            read
        }
        rewriteReads(path = operand.pathOrNull.orEmpty(), reads = reads)
        return found
    }

    /** Why input [index] of [view] cannot go, or null when it can; [operands] are the view's occurrences. */
    fun removalRefusal(
        view: JoinView,
        index: Int,
        operands: List<BuilderOperand>,
        namesReadBy: (String) -> List<String>,
    ): String? {
        if (view.join.inputs.size <= MIN_INPUTS) {
            return TOO_FEW
        }
        val alias = view.join.inputs[index].alias
        return "$alias is read after the join. Remove that use before removing the input."
            .takeIf { operands.any { operand -> reads(operand = operand, name = alias, namesReadBy = namesReadBy) } }
    }

    /**
     * Why [name] cannot name an input of [join] (other than input [index]), or null when it can: the validator
     * rejects a repeated alias, the key's name and a schema field's name, and the parser a keyword ([reserved]) and
     * anything but an identifier.
     */
    fun aliasRefusal(
        join: BuilderPathDecoration.Join,
        index: Int,
        name: String,
        fields: BuilderCatalog,
        reserved: (String) -> Boolean,
    ): String? {
        val taken = join.inputs.filterIndexed { at, _ -> at != index }.map { input -> input.alias }
        return when {
            !IDENTIFIER.matches(input = name) -> "Name an input with letters, digits and _, starting with a letter."
            reserved(name) -> "$name is a word of the rule language, so it cannot name an input."
            name in taken -> "Another input is already named $name."
            name == join.key -> "$name is the key's name, which every row already holds."
            isField(name = name, fields = fields) ->
                "$name is a schema field, which a filter on the rows could then no longer read."

            else -> null
        }
    }

    /**
     * The members [join] can be keyed by: those every input's collection holds, other than an input's name. The
     * current key stays offered, so the select always shows it.
     */
    fun keyOptions(join: BuilderPathDecoration.Join, fields: BuilderCatalog): List<String> {
        val aliases = join.inputs.map { input -> input.alias }.toSet()
        val shared = join.inputs.map { input ->
            val path = input.source.path
            if (path.size < 2) {
                emptyList()
            } else {
                OperandRules.segmentOptions(fields = fields, path = path, depth = path.size - 1).map { it.id }
            }
        }.reduce { kept, members -> kept.filter { name -> name in members } }
        return (listOf(join.key) + shared.filter { name -> name !in aliases }).distinct()
    }

    /** A free name for a new input: `input3`, `input4`, … */
    fun newAlias(join: BuilderPathDecoration.Join, fields: BuilderCatalog): String {
        return generateSequence(seed = join.inputs.size + 1) { it + 1 }
            .map { number -> "input$number" }
            // `inputN` is never a keyword.
            .first { name ->
                aliasRefusal(join = join, index = -1, name = name, fields = fields, reserved = { false }) == null
            }
    }

    /**
     * The `and`-joined parts of the filters on the join's rows, in order: each filter, or each part of a filter
     * whose top-level parts all join with `and`.
     */
    fun filterParts(operand: BuilderOperand): List<JoinFilterPart> {
        val step = operand.pathOrNull?.firstOrNull() ?: return emptyList()
        return step.filters.flatMapIndexed { filterIndex, filter ->
            val andParts = filter.parts.drop(n = 1).all { part -> part.joinToPrevious == "and" }
            if (filter.parts.isEmpty() || !andParts) {
                val single = filter.parts.isEmpty()
                listOf(
                    JoinFilterPart(
                        // Bracketed beside the other parts, as `and` binds before `or`.
                        text = OperandText.filterToDsl(filter = filter).let { text -> if (single) text else "($text)" },
                        filter = filterIndex,
                        part = null,
                        comparison = filter.takeIf { single },
                    ),
                )
            } else {
                filter.parts.mapIndexed { partIndex, part ->
                    JoinFilterPart(
                        text = OperandText.partsToDsl(nodes = listOf(part)),
                        filter = filterIndex,
                        part = partIndex,
                        comparison = (part as? BuilderConditionNode.Comparison)?.takeIf { !it.negated }?.asFilter(),
                    )
                }
            }
        }
    }

    /** [operand] with the comparison at [at] (a part of its join step's filters) using [operator]. */
    fun withPartOperator(operand: BuilderOperand, at: JoinFilterPart, operator: String): BuilderOperand {
        val path = operand.pathOrNull ?: return operand
        val step = path.first()
        val filter = step.filters.getOrNull(index = at.filter) ?: return operand
        val part = at.part
        val updated = if (part == null) {
            OperandRules.withFilterOperator(filter = filter, operator = operator)
        } else {
            val comparison = filter.parts.getOrNull(index = part) as? BuilderConditionNode.Comparison ?: return operand
            val written = OperandRules.withFilterOperator(filter = comparison.asFilter(), operator = operator)
            compoundFilter(
                parts = filter.parts.replaceAt(
                    index = part,
                    value = comparison.copy(operator = written.operator, ignoreCase = written.ignoreCase),
                ),
            )
        }
        val filters = step.filters.replaceAt(index = at.filter, value = updated)
        return operand.withPath(path = path.replaceAt(index = 0, value = step.withFilters(filters = filters)))
    }

    /**
     * The parts of the filters on the join's rows, split by who writes them: [usesParts] holds each use's parts in
     * order. Parts every use writes come first (as the first use orders them); then each other part, once, with
     * the uses that write it, in the order they first appear.
     */
    fun splitParts(usesParts: List<List<JoinFilterPart>>): Pair<List<JoinFilterPart>, List<JoinOwnPart>> {
        val everyUse = usesParts.firstOrNull().orEmpty().filter { part ->
            usesParts.all { parts -> parts.any { other -> other.text == part.text } }
        }
        val shared = everyUse.map { part -> part.text }.toSet()
        val ownTexts = usesParts.flatten().map { part -> part.text }.filter { text -> text !in shared }.distinct()
        val own = ownTexts.map { text ->
            val uses = usesParts.indices.filter { use -> usesParts[use].any { part -> part.text == text } }
            JoinOwnPart(uses = uses, parts = uses.map { use -> usesParts[use].first { part -> part.text == text } })
        }
        return everyUse to own
    }

    /**
     * Who writes a part: "Left only" or "Right only" for a join used once on each side, else "Use 2 only" or
     * "Uses 1, 3".
     */
    fun usesLabel(view: JoinView, uses: List<Int>): String {
        val sides = view.occurrences.map { location -> location.first() }
        if (sides == listOf(SelectionStep.Left, SelectionStep.Right) && uses.size == 1) {
            return if (uses.single() == 0) "Left only" else "Right only"
        }
        val numbers = uses.map { use -> use + 1 }
        return if (numbers.size == 1) {
            "Use ${numbers.single()} only"
        } else {
            "Uses ${numbers.joinToString(separator = ", ")}"
        }
    }

    /**
     * The operators [comparison] — a part of the filter on the rows of [operand]'s join — can take, by the types of
     * its sides: the rows' members, and the document's fields they do not shadow. Its own operator is always kept.
     */
    fun operatorOptions(operand: BuilderOperand, comparison: BuilderFilter, fields: BuilderCatalog): List<String> {
        val joinStep = operand.pathOrNull?.take(n = 1).orEmpty()
        val catalog = OperandRules.filterCatalog(fields = fields, path = joinStep, depth = 0)
        val options = OperandRules.operatorsFor(left = comparison.left, right = comparison.right, fields = catalog)
        return (options + comparison.operator).distinct()
    }

    /** The ordering, slice and `orEmpty` written on the join step of [operand], or null when there are none. */
    fun orderAndSlice(operand: BuilderOperand): String? {
        val step = operand.pathOrNull?.firstOrNull() ?: return null
        val others = step.decorations.filter { decoration ->
            decoration !is BuilderPathDecoration.Join && decoration !is BuilderPathDecoration.Filter
        }
        if (others.isEmpty()) return null
        return KeyedSumText.decorationsText(step = step.copy(decorations = others))
    }

    private fun isField(name: String, fields: BuilderCatalog): Boolean {
        return name in fields.aliasPaths || fields.any { field -> field.id == name || field.alias == name }
    }

    /**
     * [path] with every name that reads the join's rows passed through [reads]: the filters and the ordering on the
     * join step, and the step after it.
     */
    private fun rewriteReads(path: List<BuilderPathStep>, reads: Reads): List<BuilderPathStep> {
        val head = path.firstOrNull()?.takeIf { step -> step.join != null } ?: return path
        val decorations = head.decorations.map { decoration ->
            when (decoration) {
                is BuilderPathDecoration.Filter -> decoration.copy(filter = reads.inFilter(filter = decoration.filter))
                is BuilderPathDecoration.Sort -> decoration.copy(member = decoration.member?.let(reads.rename))
                else -> decoration
            }
        }
        val member = path.getOrNull(index = 1)?.let { step -> step.copy(name = reads.rename(step.name)) }
        return listOf(head.copy(decorations = decorations)) + listOfNotNull(member) + path.drop(n = 2)
    }

    /** Passes every name a filter on the rows reads through [rename]; [namesReadBy] reads a code-only part. */
    private class Reads(val namesReadBy: (String) -> List<String>, val rename: (String) -> String) {

        fun inFilter(filter: BuilderFilter): BuilderFilter {
            if (filter.parts.isNotEmpty()) {
                return compoundFilter(parts = filter.parts.map { node -> inNode(node = node) })
            }
            return filter.copy(left = inOperand(operand = filter.left), right = inOperand(operand = filter.right))
        }

        private fun inNode(node: BuilderConditionNode): BuilderConditionNode {
            return when (node) {
                is BuilderConditionNode.Comparison ->
                    node.copy(left = inOperand(operand = node.left), right = inOperand(operand = node.right))

                is BuilderConditionNode.Group -> node.copy(nodes = node.nodes.map { child -> inNode(node = child) })
                is BuilderConditionNode.Condition -> node.copy(field = renamedHead(dotted = node.field))
            }
        }

        /** A name the rows resolve: a path's first step, also inside calls and arithmetic; never a nested filter. */
        private fun inOperand(operand: BuilderOperand): BuilderOperand {
            return when (operand) {
                is BuilderOperand.FieldRef, is BuilderOperand.Aggregate -> {
                    val path = operand.pathOrNull.orEmpty()
                    val first = path.firstOrNull()?.takeIf { step -> step.join == null } ?: return operand
                    operand.withPath(path = path.replaceAt(index = 0, value = first.copy(name = rename(first.name))))
                }

                is BuilderOperand.Call -> operand.copy(args = operand.args.map { arg -> inOperand(operand = arg) })
                is BuilderOperand.Calc -> operand.copy(
                    terms = operand.terms.map { term -> term.copy(operand = inOperand(operand = term.operand)) },
                )

                // Code only: its text is not rewritten, but each name it reads at its own level counts as read, so a
                // removal or a rename that would leave it reading a gone member is refused.
                is BuilderOperand.Raw -> operand.also {
                    namesReadBy(operand.dsl).forEach { name -> val _ = rename(name) }
                }
                is BuilderOperand.Literal, is BuilderOperand.ListLiteral -> operand
            }
        }

        private fun renamedHead(dotted: String): String {
            val head = dotted.substringBefore(delimiter = ".")
            return rename(head) + dotted.removePrefix(prefix = head)
        }
    }
}
