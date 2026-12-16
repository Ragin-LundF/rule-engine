package ui.project

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.CoroutineScope
import ui.builder.BuilderRulesController
import ui.editor.rules.RuleEditorState
import ui.manifest.model.ManifestEditorState
import ui.project.manifest.toEditorState
import ui.project.model.dialog.PendingProjectAction
import ui.project.model.dialog.ProjectDialog
import ui.workbench.RuleWorkbenchViewModel
import ui.workbench.history.WorkbenchNavigator
import ui.workbench.model.mode.AppArea
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * The invariant nothing asserted, which is why four desyncs survived:
 * `session.activeEntryId == state.selectedManifestEntry`.
 *
 * There are three separate notions of "the selected entry" and nothing observes them into agreement —
 * the session's is the save target, the editor's is what every read of the parsed manifest goes through.
 * When they disagree, `currentEntryRulePaths()` looks up an id the manifest no longer has, finds nothing,
 * and the next `loadRuleFiles` writes an empty map over the working copy. That is silent data loss, not a
 * cosmetic drift, which is what makes this worth a test of its own.
 */
class ManifestSessionSyncTest {

    private fun openedWorkspace(root: Path = createProject()): Pair<ProjectWorkspace, RuleEditorState> {
        val state = RuleEditorState(scope = CoroutineScope(context = EmptyCoroutineContext))
        val workspace = ProjectWorkspace(
            state = state,
            chooseManifestToOpen = { root.resolve("manifest.yaml") },
        )
        workspace.openProject()
        return workspace to state
    }

    private fun assertInStep(workspace: ProjectWorkspace, state: RuleEditorState, after: String) {
        assertEquals(
            expected = workspace.session.value?.activeEntryId,
            actual = state.selectedManifestEntry.value,
            message = "the session and the editor disagree about the active entry after $after",
        )
    }

    @Test
    fun `opening a project puts the two in step`() {
        val (workspace, state) = openedWorkspace()

        assertEquals(expected = "default", actual = state.selectedManifestEntry.value)
        assertInStep(workspace = workspace, state = state, after = "open")
    }

    /**
     * The case that lost data. Renaming the active entry leaves every path alone, so nothing reloads —
     * and the editor's selection used to keep pointing at the id that no longer exists.
     */
    @Test
    fun `renaming the active entry keeps the two in step`() {
        val (workspace, state) = openedWorkspace()
        val before = state.inMemoryRuleFiles.value

        workspace.applyManifestEditorState(edited = renamed(workspace = workspace, to = "renamed"))

        assertEquals(expected = "renamed", actual = workspace.session.value?.activeEntryId)
        assertInStep(workspace = workspace, state = state, after = "a rename")
        assertTrue(
            actual = before.isNotEmpty(),
            message = "the fixture loaded no rule files, so this test would prove nothing",
        )
    }

    /** And the consequence, stated as the consequence: the working copy survives the rename. */
    @Test
    fun `renaming the active entry does not empty the working copy`() {
        val (workspace, state) = openedWorkspace()
        val before = state.inMemoryRuleFiles.value

        workspace.applyManifestEditorState(edited = renamed(workspace = workspace, to = "renamed"))
        // What the rule tree and every entry-wide action go through.
        state.loadRuleFiles(relativePaths = state.currentEntryRulePathsForTest())

        assertEquals(expected = before.keys, actual = state.inMemoryRuleFiles.value.keys)
        assertTrue(actual = state.ruleValue.value.text.contains(other = "opened-rule"))
    }

    @Test
    fun `adding an entry and switching to it keeps the two in step`() {
        val (workspace, state) = openedWorkspace()

        workspace.addEntry(entryId = "second")

        assertEquals(expected = "second", actual = workspace.session.value?.activeEntryId)
        assertInStep(workspace = workspace, state = state, after = "adding an entry")
    }

    @Test
    fun `switching back to the first entry keeps the two in step`() {
        val (workspace, state) = openedWorkspace()
        workspace.addEntry(entryId = "second")

        workspace.selectEntry(entryId = "default")

        assertInStep(workspace = workspace, state = state, after = "switching entry")
        assertEquals(expected = "default", actual = state.selectedManifestEntry.value)
    }

    /** Back and Forward across entries go through the same guarded switch, so the pair stays in step. */
    @Test
    fun `a history jump across entries keeps the two in step`() {
        val (workspace, state) = openedWorkspace()
        val navigator = navigatorFor(workspace = workspace, state = state)
        workspace.addEntry(entryId = "second")
        navigator.selectEntry(entryId = "default")

        navigator.back()

        assertEquals(expected = "second", actual = state.selectedManifestEntry.value)
        assertInStep(workspace = workspace, state = state, after = "going back to an entry")

        navigator.forward()

        assertEquals(expected = "default", actual = state.selectedManifestEntry.value)
        assertInStep(workspace = workspace, state = state, after = "going forward to an entry")
    }

    /** The dirty buffer makes the switch ask first; Back waits for the answer instead of losing the step. */
    @Test
    fun `back across entries with unsaved edits goes once the edits are discarded`() {
        val (workspace, state) = openedWorkspace()
        val navigator = navigatorFor(workspace = workspace, state = state)
        workspace.addEntry(entryId = "second")
        navigator.selectEntry(entryId = "default")
        state.schemaText.value = "fields: {}"

        navigator.back()
        assertEquals(expected = "default", actual = state.selectedManifestEntry.value)
        workspace.onUnsavedChangesDiscard(pending = askedFor(workspace = workspace))
        navigator.resumeGuarded()

        assertEquals(expected = "second", actual = state.selectedManifestEntry.value)
        assertInStep(workspace = workspace, state = state, after = "going back past the question")
        assertFalse(actual = navigator.canBack)
        assertTrue(actual = navigator.canForward)
    }

    @Test
    fun `cancelling the question keeps the place to go back to`() {
        val (workspace, state) = openedWorkspace()
        val builderRules = BuilderRulesController(ruleText = { state.ruleValue.value.text }, onRuleTextChange = {})
        val navigator = navigatorFor(workspace = workspace, state = state, builderRules = builderRules)
        workspace.addEntry(entryId = "second")
        navigator.selectEntry(entryId = "default")
        state.schemaText.value = "fields: {}"

        navigator.back()
        workspace.dismissDialog()
        navigator.resumeGuarded()

        assertEquals(expected = "default", actual = state.selectedManifestEntry.value)
        assertTrue(actual = navigator.canBack)
        assertFalse(actual = navigator.canForward)
        assertEquals(expected = "", actual = builderRules.pendingId.value)
    }

    @Test
    fun `an entry switch confirmed with discard is a place to go back to`() {
        val (workspace, state) = openedWorkspace()
        val navigator = navigatorFor(workspace = workspace, state = state)
        workspace.addEntry(entryId = "second")
        state.schemaText.value = "fields: {}"

        navigator.selectEntry(entryId = "default")
        assertFalse(actual = navigator.canBack, message = "recorded before the question was answered")
        workspace.onUnsavedChangesDiscard(pending = askedFor(workspace = workspace))
        navigator.resumeGuarded()

        assertEquals(expected = "default", actual = state.selectedManifestEntry.value)
        assertTrue(actual = navigator.canBack)
    }

    @Test
    fun `adding an entry with unsaved edits asks first, and cancel keeps the edits and adds nothing`() {
        val (workspace, state) = openedWorkspace()
        state.schemaText.value = UNSAVED_SCHEMA

        workspace.addEntry(entryId = "second")

        assertEquals(
            expected = PendingProjectAction.AddEntry(entryId = "second"),
            actual = askedFor(workspace = workspace),
        )
        workspace.dismissDialog()
        assertEquals(expected = UNSAVED_SCHEMA, actual = state.schemaText.value)
        assertEquals(expected = listOf("default"), actual = workspace.session.value?.entries?.map { it.id })
        assertInStep(workspace = workspace, state = state, after = "cancelling a new entry")
    }

    @Test
    fun `back after new entry returns to the previous entry`() {
        val (workspace, state) = openedWorkspace()
        val navigator = navigatorFor(workspace = workspace, state = state)

        navigator.addEntry()
        assertEquals(expected = "entry-2", actual = state.selectedManifestEntry.value)
        navigator.back()

        assertEquals(expected = "default", actual = state.selectedManifestEntry.value)
        assertInStep(workspace = workspace, state = state, after = "going back from a new entry")
    }

    @Test
    fun `a new entry confirmed with discard is one step back, cancelled it is none`() {
        val (workspace, state) = openedWorkspace()
        val viewModel = RuleWorkbenchViewModel()
        val navigator = navigatorFor(workspace = workspace, state = state, viewModel = viewModel)
        state.schemaText.value = UNSAVED_SCHEMA

        navigator.addEntry()
        workspace.dismissDialog()
        navigator.resumeGuarded()
        assertEquals(expected = "default", actual = state.selectedManifestEntry.value)
        assertFalse(actual = navigator.canBack, message = "a cancelled new entry was recorded")
        assertEquals(expected = AppArea.RULES, actual = viewModel.state.value.appArea)

        navigator.addEntry()
        workspace.onUnsavedChangesDiscard(pending = askedFor(workspace = workspace))
        navigator.resumeGuarded()
        assertEquals(expected = "entry-2", actual = state.selectedManifestEntry.value)
        assertEquals(expected = AppArea.MANIFEST, actual = viewModel.state.value.appArea)
        navigator.back()

        assertEquals(expected = "default", actual = state.selectedManifestEntry.value)
        assertFalse(actual = navigator.canBack)
    }

    /** Back from an edited All-files buffer to one file asks first; Discard lets the step finish. */
    @Test
    fun `back from edited all files goes once the edits are discarded`() {
        val (navigator, state) = allFilesWithEdits()

        navigator.back()
        assertEquals(expected = MAIN_RULE_FILE, actual = state.pendingRuleFileSwitch.value)
        state.discardAllFilesEditsAndOpenPending()
        navigator.resumeGuarded()

        assertFalse(actual = state.showAllRules.value)
        assertEquals(expected = MAIN_RULE_FILE, actual = state.selectedManifestRuleFile.value)
        assertFalse(actual = state.ruleValue.value.text.contains(other = ALL_FILES_EDIT))
        assertFalse(actual = navigator.canBack)
        assertTrue(actual = navigator.canForward)
    }

    @Test
    fun `cancelling the discard question keeps all files, the edits and the place to go back to`() {
        val (navigator, state) = allFilesWithEdits()

        navigator.back()
        // What the dialog's Cancel does.
        state.pendingRuleFileSwitch.value = null
        navigator.resumeGuarded()

        assertTrue(actual = state.showAllRules.value)
        assertTrue(actual = state.ruleValue.value.text.contains(other = ALL_FILES_EDIT))
        assertTrue(actual = navigator.canBack)
        assertFalse(actual = navigator.canForward)
    }

    /** Places of the project that was open before mean nothing in the one opened over it. */
    @Test
    fun `opening a project again forgets the places of the last one`() {
        val (workspace, state) = openedWorkspace()
        val navigator = navigatorFor(workspace = workspace, state = state)
        workspace.addEntry(entryId = "second")
        navigator.selectEntry(entryId = "default")
        assertTrue(actual = navigator.canBack)

        workspace.openProject()
        workspace.dialog.value?.let { workspace.onUnsavedChangesDiscard(pending = askedFor(workspace = workspace)) }

        assertFalse(actual = navigator.canBack)
    }

    /** Editing something other than the id must not disturb the pair either. */
    @Test
    fun `editing the manifest name keeps the two in step`() {
        val (workspace, state) = openedWorkspace()
        val current = workspace.session.value!!.toEditorState()

        workspace.applyManifestEditorState(edited = current.copy(name = "renamed-project"))

        assertInStep(workspace = workspace, state = state, after = "renaming the project")
    }

    private fun navigatorFor(
        workspace: ProjectWorkspace,
        state: RuleEditorState,
        builderRules: BuilderRulesController = BuilderRulesController(
            ruleText = { state.ruleValue.value.text },
            onRuleTextChange = {},
        ),
        viewModel: RuleWorkbenchViewModel = RuleWorkbenchViewModel(),
    ): WorkbenchNavigator {
        return WorkbenchNavigator(
            state = state,
            workspace = workspace,
            builderRules = builderRules,
            viewModel = viewModel,
            canvasScroll = ScrollState(initial = 0),
            onSkipped = {},
        )
    }

    /** One file open, then All files, then an edit there: the step back to the file has to ask. */
    private fun allFilesWithEdits(): Pair<WorkbenchNavigator, RuleEditorState> {
        val (workspace, state) = openedWorkspace(root = createProject(secondRuleFile = true))
        val navigator = navigatorFor(workspace = workspace, state = state)
        navigator.openRuleFile(relativePath = MAIN_RULE_FILE)
        navigator.openRuleFile(relativePath = null)
        assertTrue(actual = state.showAllRules.value, message = "the test needs the All-files buffer")
        state.ruleValue.value = TextFieldValue(text = state.ruleValue.value.text + ALL_FILES_EDIT)
        return navigator to state
    }

    private fun askedFor(workspace: ProjectWorkspace): PendingProjectAction {
        return assertIs<ProjectDialog.UnsavedChanges>(value = workspace.dialog.value).pending
    }

    private fun renamed(workspace: ProjectWorkspace, to: String): ManifestEditorState {
        val current = workspace.session.value!!.toEditorState()
        val active = workspace.session.value!!.activeEntryId
        return current.copy(
            entries = current.entries.map { entry ->
                if (entry.id == active) entry.copy(id = to) else entry
            },
        )
    }

    private fun createProject(secondRuleFile: Boolean = false): Path {
        val root = Files.createTempDirectory("manifest-sync")
        Files.createDirectories(root.resolve("rules"))
        if (secondRuleFile) {
            Files.writeString(
                root.resolve(SECOND_RULE_FILE),
                """
                    rule "second-rule" {
                      when purpose equals "own"
                      then label "own"
                    }
                """.trimIndent(),
            )
        }
        Files.writeString(
            root.resolve(MAIN_RULE_FILE),
            """
                rule "opened-rule" {
                  when purpose equals "rent"
                  then label "rent"
                }
            """.trimIndent(),
        )
        Files.writeString(
            root.resolve("manifest.yaml"),
            """
                entries:
                  - id: default
                    rules:
                      - $MAIN_RULE_FILE
            """.trimIndent() + if (secondRuleFile) "\n      - $SECOND_RULE_FILE" else "",
        )
        return root
    }
}

/** Reaches the private lookup the desync corrupted, without widening it for production code. */
private fun RuleEditorState.currentEntryRulePathsForTest(): List<String> =
    parsedManifest.value?.entries
        ?.find { entry -> entry.id == selectedManifestEntry.value }
        ?.rules
        .orEmpty()

private const val MAIN_RULE_FILE = "rules/main.rule"
private const val SECOND_RULE_FILE = "rules/second.rule"
private const val ALL_FILES_EDIT = "\n# edited in All files\n"
private const val UNSAVED_SCHEMA = "fields: {}"
