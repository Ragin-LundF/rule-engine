package ui.workbench.workspace

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Dp
import ui.AppCloseController
import ui.AppHistoryController
import ui.AppSaveController
import ui.AppTheme
import ui.Bg
import ui.RuleEditor
import ui.RuleEditorScreen
import ui.builder.code.LocalCopyText
import ui.builder.outline.INLINE_EDITOR_TAG
import ui.settings.InMemoryPreferencesFactory
import java.nio.file.Path

/** The sample whose complex rule is the widest thing the workspace shows. */
internal const val COMPLEX_SAMPLE_NAME = "Loan Decisioning"

/** The complex rule of [COMPLEX_SAMPLE_NAME]: a nested condition 2.1 with a computed left value. */
internal const val COMPLEX_RULE_NAME = "refer-concentrated-debt"

private const val LOAD_SAMPLE = "Load Sample"
private const val LOAD_TIMEOUT_MS = 15_000L

/** Loads one sample by name: the card is scrolled into view, its button asks, the dialog's button confirms. */
@OptIn(ExperimentalTestApi::class)
internal fun DesktopComposeUiTest.loadSample(name: String) {
    onNodeWithText(text = "Samples").performClick()
    waitForIdle()
    onNode(matcher = hasScrollToIndexAction())
        .performScrollToNode(matcher = hasContentDescription(value = "$LOAD_SAMPLE $name"))
    waitForIdle()
    onNodeWithContentDescription(label = "$LOAD_SAMPLE $name").performClick()
    waitForIdle()

    onAllNodesWithText(text = LOAD_SAMPLE).onLast().performClick()
    waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
        onAllNodesWithText(text = LOAD_SAMPLE).fetchSemanticsNodes().isEmpty()
    }
    waitForIdle()
}

/** Selects [COMPLEX_RULE_NAME] in the navigator of the Rules area's current mode. */
@OptIn(ExperimentalTestApi::class)
internal fun DesktopComposeUiTest.selectComplexRule() {
    onNode(
        matcher = hasText(text = COMPLEX_RULE_NAME) and
            hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.NAVIGATOR_TAG)),
    ).performScrollTo().performClick()
    waitForIdle()
}

/** The complex rule, condition 2.1's computed left value selected, and its editor open under the row. */
@OptIn(ExperimentalTestApi::class)
internal fun DesktopComposeUiTest.openComplexCondition() {
    // A sample opens in Code mode; the workspace is the Visual tab.
    onNodeWithContentDescription(label = "Visual").performClick()
    waitForIdle()

    selectComplexRule()

    // The first `sum(` token in the workspace is condition 2.1's left value: condition 1 reads a
    // variable, and 2.1 is the first row of the group.
    onAllNodes(
        matcher = hasText(text = "sum(") and
            hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.WORKSPACE_TAG)),
    )[0].performScrollTo().performClick()
    waitForIdle()

    onNodeWithTag(testTag = INLINE_EDITOR_TAG).assertExists()
}

/** The real editor with [COMPLEX_SAMPLE_NAME] loaded (it opens in Code), from a clean in-memory preferences store. */
@OptIn(ExperimentalTestApi::class)
internal fun runLoanSample(height: Int = SAMPLE_HEIGHT, block: DesktopComposeUiTest.() -> Unit) {
    runSample(name = COMPLEX_SAMPLE_NAME, height = height, block = block)
}

/** The real editor with the sample [name] loaded (it opens in Code), from a clean in-memory preferences store. */
@OptIn(ExperimentalTestApi::class)
internal fun runSample(name: String, height: Int = SAMPLE_HEIGHT, block: DesktopComposeUiTest.() -> Unit) {
    InMemoryPreferencesFactory.resetUserRoot()
    runDesktopComposeUiTest(width = SAMPLE_WIDTH, height = height) {
        setContent {
            AppTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                    RuleEditor(
                        closeController = AppCloseController(),
                        launchWindowWidth = Dp(value = SAMPLE_WIDTH.toFloat()),
                    )
                }
            }
        }
        loadSample(name = name)
        block()
    }
    InMemoryPreferencesFactory.resetUserRoot()
}

/**
 * The real editor with the project at [manifest] opened through the project menu's "Open Project…", from a
 * clean in-memory preferences store. The native dialog is the only thing replaced: it answers [manifest].
 */
@OptIn(ExperimentalTestApi::class)
internal fun runOpenedProject(
    manifest: Path,
    height: Int = SAMPLE_HEIGHT,
    /** Where "Copy …" buttons write: never the real system clipboard of whoever runs the tests. */
    copyText: (String) -> Unit = {},
    block: DesktopComposeUiTest.() -> Unit,
) {
    InMemoryPreferencesFactory.resetUserRoot()
    runDesktopComposeUiTest(width = SAMPLE_WIDTH, height = height) {
        setContent {
            AppTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                    CompositionLocalProvider(LocalCopyText provides copyText) {
                        RuleEditorScreen(
                            closeController = AppCloseController(),
                            saveController = AppSaveController(),
                            historyController = AppHistoryController(),
                            launchWindowWidth = Dp(value = SAMPLE_WIDTH.toFloat()),
                            chooseManifestToOpen = { manifest },
                        )
                    }
                }
            }
        }
        onNodeWithContentDescription(label = "Project menu", substring = true).performClick()
        waitForIdle()
        onNodeWithText(text = "Open Project…").performClick()
        waitForIdle()
        block()
    }
    InMemoryPreferencesFactory.resetUserRoot()
}

/** Opens the bottom dock if it is collapsed: a short window starts it collapsed (Q-646). */
@OptIn(ExperimentalTestApi::class)
internal fun DesktopComposeUiTest.openDock() {
    val toggle = onNodeWithContentDescription(label = "Toggle dock")
    if (toggle.fetchSemanticsNode().config[SemanticsProperties.ToggleableState] == ToggleableState.Off) {
        toggle.performClick()
        waitForIdle()
    }
}

/** Opens [rule] of the loaded sample in the navigator of the current mode. */
@OptIn(ExperimentalTestApi::class)
internal fun DesktopComposeUiTest.selectRule(rule: String) {
    onNode(
        matcher = hasText(text = rule) and
            hasAnyAncestor(matcher = hasTestTag(testTag = WorkspaceLayout.NAVIGATOR_TAG)),
    ).performScrollTo().performClick()
    waitForIdle()
}

/** Switches the Rules area to the mode tab [mode] ("Code", "Visual", …). */
@OptIn(ExperimentalTestApi::class)
internal fun DesktopComposeUiTest.showMode(mode: String) {
    onNodeWithContentDescription(label = mode).performClick()
    waitForIdle()
}

/** The Code editor showing [rule]'s file, found by the rule header so it survives every edit. */
@OptIn(ExperimentalTestApi::class)
internal fun DesktopComposeUiTest.codeEditorOf(rule: String): SemanticsNodeInteraction {
    return onNode(matcher = hasSetTextAction() and hasText(text = "rule \"$rule\"", substring = true))
}

/** The text in the Code editor showing [rule]'s file. */
@OptIn(ExperimentalTestApi::class)
internal fun DesktopComposeUiTest.codeTextOf(rule: String): String {
    return codeEditorOf(rule = rule).fetchSemanticsNode().config[SemanticsProperties.EditableText].text
}

/** Selects [old] in the Code editor showing [rule] and types [new] over it, one key at a time like a user. */
@OptIn(ExperimentalTestApi::class)
internal fun DesktopComposeUiTest.typeInCode(rule: String, old: String, new: String) {
    val start = codeTextOf(rule = rule).indexOf(string = old)
    check(value = start >= 0) { "'$old' not in the rule text" }
    codeEditorOf(rule = rule).performTextInputSelection(selection = TextRange(start = start, end = start + old.length))
    new.forEach { char ->
        codeEditorOf(rule = rule).performTextInput(text = char.toString())
        waitForIdle()
    }
}

private const val SAMPLE_WIDTH = 1_536
private const val SAMPLE_HEIGHT = 1_000
