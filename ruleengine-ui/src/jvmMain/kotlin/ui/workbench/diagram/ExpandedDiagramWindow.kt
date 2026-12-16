package ui.workbench.diagram

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.launch
import ruleengine.dsl.ast.rule.RuleAst
import ui.AppTheme
import ui.Bg
import ui.editor.rules.RuleEditorState
import ui.theme.LocalWindowSize
import ui.theme.dimens.DiagramDimens
import ui.workbench.model.history.RowAnchor

/**
 * The diagram in its own window, opened by "Expand" in the diagram toolbar, which also owns "Restore"
 * (the same bar is shown here).
 *
 * Reads the same [state] as the inline canvas, so it updates live while the rules are edited.
 * [AppTheme] and [LocalWindowSize] have to be provided again: a new window is a separate composition and
 * does not inherit the main window's theme or size.
 */
@Suppress("FunctionNaming")
@Composable
fun ExpandedDiagramWindow(
    state: RuleEditorState,
    rules: List<RuleAst>,
    chosenRuleId: String? = null,
    onOpenCondition: ((ruleId: String, anchor: RowAnchor) -> Unit)? = null,
    onOpenRule: ((ruleId: String) -> Unit)? = null,
) {
    val captureLayer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val windowState = rememberWindowState(
        size = DpSize(width = DiagramDimens.EXPANDED_WINDOW_WIDTH, height = DiagramDimens.EXPANDED_WINDOW_HEIGHT),
    )
    Window(
        onCloseRequest = { state.showExpandedDiagram.value = false },
        title = "Rule Diagram — Full View",
        state = windowState,
    ) {
        AppTheme {
            CompositionLocalProvider(LocalWindowSize provides windowState.size) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Bg,
                ) {
                    DiagramModeHost(
                        state = state,
                        data = rememberDiagramData(state = state, rules = rules),
                        expanded = true,
                        onToggleExpanded = { state.showExpandedDiagram.value = false },
                        onExportPng = {
                            scope.launch { exportDiagramPng(state = state, diagramGraphicsLayer = captureLayer) }
                        },
                        captureLayer = captureLayer,
                        chosenRuleId = chosenRuleId,
                        onOpenCondition = onOpenCondition,
                        onOpenRule = onOpenRule,
                    )
                }
            }
        }
    }
}
