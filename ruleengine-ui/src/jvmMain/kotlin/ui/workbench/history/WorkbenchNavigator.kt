package ui.workbench.history

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import ui.builder.BuilderRulesController
import ui.builder.model.selection.SelectionStep
import ui.editor.rules.RuleEditorState
import ui.project.ProjectWorkspace
import ui.util.Plurals
import ui.workbench.RuleWorkbenchViewModel
import ui.workbench.model.InspectorItem
import ui.workbench.model.RuleWorkbenchState
import ui.workbench.model.WorkbenchAction
import ui.workbench.model.history.AreaView
import ui.workbench.model.history.HistoryStep
import ui.workbench.model.history.RowAnchor
import ui.workbench.model.history.WorkbenchLocation
import ui.workbench.model.mode.AppArea
import ui.workbench.model.mode.RuleMode

/**
 * The one way to jump somewhere: it records where the author was, then gets there through the writers
 * that already own each piece — [ProjectWorkspace.selectEntry] for the entry, the editor state for the
 * rule file, [BuilderRulesController] for the rule, and workbench dispatches for area, mode and selection.
 *
 * Only jumps record: another rule, file, area or entry, or a link such as a check. Selecting a row inside
 * the open view, switching mode tabs, moving the caret and typing never do, so Back skips over them.
 *
 * Restoring writes addresses only, never text, so going back cannot revert an edit. An entry or file switch
 * goes through the same guarded loaders a click would; when one asks about unsaved work, the move waits for
 * the answer ([resumeGuarded]): Discard finishes it, Cancel takes it back. `TestInputState.selectedRuleId`
 * is not part of a location and is never touched.
 */
internal class WorkbenchNavigator(
    private val state: RuleEditorState,
    private val workspace: ProjectWorkspace,
    private val builderRules: BuilderRulesController,
    private val viewModel: RuleWorkbenchViewModel,
    /** The Visual outline's scroll, hoisted so a location can carry and restore it. */
    val canvasScroll: ScrollState,
    /** Where "skipped a place that no longer exists" is said. */
    private val onSkipped: (String) -> Unit,
) {
    private val history = LocationHistory()
    private val staleness = LocationStaleness(state = state)

    /** The project the history describes; another one opened, created or loaded makes it meaningless. */
    private var project = workspace.replacements.value

    /** A move held up by an unsaved-work question. */
    private var guarded: GuardedMove? = null

    private var backFlag: Boolean by mutableStateOf(value = false)
    private var forwardFlag: Boolean by mutableStateOf(value = false)

    /** Snapshot state, so the Back and Forward buttons follow it — including a project replaced meanwhile. */
    val canBack: Boolean
        get() {
            return backFlag && workspace.replacements.value == project
        }
    val canForward: Boolean
        get() {
            return forwardFlag && workspace.replacements.value == project
        }

    /**
     * The location being restored until its rule is on screen: the selection and scroll can only be set
     * once the rule they belong to is the active one. While it is set, the Inspector's reset to the active
     * rule stands back and [settle] writes the selection.
     */
    var pending: WorkbenchLocation? by mutableStateOf(value = null)
        private set

    fun current(): WorkbenchLocation {
        val workbench = viewModel.state.value
        val rule = builderRules.activeState()
        return WorkbenchLocation(
            entryId = state.selectedManifestEntry.value,
            ruleFile = shownRuleFile(),
            view = workbench.viewOf(area = workbench.appArea),
            ruleId = builderRules.selectedId.value.ifBlank { null },
            inspectorItem = workbench.selectedInspectorItem,
            canvasScroll = canvasScroll.value,
            rowAnchor = PositionalSelection.anchorOf(item = workbench.selectedInspectorItem, state = rule),
        )
    }

    /** Records where the author is, unless [to] is that same place, and goes to [to]. */
    fun navigate(to: WorkbenchLocation) {
        resetIfReplaced()
        val left = current()
        val leaving = left.takeIf { to.copy(canvasScroll = left.canvasScroll) != left }
        go(target = to, onArrived = { leaving?.let(::record) }, onCancelled = {})
    }

    fun showArea(area: AppArea) {
        val here = current()
        navigate(to = here.copy(view = viewModel.state.value.viewOf(area = area)))
    }

    /**
     * A rule picked in the navigator, the ribbon or a producer link, loading its file first when another one
     * is open. A null [relativePath] means the rule is in the open buffer.
     */
    fun openRule(relativePath: String?, ruleId: String) {
        val here = current()
        // In "All files" the buffer already holds every rule of the entry, so there is nothing to load —
        // and loading one file would replace the buffer with that file alone. A buffer without a manifest
        // is listed as "current".
        val inBuffer = state.showAllRules.value || relativePath == null || relativePath == CURRENT_BUFFER
        val file = if (inBuffer) here.ruleFile else relativePath
        navigate(to = here.toRule(ruleId = ruleId).copy(ruleFile = file))
    }

    /** A rule picked in the table, shown where it is edited. */
    fun openRuleInBuilder(ruleId: String) {
        navigate(to = current().toRule(ruleId = ruleId).copy(view = AreaView.Rules(mode = RuleMode.BUILDER)))
    }

    /**
     * A condition leaf of a rule tree: the rule opens in the Builder with the row at [anchor] selected. The row
     * is found by its position and the way it is written, as a restored location finds it, because the diagram
     * knows no row ids.
     */
    fun openCondition(ruleId: String, anchor: RowAnchor) {
        val place = current().toRule(ruleId = ruleId)
        navigate(
            to = place.copy(
                view = AreaView.Rules(mode = RuleMode.BUILDER),
                inspectorItem = InspectorItem.Condition(conditionId = UNRESOLVED_ROW),
                rowAnchor = anchor,
            ),
        )
    }

    /** The binding chip: another rule file, or the whole entry when [relativePath] is null. */
    fun openRuleFile(relativePath: String?) {
        // No rule id: the rule of the file being left is not in the next one, and waiting for it to parse
        // there would hold the selection forever. The selection sync picks the new file's rule.
        navigate(
            to = current().copy(
                ruleFile = relativePath,
                ruleId = null,
                inspectorItem = null,
                rowAnchor = null,
                canvasScroll = 0,
            ),
        )
    }

    /**
     * Moves the recorded selections inside row [rowId] (a condition or a statement) of rule [ruleId] in this entry
     * with [remap], after an edit of the open rule moved the parts they address. Their row anchors are taken again
     * from the edited rule, so a later re-parse still finds the row.
     */
    fun remapSteps(ruleId: String, rowId: String, remap: (List<SelectionStep>) -> List<SelectionStep>) {
        val rule = builderRules.activeState()
        val entryId = state.selectedManifestEntry.value
        history.remap { location ->
            val inRule = location.ruleId == ruleId && location.entryId == entryId && rule.ruleId == ruleId
            val moved = when (val item = location.inspectorItem) {
                is InspectorItem.Condition if inRule && item.conditionId == rowId ->
                    item.copy(steps = remap(item.steps))

                is InspectorItem.Statement if inRule && item.statementId == rowId ->
                    item.copy(steps = remap(item.steps))

                else -> return@remap location
            }
            location.copy(inspectorItem = moved, rowAnchor = PositionalSelection.anchorOf(item = moved, state = rule))
        }
    }

    /** A declaration a check names, selected in its area. */
    fun select(item: InspectorItem) {
        navigate(to = current().copy(inspectorItem = item, rowAnchor = null))
    }

    /**
     * Another manifest entry. The entry decides which file opens, so the jump is recorded once it happened
     * rather than described up front — also when it happens later, after the unsaved-work question.
     */
    fun selectEntry(entryId: String) {
        switchEntry(entryId = entryId, onArrived = {}) { workspace.selectEntry(entryId = entryId) }
    }

    /** "New entry…": a fresh entry, shown in the Manifest area where it gets its name — one step back. */
    fun addEntry() {
        val entryId = workspace.suggestEntryId()
        val manifest = viewModel.state.value.viewOf(area = AppArea.MANIFEST)
        switchEntry(entryId = entryId, onArrived = { show(view = manifest) }) {
            workspace.addEntry(entryId = entryId)
        }
    }

    /** Records the place left once [switch] has landed on [entryId], now or after the unsaved-work question. */
    private fun switchEntry(entryId: String, onArrived: () -> Unit, switch: () -> Unit) {
        resetIfReplaced()
        val left = current()
        switch()
        val arrived = { state.selectedManifestEntry.value == entryId }
        val finish = {
            onArrived()
            record(left = left)
        }
        when {
            arrived() -> finish()
            workspace.dialog.value != null -> guarded = GuardedMove(
                target = null,
                arrived = arrived,
                onArrived = finish,
                onCancelled = {},
            )
        }
    }

    fun back() {
        resetIfReplaced()
        step(outcome = history.back(current = current(), isStale = staleness::isStale))
    }

    fun forward() {
        resetIfReplaced()
        step(outcome = history.forward(current = current(), isStale = staleness::isStale))
    }

    /** Forgets every location: they belonged to a project that is no longer open. */
    fun reset() {
        history.clear()
        guarded = null
        pending = null
        project = workspace.replacements.value
        refreshFlags()
    }

    /**
     * Continues a move that waited for an unsaved-work question, once nothing is asking any more: the
     * switch happened (Discard, or Save) and the rest of the location is applied, or it did not (Cancel)
     * and the move is taken back. Called whenever the dialog, the pending file switch, the entry or the
     * file changes.
     */
    fun resumeGuarded() {
        val held = guarded ?: return
        if (isAsking()) {
            return
        }
        guarded = null
        if (!held.arrived()) {
            held.onCancelled()
            return
        }
        val target = held.target
        if (target == null) {
            held.onArrived()
        } else {
            go(target = target, onArrived = held.onArrived, onCancelled = held.onCancelled)
        }
    }

    /**
     * Finishes [pending] once [activeRuleId] is its rule: selection first, then the scroll, once the rule
     * and its open editor have been laid out and the scroll range fits them. True when a location was
     * finished.
     */
    suspend fun settle(activeRuleId: String): Boolean {
        resetIfReplaced()
        val target = pending ?: return false
        if (target.view is AreaView.Rules && target.ruleId != null && target.ruleId != activeRuleId) {
            return false
        }
        val resolved = PositionalSelection.resolve(
            item = target.inspectorItem,
            anchor = target.rowAnchor,
            state = builderRules.activeState(),
        )
        val selection = when {
            target.view !is AreaView.Rules -> resolved
            // A row that is gone, or a location without one, leaves the rule itself selected.
            else -> resolved ?: activeRuleId.ifBlank { null }?.let { id -> InspectorItem.Rule(id = id) }
        }
        selection?.let { item -> viewModel.dispatch(action = WorkbenchAction.SelectInspectorItem(item = item)) }
        if (target.view == AreaView.Rules(mode = RuleMode.BUILDER)) {
            // The open editor grows the outline a frame or two later; scrolling earlier would clamp short.
            var frames = 0
            while (canvasScroll.maxValue < target.canvasScroll && frames++ < MAX_LAYOUT_FRAMES) {
                withFrameNanos { }
            }
            canvasScroll.scrollTo(value = target.canvasScroll)
        }
        // Cleared last: it keys the calling effect, and clearing it first would cancel the scroll.
        pending = null
        return true
    }

    private fun step(outcome: HistoryStep) {
        refreshFlags()
        if (outcome.skipped > 0) {
            onSkipped(skippedMessage(count = outcome.skipped))
        }
        val target = outcome.target ?: return
        go(
            target = target,
            onArrived = {},
            onCancelled = {
                history.undoLastStep()
                refreshFlags()
            },
        )
    }

    /** Restores [target], or holds the move when a guarded switch asks first. */
    private fun go(target: WorkbenchLocation, onArrived: () -> Unit, onCancelled: () -> Unit) {
        val arrived = restore(location = target)
        when {
            arrived == null -> onArrived()
            isAsking() -> guarded = GuardedMove(
                target = target,
                arrived = arrived,
                onArrived = onArrived,
                onCancelled = onCancelled,
            )

            else -> onCancelled()
        }
    }

    /** Null when [location] is shown, else what tells later whether the blocked switch happened. */
    private fun restore(location: WorkbenchLocation): (() -> Boolean)? {
        val entryId = location.entryId
        if (entryId != null && entryId != state.selectedManifestEntry.value) {
            workspace.selectEntry(entryId = entryId)
            if (state.selectedManifestEntry.value != entryId) {
                return { state.selectedManifestEntry.value == entryId }
            }
        }
        val fileChanged = openFile(relativePath = location.ruleFile)
        if (state.pendingRuleFileSwitch.value != null) {
            return { shownRuleFile() == location.ruleFile }
        }
        location.ruleId?.let { ruleId ->
            if (fileChanged) builderRules.selectWhenParsed(ruleId = ruleId) else builderRules.select(ruleId = ruleId)
        }
        show(view = location.view)
        pending = location
        return null
    }

    /** True when a load happened, so the rule has to wait for the new text to parse. */
    private fun openFile(relativePath: String?): Boolean {
        if (relativePath == shownRuleFile()) {
            return false
        }
        if (relativePath == null) {
            state.loadAllRuleFilesForCurrentEntry()
        } else {
            state.loadSingleManifestRuleFile(relativePath = relativePath)
        }
        // The All-files buffer holds edits: the switch waits for the discard question.
        return state.pendingRuleFileSwitch.value == null
    }

    private fun show(view: AreaView) {
        val (area, mode) = when (view) {
            is AreaView.Rules -> AppArea.RULES to WorkbenchAction.SelectRuleMode(mode = view.mode)
            is AreaView.Schema -> AppArea.SCHEMA to WorkbenchAction.SelectSchemaMode(mode = view.mode)
            is AreaView.Actions -> AppArea.ACTIONS to WorkbenchAction.SelectActionMode(mode = view.mode)
            is AreaView.Manifest -> AppArea.MANIFEST to WorkbenchAction.SelectManifestMode(mode = view.mode)
            AreaView.Samples -> AppArea.SAMPLES to null
            AreaView.Settings -> AppArea.SETTINGS to null
        }
        viewModel.dispatch(action = WorkbenchAction.SelectAppArea(area = area))
        mode?.let { action -> viewModel.dispatch(action = action) }
    }

    private fun isAsking(): Boolean {
        return workspace.dialog.value != null || state.pendingRuleFileSwitch.value != null
    }

    private fun record(left: WorkbenchLocation) {
        history.record(left = left)
        refreshFlags()
    }

    private fun resetIfReplaced() {
        if (workspace.replacements.value != project) {
            reset()
        }
    }

    private fun shownRuleFile(): String? {
        return state.selectedManifestRuleFile.value.takeUnless { state.showAllRules.value }
    }

    private fun refreshFlags() {
        backFlag = history.canBack
        forwardFlag = history.canForward
    }

    private fun RuleWorkbenchState.viewOf(area: AppArea): AreaView {
        return when (area) {
            AppArea.RULES -> AreaView.Rules(mode = ruleMode)
            AppArea.SCHEMA -> AreaView.Schema(mode = schemaMode)
            AppArea.ACTIONS -> AreaView.Actions(mode = actionMode)
            AppArea.MANIFEST -> AreaView.Manifest(mode = manifestMode)
            AppArea.SAMPLES -> AreaView.Samples
            AppArea.SETTINGS -> AreaView.Settings
        }
    }

    /**
     * A move waiting for an answer. [target] is null for an entry switch whose landing place the entry
     * decides; [arrived] tells, once nothing is asking any more, whether the switch happened.
     */
    private class GuardedMove(
        val target: WorkbenchLocation?,
        val arrived: () -> Boolean,
        val onArrived: () -> Unit,
        val onCancelled: () -> Unit,
    )

    private companion object {
        /** The rule tree's name for a buffer that is not a manifest file. */
        const val CURRENT_BUFFER = "current"

        /** How long to wait for the outline to reach the restored offset; a rule that shrank stops short. */
        const val MAX_LAYOUT_FRAMES = 10
    }
}

/** A row id no row has, so the anchor decides which row is meant. */
private const val UNRESOLVED_ROW = ""

private fun WorkbenchLocation.toRule(ruleId: String): WorkbenchLocation {
    return copy(ruleId = ruleId, inspectorItem = InspectorItem.Rule(id = ruleId), rowAnchor = null, canvasScroll = 0)
}

private fun skippedMessage(count: Int): String {
    val verb = if (count == 1) "exists" else "exist"
    return "Skipped $count place${Plurals.suffix(count = count)} that no longer $verb"
}
