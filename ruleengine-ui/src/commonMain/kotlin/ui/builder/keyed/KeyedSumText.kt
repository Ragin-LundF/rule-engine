package ui.builder.keyed

import ui.builder.OperandText
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathDecoration
import ui.builder.model.BuilderPathStep
import ui.builder.model.filters
import ui.builder.model.keyed.KeyedSource
import ui.builder.model.keyed.KeyedSumView
import ui.builder.model.orEmpty
import ui.builder.model.selection.SelectionStep

/**
 * The words a keyed-sum condition is read by: the decision with each sum folded to its key and count, the
 * call's outer function, and what one source does differently. Pure, from the row's operands and its views.
 */
object KeyedSumText {

    private const val DIVIDE = "/"

    /**
     * The comparison with every keyed sum written as `sumByKey(key · N sources)` and every other part as its
     * chip label: the decision first, the sources below it.
     */
    fun summary(
        left: BuilderOperand,
        operator: String,
        right: BuilderOperand?,
        views: List<KeyedSumView>,
    ): String {
        val folded = views.fold(initial = left to right) { (foldedLeft, foldedRight), view ->
            val stand = BuilderOperand.Raw(dsl = "sumByKey(${view.key} · ${sourceCount(view = view)})", reason = "")
            val rest = view.location.drop(n = 1)
            when (view.location.first()) {
                SelectionStep.Left -> replaced(operand = foldedLeft, steps = rest, value = stand) to foldedRight
                else -> foldedLeft to foldedRight?.let { side ->
                    replaced(operand = side, steps = rest, value = stand)
                }
            }
        }
        val leftText = OperandText.toLabel(operand = folded.first)
        return folded.second?.let { side -> "$leftText $operator ${OperandText.toLabel(operand = side)}" } ?: leftText
    }

    /** "8 sources" — a sum always has at least two. */
    fun sourceCount(view: KeyedSumView): String {
        return "${view.sources.size} sources"
    }

    /** `sum · sumByKey` when the call sits directly inside another call, else `sumByKey`. */
    fun functionName(side: BuilderOperand, view: KeyedSumView): String {
        val parent = operandAt(operand = side, steps = view.location.drop(n = 1).dropLast(n = 1))
        return if (parent is BuilderOperand.Call) "${parent.function} · sumByKey" else "sumByKey"
    }

    /** True when the sum is what something is divided by: the divisor of a ratio. */
    fun isDivisor(side: BuilderOperand, view: KeyedSumView): Boolean {
        val steps = view.location.drop(n = 1)
        val term = steps.indexOfLast { step -> step is SelectionStep.Term }
        if (term < 0) return false
        val calc = operandAt(operand = side, steps = steps.take(n = term)) as? BuilderOperand.Calc ?: return false
        return calc.terms.getOrNull(index = (steps[term] as SelectionStep.Term).index)?.operator == DIVIDE
    }

    /** The steps that name [source], dotted: `web`, or `web.byMonth` when the sources differ in more steps. */
    fun ownName(source: KeyedSource): String {
        return source.own.joinToString(separator = ".") { step -> step.name }.ifEmpty { "source" }
    }

    /**
     * What [source] writes where it differs from the others — `orEmpty · monthKey in ledger.auditedMonths` —
     * or null when it writes what they share.
     */
    fun difference(source: KeyedSource): String? {
        // The steps naming the source are its own, so whatever they carry is this source's alone.
        val own = source.own
            .filter { step -> step.decorations.isNotEmpty() }
            .map { step -> decorationsText(step = step) }
        val parts = own + source.differences.map { index -> decorationsText(step = source.field.path[index]) }
        val optional = when {
            !source.optionalDiffers -> emptyList()
            source.field.optional -> listOf("optional")
            else -> listOf("required")
        }
        return (parts + optional).takeIf { texts -> texts.isNotEmpty() }?.joinToString(separator = " · ")
    }

    /**
     * What kinds of thing the sources write differently, as the group's tags: `Filters differ` only for filters,
     * the missing policies (`orEmpty`, `optional`) and other steps (slices, sorts) named on their own.
     */
    fun differenceTags(view: KeyedSumView): List<String> {
        val shared = (view.prefix + view.suffix).associateBy { part -> part.index }
        val pairs = view.sources.flatMap { source ->
            source.differences.mapNotNull { index ->
                shared[index]?.let { part -> part.step to source.field.path[index] }
            }
        }
        val owns = view.sources.map { source -> source.own }
        val filtersDiffer = pairs.any { (common, own) -> common.filters != own.filters } ||
            owns.map { steps -> steps.map { step -> step.filters } }.distinct().size > 1
        val orEmptyDiffers = pairs.any { (common, own) -> common.orEmpty != own.orEmpty } ||
            owns.map { steps -> steps.map { step -> step.orEmpty } }.distinct().size > 1
        val restDiffers = pairs.any { (common, own) -> common.otherDecorations() != own.otherDecorations() } ||
            owns.map { steps -> steps.map { step -> step.otherDecorations() } }.distinct().size > 1
        return listOfNotNull(
            "Filters differ".takeIf { filtersDiffer },
            "orEmpty differs".takeIf { orEmptyDiffers },
            "optional differs".takeIf { view.sources.any { source -> source.optionalDiffers } },
            "Steps differ".takeIf { restDiffers },
        )
    }

    /**
     * A warning when two sources read the same collection: unless their filters keep apart which rows each
     * takes, those rows are counted twice. Null when every source reads its own collection.
     */
    fun doubleCountWarning(view: KeyedSumView): String? {
        val numbers = view.sources.withIndex()
            .groupBy { (_, source) -> source.field.path.map { step -> step.name } }
            .values
            .firstOrNull { same -> same.size > 1 }
            ?.map { (index, _) -> index + 1 }
            ?: return null
        val listed = numbers.dropLast(n = 1).joinToString(separator = ", ") + " and " + numbers.last()
        return "Sources $listed read the same collection. Unless their filters differ, rows count twice."
    }

    /** The shared steps' decorations — `monthKey in ledger.closedMonths` — or `no filter`. */
    fun sharedFilterText(view: KeyedSumView): String {
        val decorated = view.suffix.map { part -> part.step }.filter { step -> step.decorations.isNotEmpty() }
        return decorated.joinToString(separator = " · ") { step -> decorationsText(step = step) }
            .ifEmpty { "no filter" }
    }

    /** One step's decorations as the DSL spells them, in order; `no filter` for a step with none. */
    fun decorationsText(step: BuilderPathStep): String {
        val texts = step.decorations.map { decoration ->
            when (decoration) {
                is BuilderPathDecoration.Filter -> OperandText.filterToDsl(filter = decoration.filter)
                is BuilderPathDecoration.OrEmpty -> "orEmpty"
                is BuilderPathDecoration.Join -> OperandText.joinToDsl(join = decoration)
                is BuilderPathDecoration.Slice -> (if (decoration.fromEnd) "takeLast " else "take ") + decoration.count
                is BuilderPathDecoration.Sort ->
                    "sortBy ${decoration.member.orEmpty()} " + (if (decoration.descending) "desc" else "asc")
            }
        }
        return texts.joinToString(separator = " · ").ifEmpty { "no filter" }
    }

    /** The operand [steps] (arguments and terms only) reach inside [operand], or null. */
    fun operandAt(operand: BuilderOperand, steps: List<SelectionStep>): BuilderOperand? {
        return steps.fold(initial = operand as BuilderOperand?) { current, step ->
            when {
                step is SelectionStep.Argument && current is BuilderOperand.Call ->
                    current.args.getOrNull(index = step.index)

                step is SelectionStep.Term && current is BuilderOperand.Calc ->
                    current.terms.getOrNull(index = step.index)?.operand

                else -> null
            }
        }
    }

    private fun replaced(operand: BuilderOperand, steps: List<SelectionStep>, value: BuilderOperand): BuilderOperand {
        val step = steps.firstOrNull() ?: return value
        val rest = steps.drop(n = 1)
        return when {
            step is SelectionStep.Argument && operand is BuilderOperand.Call -> operand.copy(
                args = operand.args.mapIndexed { index, arg ->
                    if (index == step.index) replaced(operand = arg, steps = rest, value = value) else arg
                },
            )

            step is SelectionStep.Term && operand is BuilderOperand.Calc -> operand.copy(
                terms = operand.terms.mapIndexed { index, term ->
                    val inner = if (index == step.index) {
                        replaced(operand = term.operand, steps = rest, value = value)
                    } else {
                        term.operand
                    }
                    term.copy(operand = inner)
                },
            )

            else -> operand
        }
    }

    private fun BuilderPathStep.otherDecorations(): List<BuilderPathDecoration> {
        return decorations.filter { decoration ->
            decoration !is BuilderPathDecoration.Filter && decoration !is BuilderPathDecoration.OrEmpty
        }
    }
}
