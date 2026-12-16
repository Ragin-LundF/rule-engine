package ui.builder.keyed

import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathDecoration
import ui.builder.model.BuilderPathStep
import ui.builder.model.comparisons
import ui.builder.model.filters
import ui.builder.model.join
import ui.builder.model.keyed.KeyedSource
import ui.builder.model.keyed.KeyedSourceIdentity
import ui.builder.model.keyed.KeyedSumView
import ui.builder.model.keyed.SelectedKeyedSource
import ui.builder.model.keyed.SharedPart
import ui.builder.model.keyed.join.JoinView
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.names
import ui.builder.model.orEmpty
import ui.builder.model.pathOrNull
import ui.builder.model.selection.SelectionStep

/**
 * Reads the shape of a long condition row: its keyed sums and its joins, folding only proven repetition.
 *
 * Pure and derived on demand from the row's two operands; it holds no state, so an edit simply derives
 * a new shape. Parts are compared as typed nodes (steps with their decorations, literals with their
 * kinds), never by a leaf's name.
 */
object ExpressionShapes {

    private const val SUM_BY_KEY = "sumByKey"

    /** Every `sumByKey` call in the row whose sources are all plain paths, left to right. */
    fun keyedSums(left: BuilderOperand, right: BuilderOperand): List<KeyedSumView> {
        return visitsOf(left = left, right = right).mapNotNull { visit ->
            val call = visit.operand as? BuilderOperand.Call ?: return@mapNotNull null
            keyedSumOf(call = call, location = visit.location)
        }
    }

    /** True when a comparison row anywhere in [nodes], groups included, holds a keyed sum: a long expression. */
    fun hasKeyedSum(nodes: List<MutableConditionNode>): Boolean {
        return nodes.any { node ->
            when (node) {
                is MutableConditionNode.ComparisonLeaf ->
                    keyedSums(left = node.inner.left, right = node.inner.right).isNotEmpty()

                is MutableConditionNode.Group -> hasKeyedSum(nodes = node.nodes)
                is MutableConditionNode.Leaf -> false
            }
        }
    }

    /**
     * The source [steps] end at — a sum's location plus the source's argument — or null when they select
     * anything else (the row, the call itself, a part inside a source).
     */
    fun selectedSource(views: List<KeyedSumView>, steps: List<SelectionStep>): SelectedKeyedSource? {
        val argument = steps.lastOrNull() as? SelectionStep.Argument ?: return null
        val view = views.firstOrNull { candidate -> candidate.location == steps.dropLast(n = 1) } ?: return null
        val index = view.sources.indexOfFirst { source -> source.argument == argument.index }
        return view.sources.getOrNull(index = index)?.let { source ->
            SelectedKeyedSource(view = view, source = source, number = index + 1)
        }
    }

    /**
     * Every join in the row, identical joins in the same scope merged into one view. Joins are compared as
     * typed nodes (inputs with their paths, filters and `optional`), so equal joins are proven copies.
     */
    fun joins(left: BuilderOperand, right: BuilderOperand): List<JoinView> {
        return joinsOf(visits = visitsOf(left = left, right = right))
    }

    /** Every join in [operand], held at [location] (a statement's value), merged like [joins]. */
    fun joins(operand: BuilderOperand, location: List<SelectionStep>): List<JoinView> {
        val visits = mutableListOf<Visit>()
        visit(operand = operand, location = location, scope = emptyList(), into = visits)
        return joinsOf(visits = visits)
    }

    private fun joinsOf(visits: List<Visit>): List<JoinView> {
        val joined = visits.mapNotNull { visit ->
            val join = visit.operand.pathOrNull?.firstOrNull()?.join ?: return@mapNotNull null
            (join to visit.scope) to visit.location
        }
        return joined.groupBy(keySelector = { it.first }, valueTransform = { it.second })
            .map { (joinInScope, locations) -> JoinView(join = joinInScope.first, occurrences = locations) }
    }

    private fun keyedSumOf(call: BuilderOperand.Call, location: List<SelectionStep>): KeyedSumView? {
        if (call.function != SUM_BY_KEY) {
            return null
        }
        val key = call.args.firstOrNull() as? BuilderOperand.Literal ?: return null
        // shortcut: a source the Builder keeps code-only (e.g. a join, or a filter with a `between` range) leaves
        // the whole call to the generic call editor; read such sources once those parts get an editor (T6.5).
        // Compound filters are typed (parts with positional ids), so `==` on steps compares them structurally.
        val fields = call.args.drop(n = 1).map { arg -> arg as? BuilderOperand.FieldRef ?: return null }
        if (fields.isEmpty()) {
            return null
        }
        val paths = fields.map { field -> field.path }
        val prefixEnd = prefixEnd(paths = paths)
        val suffixStart = suffixStart(paths = paths, prefixEnd = prefixEnd)
        val prefix = (0 until prefixEnd).map { index -> sharedPart(paths = paths, index = index) }
        val suffix = suffixStart?.let { start ->
            (start until paths.first().size).map { index -> sharedPart(paths = paths, index = index) }
        }.orEmpty()
        val optional = provenShared(values = fields.map { field -> field.optional }, none = false)
        val sources = fields.mapIndexed { position, field ->
            KeyedSource(
                field = field,
                identity = KeyedSourceIdentity(
                    field = field,
                    occurrence = fields.take(n = position).count { earlier -> earlier == field },
                ),
                argument = position + 1,
                own = field.path.subList(fromIndex = prefixEnd, toIndex = suffixStart ?: field.path.size),
                differences = (prefix + suffix).filter { part ->
                    field.path[part.index].decorations != part.step.decorations
                }.map { part -> part.index },
                optionalDiffers = field.optional != optional,
            )
        }
        return KeyedSumView(
            location = location,
            key = key.text,
            optional = optional,
            prefix = prefix,
            suffix = suffix,
            sources = sources,
        )
    }

    /** Leading steps whose names agree; never the leaf, which is what each source reads. */
    private fun prefixEnd(paths: List<List<BuilderPathStep>>): Int {
        val limit = paths.minOf { path -> path.size } - 1
        var end = 0
        while (end < limit && namesAgree(paths = paths, index = end)) {
            end++
        }
        return end
    }

    /**
     * Where the trailing steps whose names agree start, or null when there are none. Only sources of equal
     * length share a suffix: a step at another depth resolves against another parent.
     */
    private fun suffixStart(paths: List<List<BuilderPathStep>>, prefixEnd: Int): Int? {
        val size = paths.first().size
        if (paths.any { path -> path.size != size }) {
            return null
        }
        var start = size
        while (start > prefixEnd && namesAgree(paths = paths, index = start - 1)) {
            start--
        }
        return start.takeIf { it < size }
    }

    private fun namesAgree(paths: List<List<BuilderPathStep>>, index: Int): Boolean {
        val name = paths.first()[index].name
        return paths.all { path -> path[index].name == name }
    }

    /** The step at [index] with the decorations proven shared, or none. */
    private fun sharedPart(paths: List<List<BuilderPathStep>>, index: Int): SharedPart {
        val steps = paths.map { path -> path[index] }
        return SharedPart(index = index, step = steps.first().copy(decorations = sharedDecorations(steps = steps)))
    }

    /**
     * The filters, the `orEmpty` and the other decorations (slices, sorts) each proven on their own: a source
     * that only adds `orEmpty` still shares the filter. Two strict majorities overlap, so a step writing both
     * proven parts gives their written order; `orEmpty` goes first, as `orEmpty(path)[filter]` reads.
     */
    private fun sharedDecorations(steps: List<BuilderPathStep>): List<BuilderPathDecoration> {
        val filters = provenShared(values = steps.map { step -> step.filters }, none = emptyList())
        val orEmpty = provenShared(values = steps.map { step -> step.orEmpty }, none = false)
        val others = provenShared(values = steps.map { step -> step.otherDecorations() }, none = emptyList())
        val ordered = steps.firstOrNull { step -> step.filters == filters && step.otherDecorations() == others }
            ?.decorations
            ?.filter { decoration -> decoration !is BuilderPathDecoration.OrEmpty }
            ?: (filters.map { filter -> BuilderPathDecoration.Filter(filter = filter) } + others)
        return if (orEmpty) listOf(BuilderPathDecoration.OrEmpty) + ordered else ordered
    }

    private fun BuilderPathStep.otherDecorations(): List<BuilderPathDecoration> {
        return decorations.filter { decoration ->
            decoration !is BuilderPathDecoration.Filter && decoration !is BuilderPathDecoration.OrEmpty
        }
    }

    /**
     * The value at least two sources and a strict majority write, else [none]. One source alone, or a tie,
     * proves no repetition: folding it would show one source's setting as everyone's.
     */
    private fun <T> provenShared(values: List<T>, none: T): T {
        val (value, count) = values.groupingBy { it }.eachCount().maxBy { (_, count) -> count }
        return if (count >= 2 && count * 2 > values.size) value else none
    }

    private fun visitsOf(left: BuilderOperand, right: BuilderOperand): List<Visit> {
        val visits = mutableListOf<Visit>()
        visit(operand = left, location = listOf(SelectionStep.Left), scope = emptyList(), into = visits)
        visit(operand = right, location = listOf(SelectionStep.Right), scope = emptyList(), into = visits)
        return visits
    }

    private fun visit(
        operand: BuilderOperand,
        location: List<SelectionStep>,
        scope: List<List<String>>,
        into: MutableList<Visit>,
    ) {
        into += Visit(operand = operand, location = location, scope = scope)
        when (operand) {
            is BuilderOperand.Call -> operand.args.forEachIndexed { index, arg ->
                val at = location + SelectionStep.Argument(index = index)
                visit(operand = arg, location = at, scope = scope, into = into)
            }

            is BuilderOperand.Calc -> operand.terms.forEachIndexed { index, term ->
                val at = location + SelectionStep.Term(index = index)
                visit(operand = term.operand, location = at, scope = scope, into = into)
            }

            is BuilderOperand.FieldRef, is BuilderOperand.Aggregate ->
                visitFilters(path = operand.pathOrNull.orEmpty(), location = location, scope = scope, into = into)

            is BuilderOperand.Literal, is BuilderOperand.ListLiteral, is BuilderOperand.Raw -> Unit
        }
    }

    /** A filter's operands resolve against the filtered elements, so they enter that path's scope. */
    private fun visitFilters(
        path: List<BuilderPathStep>,
        location: List<SelectionStep>,
        scope: List<List<String>>,
        into: MutableList<Visit>,
    ) {
        path.forEachIndexed { segment, step ->
            val filters = step.decorations.filterIsInstance<BuilderPathDecoration.Filter>()
            if (filters.isEmpty()) {
                return@forEachIndexed
            }
            val inner = scope + listOf(path.take(n = segment + 1).names)
            filters.forEachIndexed { index, decoration ->
                val at = location + SelectionStep.Segment(index = segment) + SelectionStep.Filter(index = index)
                decoration.filter.comparisons().forEach { (parts, filter) ->
                    val part = at + parts
                    visit(operand = filter.left, location = part + SelectionStep.Left, scope = inner, into = into)
                    visit(operand = filter.right, location = part + SelectionStep.Right, scope = inner, into = into)
                }
            }
        }
    }

    /** [scope] is the element paths the operand is nested in, outermost first; empty at the row. */
    private data class Visit(
        val operand: BuilderOperand,
        val location: List<SelectionStep>,
        val scope: List<List<String>>,
    )
}
