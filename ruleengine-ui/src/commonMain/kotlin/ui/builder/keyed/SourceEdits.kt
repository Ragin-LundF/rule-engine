package ui.builder.keyed

import ui.builder.BuilderToRuleDsl
import ui.builder.code.CodeSupport
import ui.builder.model.BuilderOperand
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.keyed.KeyedSource
import ui.builder.model.keyed.KeyedSumView
import ui.builder.model.keyed.RemovedSource
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.names
import ui.builder.model.selection.SelectionStep
import ui.builder.selection.SelectionResolver
import ui.builder.selection.SelectionTarget

/**
 * Adds, removes and restores the sources of the keyed sums in row [conditionId], in place: only a sum's argument
 * list changes, never the schema or another part of the row. A removal is recorded on [state] for its Undo.
 *
 * Selections address a source by its argument position, so every edit moves the current selection
 * ([selectedSteps], null when the row is not selected) and the ones the location history recorded along with
 * the source they point at; a removed source's selection falls back to the row.
 */
@Suppress("LongParameterList")
internal class SourceEdits(
    private val state: BuilderEditorState,
    private val conditionId: String,
    private val support: CodeSupport,
    private val selectedSteps: List<SelectionStep>?,
    private val onSelect: (List<SelectionStep>) -> Unit,
    private val onEdited: () -> Unit,
    private val onMessage: (String) -> Unit,
) {

    /** The newest removal from [view] that Undo can still restore. */
    fun lastRemoved(view: KeyedSumView): RemovedSource? {
        return state.removedSources.lastOrNull { record ->
            record.conditionId == conditionId && record.location == view.location
        }
    }

    /** The catalog the sources of [view] read against: the document's, or a filtered collection's elements'. */
    fun fieldsFor(view: KeyedSumView): BuilderCatalog {
        return target(view = view)?.scope?.catalog ?: BuilderCatalog.Empty
    }

    /** Appends [fields] to [view] and opens the first of them. */
    fun add(view: KeyedSumView, fields: List<BuilderOperand.FieldRef>) {
        val target = target(view = view) ?: return onMessage(SUM_CHANGED)
        val at = insert(target = target, argument = view.sources.size + 1, fields = fields)
        val names = fields.map { field -> field.path.names }
        state.removedSources.removeAll { record ->
            record.conditionId == conditionId && record.location == view.location && record.field.path.names in names
        }
        moved(view = view, opened = at) { steps ->
            afterInsertion(steps = steps, location = view.location, argument = at, count = fields.size)
        }
    }

    /** Removes [source] from [view] and records it for Undo; false, with the reason said, when it refuses. */
    fun remove(view: KeyedSumView, source: KeyedSource): Boolean {
        val target = target(view = view)
        val refusal = removalRefusal(view = view) ?: SUM_CHANGED.takeIf { target == null }
        if (refusal != null || target == null) {
            onMessage(refusal ?: SUM_CHANGED)
            return false
        }
        val call = target.operand as BuilderOperand.Call
        target.write(call.copy(args = call.args.filterIndexed { index, _ -> index != source.argument }))
        state.removedSources += RemovedSource(
            conditionId = conditionId,
            location = view.location,
            argument = source.argument,
            field = source.field,
            name = KeyedSumText.ownName(source = source),
        )
        moved(view = view, opened = null) { steps ->
            afterRemoval(steps = steps, location = view.location, argument = source.argument)
        }
        return true
    }

    /** Puts [record] back where it was, with its own settings, and opens it. */
    fun undo(view: KeyedSumView, record: RemovedSource) {
        state.removedSources.remove(element = record)
        val target = target(view = view) ?: return onMessage(SUM_CHANGED)
        val at = insert(target = target, argument = record.argument, fields = listOf(record.field))
        moved(view = view, opened = at) { steps ->
            afterInsertion(steps = steps, location = view.location, argument = at, count = 1)
        }
    }

    /**
     * Writes the rule, then — only when the write landed — moves the recorded selections with [remap] and selects
     * the source at argument [opened], or moves the current selection when none opens. A refused write (the text
     * changed in Code meanwhile) leaves every selection where it was.
     */
    private fun moved(view: KeyedSumView, opened: Int?, remap: (List<SelectionStep>) -> List<SelectionStep>) {
        onEdited()
        if (!written()) return
        support.remapRecordedSteps(state.ruleId, conditionId, remap)
        when {
            opened != null -> onSelect(view.location + SelectionStep.Argument(index = opened))
            selectedSteps != null -> onSelect(remap(selectedSteps))
        }
    }

    /** True when the open file now holds the rule as [state] writes it. */
    private fun written(): Boolean {
        val block = support.ruleBlock(state.ruleId) ?: return false
        return block.trimEnd() == BuilderToRuleDsl.generate(state = state)?.trimEnd()
    }

    private fun target(view: KeyedSumView): SelectionTarget.Operand? {
        val target = SelectionResolver.resolveCondition(
            state = state,
            conditionId = conditionId,
            steps = view.location,
            catalog = support.schemaFields(),
        ) as? SelectionTarget.Operand
        return target?.takeIf { found -> found.operand is BuilderOperand.Call }
    }

    /** Writes [fields] in at argument [argument] (1 = first source), clamped to the sum; returns where they went. */
    private fun insert(target: SelectionTarget.Operand, argument: Int, fields: List<BuilderOperand.FieldRef>): Int {
        val call = target.operand as BuilderOperand.Call
        val at = argument.coerceIn(minimumValue = 1, maximumValue = call.args.size)
        target.write(call.copy(args = call.args.take(n = at) + fields + call.args.drop(n = at)))
        return at
    }

    companion object {

        /** `sumByKey` takes the key and at least two sources. */
        private const val MIN_SOURCES = 2

        const val TOO_FEW = "sumByKey needs at least two sources. Add another before removing one."
        const val SUM_CHANGED = "This sum has changed in the meantime. Select the row again and retry."

        /** Why no source of [view] can be removed, or null when one can. */
        fun removalRefusal(view: KeyedSumView): String? {
            return if (view.sources.size <= MIN_SOURCES) TOO_FEW else null
        }

        /** [steps] after [count] sources went in at [argument] of the sum at [location]. */
        fun afterInsertion(
            steps: List<SelectionStep>,
            location: List<SelectionStep>,
            argument: Int,
            count: Int,
        ): List<SelectionStep> {
            return remapArgument(steps = steps, location = location) { index ->
                if (index >= argument) index + count else index
            }
        }

        /** [steps] after the source at [argument] of the sum at [location] went; a selection of it ends at the row. */
        fun afterRemoval(
            steps: List<SelectionStep>,
            location: List<SelectionStep>,
            argument: Int,
        ): List<SelectionStep> {
            return remapArgument(steps = steps, location = location) { index ->
                when {
                    index == argument -> null
                    index > argument -> index - 1
                    else -> index
                }
            }
        }

        /** [steps] with the sum argument they pass through mapped by [map]; null from it means "gone". */
        private fun remapArgument(
            steps: List<SelectionStep>,
            location: List<SelectionStep>,
            map: (Int) -> Int?,
        ): List<SelectionStep> {
            if (steps.size <= location.size || steps.subList(fromIndex = 0, toIndex = location.size) != location) {
                return steps
            }
            val argument = steps[location.size] as? SelectionStep.Argument ?: return steps
            val moved = map(argument.index) ?: return emptyList()
            return location + SelectionStep.Argument(index = moved) + steps.drop(n = location.size + 1)
        }
    }
}
