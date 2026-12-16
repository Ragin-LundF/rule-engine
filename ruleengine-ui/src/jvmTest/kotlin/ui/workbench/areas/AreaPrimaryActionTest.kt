package ui.workbench.areas

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import ui.AppTheme
import ui.Bg
import ui.actions.model.ActionEditorState
import ui.builder.BuilderRulesController
import ui.dock.DockController
import ui.editor.rules.RuleEditorState
import ui.project.ProjectWorkspace
import ui.project.model.dialog.PendingProjectAction
import ui.project.model.dialog.ProjectDialog
import ui.schema.model.SchemaEditorState
import ui.theme.LocalWindowSize
import ui.workbench.RuleWorkbenchViewModel
import ui.workbench.history.WorkbenchNavigator
import ui.workbench.model.mode.ActionMode
import ui.workbench.model.mode.ManifestMode
import ui.workbench.model.mode.SchemaMode
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The primary action at the end of the Schema, Actions and Manifest bars (C-08) runs that area's add flow. */
@OptIn(ExperimentalTestApi::class)
class AreaPrimaryActionTest {

    private val tempRoots = mutableListOf<Path>()

    @AfterTest
    fun deleteTempProjects() {
        tempRoots.forEach { root -> root.toFile().deleteRecursively() }
    }

    @Test
    fun `+ Field appends a field under a free name and inspects it`() {
        val state = newState()
        val dock = dock()
        val workspace = ProjectWorkspace(state = state)
        val inspected = mutableListOf<String>()

        runArea(
            area = {
                SchemaAreaContent(
                    state = state,
                    workspace = workspace,
                    mode = SchemaMode.VISUAL,
                    onModeChange = {},
                    expandedDiagramRules = emptyList(),
                    dock = dock,
                    onInspectField = { path -> inspected.add(element = path) },
                    onSelectCheck = null,
                )
            },
            actions = {
                onNodeWithContentDescription(label = "+ Field").performClick()
                onNodeWithContentDescription(label = "+ Field").performClick()
                waitForIdle()
            },
        )

        assertEquals(expected = listOf("field", "field2"), actual = state.schemaEditor.state.fields.map { it.path })
        assertEquals(expected = listOf("field", "field2"), actual = inspected)
    }

    /** In Code the text is the source, and its next re-parse would drop a field added to the model. */
    @Test
    fun `+ Field is off in Code and says why`() {
        assertSchemaRefused(mode = SchemaMode.YAML, readOnly = false, reason = "Switch to Visual to add a field")
    }

    @Test
    fun `+ Field is off on a read-only schema and says why`() {
        assertSchemaRefused(mode = SchemaMode.VISUAL, readOnly = true, reason = "Read-only schema: add fields in Code")
    }

    @Test
    fun `+ Action is off in Code and says why`() {
        assertActionsRefused(mode = ActionMode.YAML, readOnly = false, reason = "Switch to Visual to add an action")
    }

    @Test
    fun `+ Action is off on read-only actions and says why`() {
        assertActionsRefused(
            mode = ActionMode.VISUAL,
            readOnly = true,
            reason = "Read-only actions: add actions in Code",
        )
    }

    @Test
    fun `+ Action appends an action and inspects it`() {
        val state = newState()
        val dock = dock()
        val workspace = ProjectWorkspace(state = state)
        val inspected = mutableListOf<String>()

        runArea(
            area = {
                ActionsAreaContent(
                    state = state,
                    workspace = workspace,
                    mode = ActionMode.VISUAL,
                    onModeChange = {},
                    expandedDiagramRules = emptyList(),
                    dock = dock,
                    onInspectAction = { name -> inspected.add(element = name) },
                    onSelectCheck = null,
                )
            },
            actions = {
                onNodeWithContentDescription(label = "+ Action").performClick()
                waitForIdle()
            },
        )

        assertEquals(expected = listOf("action"), actual = state.actionEditor.state.actions.map { it.name })
        assertEquals(expected = listOf("action"), actual = inspected)
    }

    /** "+ Entry" is the navigator's add: it asks about unsaved work first and is one step to go back from. */
    @Test
    fun `+ Entry asks about unsaved work and is recorded as a step`() {
        val state = newState()
        val dock = dock()
        val workspace = openedProject(state = state)
        val navigator = WorkbenchNavigator(
            state = state,
            workspace = workspace,
            builderRules = BuilderRulesController(ruleText = { state.ruleValue.value.text }, onRuleTextChange = {}),
            viewModel = RuleWorkbenchViewModel(),
            canvasScroll = ScrollState(initial = 0),
            onSkipped = {},
        )
        state.ruleValue.value = TextFieldValue(text = state.ruleValue.value.text + "\n# edited")

        runArea(
            area = {
                ManifestAreaContent(
                    state = state,
                    workspace = workspace,
                    dock = dock,
                    mode = ManifestMode.BUILDER,
                    onModeChange = {},
                    onSelectEntry = {},
                    onAddEntry = navigator::addEntry,
                )
            },
            actions = {
                onNodeWithContentDescription(label = "+ Entry").performClick()
                waitForIdle()
            },
        )

        val asked = assertIs<ProjectDialog.UnsavedChanges>(value = workspace.dialog.value)
        assertEquals(expected = PendingProjectAction.AddEntry(entryId = "entry-2"), actual = asked.pending)
        assertEquals(expected = "default", actual = state.selectedManifestEntry.value)

        workspace.onUnsavedChangesDiscard(pending = asked.pending)
        navigator.resumeGuarded()
        assertEquals(expected = "entry-2", actual = state.selectedManifestEntry.value)
        assertTrue(actual = navigator.canBack, message = "the new entry was not recorded")

        navigator.back()
        assertEquals(expected = "default", actual = state.selectedManifestEntry.value)
    }

    /** The text tab keeps its own copy of the manifest; its next re-parse would drop an entry added behind it. */
    @Test
    fun `+ Entry is off in Code and says why`() {
        val state = newState()
        val dock = dock()
        val workspace = openedProject(state = state)

        runArea(
            area = {
                ManifestAreaContent(
                    state = state,
                    workspace = workspace,
                    dock = dock,
                    mode = ManifestMode.YAML,
                    onModeChange = {},
                    onSelectEntry = {},
                    onAddEntry = { workspace.addEntry(entryId = "entry-2") },
                )
            },
            actions = { clickRefused(label = "+ Entry", reason = "Switch to Visual to add an entry") },
        )

        assertEquals(expected = listOf("default"), actual = workspace.session.value?.entries?.map { it.id })
        assertEquals(expected = "default", actual = state.selectedManifestEntry.value)
        assertNull(actual = workspace.dialog.value)
    }

    private fun assertSchemaRefused(mode: SchemaMode, readOnly: Boolean, reason: String) {
        val state = newState()
        val dock = dock()
        val workspace = ProjectWorkspace(state = state)
        state.schemaEditor.state = SchemaEditorState(isReadOnly = readOnly)

        runArea(
            area = {
                SchemaAreaContent(
                    state = state,
                    workspace = workspace,
                    mode = mode,
                    onModeChange = {},
                    expandedDiagramRules = emptyList(),
                    dock = dock,
                    onSelectCheck = null,
                )
            },
            actions = { clickRefused(label = "+ Field", reason = reason) },
        )

        assertEquals(expected = emptyList(), actual = state.schemaEditor.state.fields)
    }

    private fun assertActionsRefused(mode: ActionMode, readOnly: Boolean, reason: String) {
        val state = newState()
        val dock = dock()
        val workspace = ProjectWorkspace(state = state)
        state.actionEditor.state = ActionEditorState(isReadOnly = readOnly)

        runArea(
            area = {
                ActionsAreaContent(
                    state = state,
                    workspace = workspace,
                    mode = mode,
                    onModeChange = {},
                    expandedDiagramRules = emptyList(),
                    dock = dock,
                    onSelectCheck = null,
                )
            },
            actions = { clickRefused(label = "+ Action", reason = reason) },
        )

        assertEquals(expected = emptyList(), actual = state.actionEditor.state.actions)
    }

    /** The reason is part of the name: the disabled button cannot take focus, and the bridge reads only the name. */
    private fun DesktopComposeUiTest.clickRefused(label: String, reason: String) {
        onNodeWithContentDescription(label = label, substring = true)
            .assertIsNotEnabled()
            .assertContentDescriptionEquals("$label. $reason")
            .performClick()
        waitForIdle()
    }

    private fun runArea(area: @Composable () -> Unit, actions: DesktopComposeUiTest.() -> Unit) {
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                CompositionLocalProvider(LocalWindowSize provides DpSize(width = WIDTH.dp, height = HEIGHT.dp)) {
                    AppTheme {
                        Surface(modifier = Modifier.fillMaxSize(), color = Bg) { area() }
                    }
                }
            }
            waitForIdle()
            actions()
        }
    }

    private fun dock(): DockController {
        return DockController(
            height = mutableStateOf(value = DOCK_HEIGHT),
            expanded = mutableStateMapOf(),
            tab = mutableStateMapOf(),
            saveHeight = {},
            saveExpanded = { _, _ -> },
        )
    }

    private fun newState(): RuleEditorState {
        return RuleEditorState(scope = CoroutineScope(context = EmptyCoroutineContext))
    }

    private fun openedProject(state: RuleEditorState): ProjectWorkspace {
        val root = createProject()
        val workspace = ProjectWorkspace(state = state, chooseManifestToOpen = { root.resolve("manifest.yaml") })
        workspace.openProject()
        return workspace
    }

    private fun createProject(): Path {
        val root = Files.createTempDirectory("area-primary")
        tempRoots.add(element = root)
        Files.createDirectories(root.resolve("rules"))
        Files.writeString(root.resolve("rules/main.rule"), """
            rule "main" {
              when a equals "b"
              then c "d"
            }
        """.trimIndent())
        Files.writeString(
            root.resolve("manifest.yaml"),
            """
                entries:
                  - id: default
                    rules:
                      - rules/main.rule

            """.trimIndent(),
        )
        return root
    }

    private companion object {
        const val WIDTH = 1_200
        const val HEIGHT = 800
        const val DOCK_HEIGHT = 200f
    }
}
