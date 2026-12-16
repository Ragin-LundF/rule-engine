package ui.workbench.diagram

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ruleengine.dsl.ast.rule.RuleAst
import ui.diagrams.model.DiagramData
import ui.diagrams.model.DiagramViewKind
import ui.diagrams.model.RunModel
import ui.diagrams.model.editedBufferRun
import ui.diagrams.model.runOf
import ui.editor.rules.RuleEditorState

/**
 * Gathers the slices of [RuleEditorState] the diagram views read into one [DiagramData].
 *
 * Lives here rather than in `ui.diagrams.model` so the model package stays free of the editor state,
 * and rather than inline in the canvas so the detached full-view window builds the same thing from
 * the same place. Remembered, so a recomposition that changed none of what it reads builds nothing.
 *
 * @param rules The rules already parsed for the current scope, passed in because the caller derives
 *   them from the live editor buffer and re-parsing here would double the work on every keystroke.
 */
@Composable
fun rememberDiagramData(state: RuleEditorState, rules: List<RuleAst>): DiagramData {
    val entryId = state.selectedManifestEntry.value
    val manifest = state.parsedManifest.value
    val entry = remember(manifest, entryId) { manifest?.entries?.find { candidate -> candidate.id == entryId } }
    val run = if (state.diagramView.value == DiagramViewKind.RUN && entryId != null) {
        rememberRunModel(state = state, paths = entry?.rules.orEmpty())
    } else {
        RunModel()
    }
    val allFiles = state.showAllRules.value
    val openFile = state.selectedManifestRuleFile.value.takeUnless { allFiles }
    val schema = state.ruleSchema
    val ruleText = state.ruleValue.value.text
    val scope = state.activeScope
    return remember(rules, run, entry, entryId, allFiles, openFile, schema, ruleText, scope) {
        DiagramData(
            rules = rules,
            run = run,
            entryId = entryId,
            schemaPath = entry?.schema,
            actionsPath = entry?.actions,
            schema = schema,
            entryWide = allFiles,
            ruleText = ruleText,
            openFile = openFile,
            scope = scope,
        )
    }
}

/**
 * The entry's files for the run view: every file of the entry whichever one is open, so the numbering is the
 * engine's and does not depend on what the editor shows.
 *
 * Reads the working copy in composition. Only when a file the editor never opened is not in it is the disk
 * read, and then off composition, with the memory-only run shown until it arrives.
 */
@Composable
private fun rememberRunModel(state: RuleEditorState, paths: List<String>): RunModel {
    val text = state.ruleValue.value.text
    val inMemory = state.inMemoryRuleFiles.value
    val allFiles = state.showAllRules.value
    val openFile = state.selectedManifestRuleFile.value
    val fromMemory = remember(text, inMemory, allFiles, openFile, paths) {
        runFromMemory(state = state, paths = paths)
    }
    if (fromMemory.complete) {
        return fromMemory.run
    }
    return produceState(initialValue = fromMemory.run, text, inMemory, openFile, paths) {
        val saved = withContext(Dispatchers.IO) { state.ruleTextsForCurrentEntryWithOpenBuffer().toMap() }
        value = runOf(files = paths.map { path -> path to saved[path] })
    }.value
}

private class MemoryRun(val run: RunModel, val complete: Boolean)

private fun runFromMemory(state: RuleEditorState, paths: List<String>): MemoryRun {
    val text = state.ruleValue.value.text
    if (state.allFilesBufferHasEdits()) {
        return MemoryRun(run = editedBufferRun(text = text), complete = true)
    }
    val open = state.selectedManifestRuleFile.value.takeUnless { state.showAllRules.value }
    val files = paths.map { path -> path to if (path == open) text else state.inMemoryRuleFiles.value[path] }
    val complete = open == null || files.none { (_, content) -> content == null }
    return MemoryRun(run = runOf(files = files), complete = complete)
}
