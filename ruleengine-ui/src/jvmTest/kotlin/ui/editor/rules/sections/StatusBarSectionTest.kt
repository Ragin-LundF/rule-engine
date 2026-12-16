package ui.editor.rules.sections

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineScope
import ui.AccentRed
import ui.AppTheme
import ui.TextSecondary
import ui.editor.rules.RuleEditorState
import ui.editor.rules.model.StatusKind
import ui.project.ProjectWorkspace
import ui.workbench.model.mode.AppArea
import java.nio.file.Files
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@OptIn(ExperimentalTestApi::class)
class StatusBarSectionTest {

    @Test
    fun `shows the open file, the entry, the rule count and the last message`() {
        val state = newState().apply {
            selectedManifestEntry.value = "pricing"
            selectedManifestRuleFile.value = "rules/discounts.rule"
            setStatus(msg = REFUSAL, kind = StatusKind.ERROR)
        }
        runFooter(state = state, ruleCount = 2) {
            onNodeWithText(text = "discounts.rule").assertExists()
            onNodeWithText(text = "pricing · 2 rules").assertExists()
            onNodeWithText(text = REFUSAL).assertExists()
        }
    }

    /** Samples and Settings edit no file, so the footer names the area there (C-36). */
    @Test
    fun `samples and settings show the area name in place of the file`() {
        listOf(AppArea.SAMPLES to "Samples", AppArea.SETTINGS to "Settings").forEach { (area, name) ->
            val state = newState().apply { selectedManifestRuleFile.value = "rules/discounts.rule" }
            runFooter(state = state, area = area) {
                onNodeWithText(text = name).assertExists()
                onNodeWithText(text = "discounts.rule").assertDoesNotExist()
            }
        }
    }

    @Test
    fun `all files stands where no single file is open`() {
        listOf(false, true).forEach { allRules ->
            val state = newState().apply {
                selectedManifestRuleFile.value = if (allRules) "rules/discounts.rule" else null
                showAllRules.value = allRules
            }
            runFooter(state = state) {
                onNodeWithText(text = "All files").assertExists()
            }
        }
    }

    @Test
    fun `an error message is red, any other message secondary`() {
        listOf(StatusKind.ERROR, StatusKind.IDLE).forEach { kind ->
            val state = newState().apply { setStatus(msg = REFUSAL, kind = kind) }
            runFooter(state = state, density = Density(density = DENSITY)) {
                val pixels = onNodeWithText(text = REFUSAL).captureToImage().toPixelMap()
                fun shows(colour: Color): Boolean {
                    return (0 until pixels.width).any { x ->
                        (0 until pixels.height).any { y -> pixels[x, y].isNear(other = colour) }
                    }
                }
                val error = kind == StatusKind.ERROR
                assertEquals(expected = error, actual = shows(colour = AccentRed), message = "red for $kind")
                assertEquals(expected = !error, actual = shows(colour = TextSecondary), message = "grey for $kind")
            }
        }
    }

    @Test
    fun `the project path is in the tooltip`() {
        val root = Files.createTempDirectory("status-bar")
        Files.createDirectories(root.resolve("rules"))
        Files.writeString(root.resolve("rules/main.rule"), RULE)
        Files.writeString(root.resolve("manifest.yaml"), """
            entries:
              - id: default
                rules:
                  - $RULE_FILE

        """.trimIndent())
        val state = newState()
        val workspace = ProjectWorkspace(state = state, chooseManifestToOpen = { root.resolve("manifest.yaml") })
        workspace.openProject()

        runFooter(state = state, workspace = workspace) {
            onNodeWithText(text = root.toString()).assertDoesNotExist()
            onNodeWithText(text = "main.rule").performMouseInput { moveTo(position = center) }
            mainClock.advanceTimeBy(milliseconds = TOOLTIP_WAIT_MILLIS)
            waitForIdle()
            onNodeWithText(text = root.toString()).assertExists()
        }
    }

    /** A loaded sample was never saved by anyone; "never saved" would read like lost work. */
    @Test
    fun `a sample is located as a sample, a new project as never saved`() {
        val workspace = ProjectWorkspace(state = newState())
        assertEquals(expected = "Unsaved project — never saved", actual = projectLocation(workspace = workspace))

        workspace.loadSample(applyToEditor = {})

        assertEquals(expected = "Sample project", actual = projectLocation(workspace = workspace))
        assertFalse(actual = projectLocation(workspace = workspace).contains(other = "never saved"))
    }

    private fun newState(): RuleEditorState {
        return RuleEditorState(scope = CoroutineScope(context = EmptyCoroutineContext))
    }

    private fun runFooter(
        state: RuleEditorState,
        workspace: ProjectWorkspace = ProjectWorkspace(state = state),
        area: AppArea = AppArea.RULES,
        ruleCount: Int = 0,
        density: Density? = null,
        assertions: DesktopComposeUiTest.() -> Unit,
    ) {
        runDesktopComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalDensity provides (density ?: LocalDensity.current)) {
                    AppTheme {
                        StatusBarSection(state = state, workspace = workspace, area = area, ruleCount = ruleCount)
                    }
                }
            }
            assertions()
        }
    }

    private fun Color.isNear(other: Color): Boolean {
        return abs(red - other.red) <= COLOR_TOLERANCE &&
            abs(green - other.green) <= COLOR_TOLERANCE &&
            abs(blue - other.blue) <= COLOR_TOLERANCE
    }

    private companion object {
        const val RULE_FILE = "rules/main.rule"
        const val RULE = """
            rule "main" {
              when a equals "b"
              then c "d"
            }

        """.trimIndent()
        const val REFUSAL = "Cannot remove a field that rules read"
        const val TOOLTIP_WAIT_MILLIS = 1000L

        /** Glyph stems then have pixels in the exact text colour, not only soft edges. */
        const val DENSITY = 4f
        const val COLOR_TOLERANCE = 0.02f
    }
}
