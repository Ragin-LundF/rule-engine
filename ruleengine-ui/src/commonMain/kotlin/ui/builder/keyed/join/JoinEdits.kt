package ui.builder.keyed.join

import ui.builder.BuilderToRuleDsl
import ui.builder.code.CodeSupport
import ui.builder.inspector.InspectorAnchor
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathDecoration
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.keyed.join.JoinOwnPart
import ui.builder.model.keyed.join.JoinView
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.selection.SelectionStep
import ui.builder.selection.SelectionResolver
import ui.builder.selection.SelectionTarget
import ui.util.replaceAt

/**
 * Edits the joins of the row or statement [anchor] in place. A join's inputs are one value however often the row
 * uses it, so every input edit is written to each occurrence of the view, and a rename to every name that reads the
 * input there; nothing else in the row changes. Refusals go to [onMessage] with their reason.
 *
 * Inputs are selected by position, so adding opens the new input, and a removal moves the current selection and
 * the recorded ones along ([selectedSteps] is null when the row is not selected).
 */
@Suppress("LongParameterList")
internal class JoinEdits(
    private val state: BuilderEditorState,
    private val anchor: InspectorAnchor,
    private val support: CodeSupport,
    private val selectedSteps: List<SelectionStep>?,
    private val onSelect: (List<SelectionStep>) -> Unit,
    private val onEdited: () -> Unit,
    private val onMessage: (String) -> Unit,
) {

    /** The catalog the join's inputs read against: the document's, or a filtered collection's elements'. */
    fun fieldsFor(view: JoinView): BuilderCatalog {
        return target(location = view.occurrences.first())?.scope?.catalog ?: BuilderCatalog.Empty
    }

    /** The path operand of each occurrence of [view], as the row holds it now. */
    fun operandsOf(view: JoinView): List<BuilderOperand> {
        return view.occurrences.mapNotNull { location -> target(location = location)?.operand }
    }

    /** Input [index] of [view] reads [source] instead, in every occurrence. */
    fun replaceSource(view: JoinView, index: Int, source: BuilderOperand.FieldRef) {
        val inputs = view.join.inputs.replaceAt(index = index, value = view.join.inputs[index].copy(source = source))
        if (rewrite(view = view, join = view.join.copy(inputs = inputs))) onEdited()
    }

    /** Renames input [index] of [view] to [name] in the join and every read of it; false, said why, when refused. */
    fun rename(view: JoinView, index: Int, name: String): Boolean {
        val from = view.join.inputs[index].alias
        val to = name.trim()
        if (to == from) return true
        val refusal = JoinRewrites.aliasRefusal(
            join = view.join,
            index = index,
            name = to,
            fields = fieldsFor(view = view),
            reserved = support.isReservedWord,
        ) ?: "$from is read by a code-only part. Rename it in Code.".takeIf { readByCode(view = view, name = from) }
        return renameMember(view = view, from = from, to = to, refusal = refusal)
    }

    /** Keys [view] by the member [key] instead, renaming every read of the old key; refused while code reads it. */
    fun setKey(view: JoinView, key: String) {
        val from = view.join.key
        if (key == from) return
        val refusal = "$from is read by a code-only part. Change the key in Code."
            .takeIf { readByCode(view = view, name = from) }
        renameMember(view = view, from = from, to = key, refusal = refusal)
    }

    /** Why input [index] of [view] cannot be removed, or null when it can. */
    fun removalRefusal(view: JoinView, index: Int): String? {
        return JoinRewrites.removalRefusal(
            view = view,
            index = index,
            operands = operandsOf(view = view),
            namesReadBy = support.namesReadBy,
        )
    }

    /** Removes input [index] from every occurrence of [view]; refused with its reason when the DSL needs it. */
    fun remove(view: JoinView, index: Int) {
        removalRefusal(view = view, index = index)?.let { reason -> return onMessage(reason) }
        val inputs = view.join.inputs.filterIndexed { at, _ -> at != index }
        if (!rewrite(view = view, join = view.join.copy(inputs = inputs))) return
        onEdited()
        if (!written()) return
        val remap = { steps: List<SelectionStep> -> afterRemoval(steps = steps, view = view, index = index) }
        support.remapRecordedSteps(state.ruleId, anchorId(), remap)
        selectedSteps?.let { steps -> onSelect(remap(steps)) }
    }

    /** Appends an input reading what the last one reads, under a free name, and opens it to be changed. */
    fun add(view: JoinView) {
        val last = view.join.inputs.last()
        val input = BuilderPathDecoration.Join.Input(
            alias = JoinRewrites.newAlias(join = view.join, fields = fieldsFor(view = view)),
            source = last.source,
        )
        if (!rewrite(view = view, join = view.join.copy(inputs = view.join.inputs + input))) return
        onEdited()
        if (written()) onSelect(JoinRewrites.inputSteps(view = view, index = view.join.inputs.size))
    }

    /** Sets the operator of [part], written by only some uses of [view], in each of those uses and nowhere else. */
    fun setOperator(view: JoinView, part: JoinOwnPart, operator: String) {
        if (part.uses.any { use -> target(location = view.occurrences[use]) == null }) return onMessage(JOIN_CHANGED)
        // Each use resolved after the write before it: a write replaces the operands that hold the next one.
        part.uses.zip(part.parts).forEach { (use, at) ->
            val target = checkNotNull(value = target(location = view.occurrences[use]))
            target.write(JoinRewrites.withPartOperator(operand = target.operand, at = at, operator = operator))
        }
        onEdited()
    }

    private fun renameMember(view: JoinView, from: String, to: String, refusal: String?): Boolean {
        if (refusal != null) {
            onMessage(refusal)
            return false
        }
        val done = rewrite(view = view) { operand ->
            JoinRewrites.renamed(operand = operand, from = from, to = to, namesReadBy = support.namesReadBy)
        }
        if (done) onEdited()
        return done
    }

    /** True when a code-only part of an occurrence would still read the row member [name] after renaming it. */
    private fun readByCode(view: JoinView, name: String): Boolean {
        val names = support.namesReadBy
        return operandsOf(view = view).any { operand ->
            val renamed = JoinRewrites.renamed(operand = operand, from = name, to = "_", namesReadBy = names)
            JoinRewrites.reads(operand = renamed, name = name, namesReadBy = names)
        }
    }

    private fun rewrite(view: JoinView, join: BuilderPathDecoration.Join): Boolean {
        return rewrite(view = view) { operand -> JoinRewrites.withJoin(operand = operand, join = join) }
    }

    /**
     * Writes [change] of each occurrence's operand, one after the other, each resolved after the write before it;
     * false, said why, when an occurrence no longer holds the join.
     */
    private fun rewrite(view: JoinView, change: (BuilderOperand) -> BuilderOperand): Boolean {
        val found = view.occurrences.all { location ->
            target(location = location)?.operand?.let { operand -> JoinRewrites.joinOf(operand = operand) } == view.join
        }
        if (!found) {
            onMessage(JOIN_CHANGED)
            return false
        }
        view.occurrences.forEach { location ->
            val target = checkNotNull(value = target(location = location))
            target.write(change(target.operand))
        }
        return true
    }

    /** True when the open file now holds the rule as [state] writes it. */
    private fun written(): Boolean {
        val block = support.ruleBlock(state.ruleId) ?: return false
        return block.trimEnd() == BuilderToRuleDsl.generate(state = state)?.trimEnd()
    }

    private fun target(location: List<SelectionStep>): SelectionTarget.Operand? {
        val catalog = support.schemaFields()
        val target = when (anchor) {
            is InspectorAnchor.Condition -> SelectionResolver.resolveCondition(
                state = state,
                conditionId = anchor.conditionId,
                steps = location,
                catalog = catalog,
            )

            is InspectorAnchor.Statement -> SelectionResolver.resolveStatement(
                state = state,
                branch = anchor.branch,
                statementId = anchor.statementId,
                steps = location,
                catalog = catalog,
            )
        }
        return target as? SelectionTarget.Operand
    }

    private fun anchorId(): String {
        return when (anchor) {
            is InspectorAnchor.Condition -> anchor.conditionId
            is InspectorAnchor.Statement -> anchor.statementId
        }
    }

    companion object {

        const val JOIN_CHANGED = "This join has changed in the meantime. Select the row again and retry."

        /** [steps] after input [index] of [view] went; a selection of it ends at the row. */
        fun afterRemoval(steps: List<SelectionStep>, view: JoinView, index: Int): List<SelectionStep> {
            val selected = JoinRewrites.selectedInput(view = view, steps = steps) ?: return steps
            return when {
                selected == index -> emptyList()
                selected > index -> JoinRewrites.inputSteps(view = view, index = selected - 1)
                else -> steps
            }
        }
    }
}
