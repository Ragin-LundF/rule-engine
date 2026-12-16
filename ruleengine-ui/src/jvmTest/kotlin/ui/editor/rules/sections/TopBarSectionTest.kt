package ui.editor.rules.sections

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import ui.AppCloseController
import ui.AppTheme
import ui.Bg
import ui.RuleEditor
import ui.builder.BuilderRulesController
import ui.editor.rules.RuleEditorState
import ui.project.ProjectWorkspace
import ui.project.manifest.ManifestEntrySelection
import ui.project.manifest.manifestEntrySelection
import ui.theme.LocalWindowSize
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ResponsiveDimens
import ui.theme.dimens.ShellDimens
import ui.workbench.RuleWorkbenchViewModel
import ui.workbench.history.WorkbenchNavigator
import ui.workbench.workspace.COMPLEX_SAMPLE_NAME
import ui.workbench.workspace.loadSample
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The app bar (C-05) in the real app: its two breakpoints, Back / Forward following the history, the status
 * tag, and the Inspector toggle that only shows where the Inspector has something to show.
 */
@OptIn(ExperimentalTestApi::class)
class TopBarSectionTest {

    @Test
    fun `the brand hides at 1350 and below`() {
        runApp(width = COMPACT_MAX + 1) {
            assertEquals(expected = 1, actual = inAppBar(text = BRAND))
        }
        runApp(width = COMPACT_MAX) {
            assertEquals(expected = 0, actual = inAppBar(text = BRAND))
            onNodeWithContentDescription(label = BRAND).assertExists()
        }
    }

    @Test
    fun `gap and padding tighten at 1140 and below`() {
        runApp(width = NARROW_MAX + 1) {
            assertEquals(expected = ShellDimens.APP_BAR_PADDING_H, actual = barPadding())
            assertEquals(expected = ShellDimens.APP_BAR_GAP, actual = historyGap())
        }
        runApp(width = NARROW_MAX) {
            assertEquals(expected = ShellDimens.APP_BAR_PADDING_H_NARROW, actual = barPadding())
            assertEquals(expected = ShellDimens.APP_BAR_GAP_NARROW, actual = historyGap())
        }
    }

    @Test
    fun `back and forward follow the history`() {
        runApp(width = WIDE) {
            onNodeWithContentDescription(label = BACK).assertIsNotEnabled()
            onNodeWithContentDescription(label = FORWARD).assertIsNotEnabled()

            onNodeWithText(text = "Schema").performClick()
            waitForIdle()
            onNodeWithContentDescription(label = BACK).assertIsEnabled()
            onNodeWithContentDescription(label = FORWARD).assertIsNotEnabled()

            onNodeWithContentDescription(label = BACK).performClick()
            waitForIdle()
            rail(label = "Rules").assertIsSelected()
            onNodeWithContentDescription(label = BACK).assertIsNotEnabled()
            onNodeWithContentDescription(label = FORWARD).assertIsEnabled()

            onNodeWithContentDescription(label = FORWARD).performClick()
            waitForIdle()
            rail(label = "Schema").assertIsSelected()
        }
    }

    @Test
    fun `the inspector toggle hides in test, diagram, samples and settings`() {
        runApp(width = WIDE) {
            loadSample(name = COMPLEX_SAMPLE_NAME)
            onNodeWithContentDescription(label = "Visual").performClick()
            waitForIdle()
            assertEquals(expected = 1, actual = inAppBar(text = INSPECTOR))

            listOf("Test", "Diagram").forEach { mode ->
                onNodeWithContentDescription(label = mode).performClick()
                waitForIdle()
                assertEquals(expected = 0, actual = inAppBar(text = INSPECTOR), message = "shown in $mode")
            }
            listOf("Samples", "Settings").forEach { area ->
                onNodeWithText(text = area).performClick()
                waitForIdle()
                assertEquals(expected = 0, actual = inAppBar(text = INSPECTOR), message = "shown in $area")
            }
            onNodeWithText(text = "Schema").performClick()
            waitForIdle()
            assertEquals(expected = 1, actual = inAppBar(text = INSPECTOR))
        }
    }

    @Test
    fun `a project says when it has unsaved changes, a sample is named as one`() {
        runApp(width = WIDE) {
            assertEquals(expected = 0, actual = inAppBar(text = SAMPLE))
            assertEquals(expected = 0, actual = inAppBar(text = UNSAVED))

            onNodeWithContentDescription(label = "Code").performClick()
            waitForIdle()
            onAllNodes(matcher = hasSetTextAction()).onFirst().performTextInput(text = "# edited\n")
            waitForIdle()
            assertEquals(expected = 1, actual = inAppBar(text = UNSAVED))
            assertEquals(expected = 0, actual = inAppBar(text = SAMPLE))

            // A sample has no file behind it: it is named as a sample, not as unsaved work.
            loadSample(name = COMPLEX_SAMPLE_NAME)
            assertEquals(expected = 1, actual = inAppBar(text = SAMPLE))
            assertEquals(expected = 0, actual = inAppBar(text = UNSAVED))
            assertEquals(expected = 0, actual = inAppBar(text = "WORKBENCH"))
        }
    }

    @Test
    fun `the save variants are one menu away at any width`() {
        runApp(width = NARROW) {
            onNodeWithContentDescription(label = "Save options").performClick()
            waitForIdle()

            assertTrue(actual = onAllNodesWithText(text = "Save Project As…").fetchSemanticsNodes().isNotEmpty())
            assertTrue(actual = onAllNodesWithText(text = "Save Schema As…").fetchSemanticsNodes().isNotEmpty())
            assertTrue(actual = onAllNodesWithText(text = "Save Actions As…").fetchSemanticsNodes().isNotEmpty())
        }
    }

    @Test
    fun `an entry picked in the bar is a place to go back to`() {
        val state = newState()
        val workspace = ProjectWorkspace(state = state, chooseManifestToOpen = { twoEntryProject() })
        workspace.openProject()
        val navigator = WorkbenchNavigator(
            state = state,
            workspace = workspace,
            builderRules = BuilderRulesController(ruleText = { state.ruleValue.value.text }, onRuleTextChange = {}),
            viewModel = RuleWorkbenchViewModel(),
            canvasScroll = ScrollState(initial = 0),
            onSkipped = {},
        )
        runBar(width = WIDE, bar = {
            TopBarSection(
                workspace = workspace,
                manifestName = null,
                canBack = navigator.canBack,
                canForward = navigator.canForward,
                onBack = navigator::back,
                onForward = navigator::forward,
                entrySelection = manifestEntrySelection(
                    session = workspace.session.value,
                    parsedManifest = state.parsedManifest.value,
                    selectedEntryId = state.selectedManifestEntry.value,
                ),
                onSelectEntry = navigator::selectEntry,
                onAddEntry = navigator::addEntry,
                showInspectorToggle = false,
                inspectorOpen = false,
                onToggleInspector = {},
            )
        }) {
            val root = workspace.session.value?.root
            onNodeWithContentDescription(label = "Project menu, $root", useUnmergedTree = true).assertExists()

            onNodeWithContentDescription(label = CHOOSE_ENTRY).performClick()
            waitForIdle()
            onNodeWithText(text = SECOND_ENTRY).performClick()
            waitForIdle()
            assertEquals(expected = SECOND_ENTRY, actual = state.selectedManifestEntry.value)

            onNodeWithContentDescription(label = BACK).performClick()
            waitForIdle()
            assertEquals(expected = FIRST_ENTRY, actual = state.selectedManifestEntry.value)
        }
    }

    @Test
    fun `a sample's entry is read-only`() {
        runApp(width = WIDE) {
            loadSample(name = COMPLEX_SAMPLE_NAME)
            assertEquals(expected = 1, actual = inAppBar(text = ENTRY))
            val chevrons = onAllNodesWithContentDescription(label = CHOOSE_ENTRY).fetchSemanticsNodes()
            assertTrue(actual = chevrons.isEmpty(), message = "a sample's entry has a chevron")

            onAllNodesWithText(text = ENTRY).onFirst().performClick()
            waitForIdle()
            onNodeWithText(text = ENTRY_MENU_TITLE).assertDoesNotExist()
        }
    }

    /** The breadcrumb shortens itself: Save and the theme switch keep their full size at the narrowest bar. */
    @Test
    fun `long project and entry names never push save off the bar`() {
        var name by mutableStateOf(value = "Short")
        val workspace = ProjectWorkspace(state = newState())
        runBar(width = NARROW_MAX, bar = {
            TopBarSection(
                workspace = workspace,
                manifestName = name,
                canBack = false,
                canForward = false,
                onBack = {},
                onForward = {},
                entrySelection = ManifestEntrySelection(
                    entryIds = listOf(name),
                    activeEntryId = name,
                    editable = true,
                ),
                onSelectEntry = {},
                onAddEntry = {},
                showInspectorToggle = true,
                inspectorOpen = false,
                onToggleInspector = {},
            )
        }) {
            val saveWidth = onNodeWithText(text = "Save").getBoundsInRoot().run { right - left }
            name = "A very long name ".repeat(n = 40)
            waitForIdle()

            assertEquals(
                expected = saveWidth,
                actual = onNodeWithText(text = "Save").getBoundsInRoot().run { right - left },
            )
            val theme = onNodeWithContentDescription(label = SWITCH_THEME).getBoundsInRoot()
            assertTrue(actual = theme.right <= NARROW_MAX.dp, message = "the theme switch ends at ${theme.right}")
            assertTrue(actual = theme.right - theme.left > 0.dp)
            // Both names shorten: the entry's chevron is still there, left of Save.
            val chevron = onNodeWithContentDescription(label = CHOOSE_ENTRY, useUnmergedTree = true).getBoundsInRoot()
            assertTrue(actual = chevron.right - chevron.left > 0.dp, message = "the entry's chevron was squeezed out")
            assertTrue(actual = chevron.right <= onNodeWithText(text = "Save").getBoundsInRoot().left)
        }
    }

    @Test
    fun `the inspector toggle says whether it is open`() {
        var open by mutableStateOf(value = false)
        val workspace = ProjectWorkspace(state = newState())
        runBar(width = WIDE, bar = {
            TopBarSection(
                workspace = workspace,
                manifestName = null,
                canBack = false,
                canForward = false,
                onBack = {},
                onForward = {},
                entrySelection = null,
                onSelectEntry = {},
                onAddEntry = {},
                showInspectorToggle = true,
                inspectorOpen = open,
                onToggleInspector = { open = !open },
            )
        }) {
            val toggle = onNode(matcher = hasText(text = INSPECTOR) and hasClickAction())
            toggle.assertIsOff()
            toggle.performClick()
            waitForIdle()
            toggle.assertIsOn()
        }
    }

    private fun DesktopComposeUiTest.rail(label: String): SemanticsNodeInteraction {
        return onNode(matcher = hasText(text = label) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
    }

    /** How many nodes show [text] inside the app bar's band; the right panel has an "Inspector" tab too. */
    private fun DesktopComposeUiTest.inAppBar(text: String): Int {
        val barBottom = with(density) { ShellDimens.APP_BAR_HEIGHT.toPx() }
        return onAllNodesWithText(text = text).fetchSemanticsNodes().count { node ->
            node.boundsInRoot.bottom <= barBottom
        }
    }

    /** The logo's glyph sits [ShellDimens.LOGO_PADDING] inside its box, which starts at the bar's padding. */
    private fun DesktopComposeUiTest.barPadding(): Dp {
        return onNodeWithContentDescription(label = BRAND).getBoundsInRoot().left - ShellDimens.LOGO_PADDING
    }

    /** Back's glyph to Forward's glyph is one icon button plus the bar's gap. */
    private fun DesktopComposeUiTest.historyGap(): Dp {
        val back = onNodeWithContentDescription(label = BACK, useUnmergedTree = true).getBoundsInRoot().left
        val forward = onNodeWithContentDescription(label = FORWARD, useUnmergedTree = true).getBoundsInRoot().left
        val iconButton = ControlDimens.ICON + (ControlDimens.ICON_BUTTON_PADDING + ControlDimens.BORDER) * 2
        return forward - back - iconButton
    }

    private fun runApp(width: Int, assertions: DesktopComposeUiTest.() -> Unit) {
        runDesktopComposeUiTest(width = width, height = HEIGHT) {
            setContent {
                AppTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                        RuleEditor(closeController = AppCloseController())
                    }
                }
            }
            assertions()
        }
    }

    /** Runs [bar] alone at [width], with the window size the bar reads its breakpoints from. */
    private fun runBar(width: Int, bar: @Composable () -> Unit, assertions: DesktopComposeUiTest.() -> Unit) {
        runDesktopComposeUiTest(width = width, height = HEIGHT) {
            setContent {
                CompositionLocalProvider(LocalWindowSize provides DpSize(width = width.dp, height = HEIGHT.dp)) {
                    AppTheme {
                        Surface(modifier = Modifier.fillMaxSize(), color = Bg) { bar() }
                    }
                }
            }
            assertions()
        }
    }

    private fun newState(): RuleEditorState {
        return RuleEditorState(scope = CoroutineScope(context = EmptyCoroutineContext))
    }

    private fun twoEntryProject(): Path {
        val root = Files.createTempDirectory("app-bar")
        Files.createDirectories(root.resolve("rules"))
        Files.writeString(root.resolve("rules/main.rule"), """
            rule "main" {
              when a equals "b"
              then c "d"
            }
        """.trimIndent())
        Files.writeString(
            root.resolve("manifest.yaml"),
            listOf(FIRST_ENTRY, SECOND_ENTRY).joinToString(separator = "", prefix = "entries:\n") { id ->
                """
                    |  - id: $id
                    |    rules:
                    |      - rules/main.rule
                    |
                """.trimMargin()
            },
        )
        return root.resolve("manifest.yaml")
    }

    private companion object {
        const val WIDE = 1440
        const val NARROW = 900
        const val HEIGHT = 900
        val COMPACT_MAX = ResponsiveDimens.COMPACT_MAX.value.toInt()
        val NARROW_MAX = ResponsiveDimens.NARROW_MAX.value.toInt()
        const val INSPECTOR = "Inspector"
        const val SAMPLE = "Sample project"
        const val UNSAVED = "Unsaved changes"
        const val ENTRY = "Entry"
        const val CHOOSE_ENTRY = "Choose entry"
        const val ENTRY_MENU_TITLE = "Manifest entry"
        const val SWITCH_THEME = "Switch theme"
        const val FIRST_ENTRY = "first"
        const val SECOND_ENTRY = "second"
    }
}
