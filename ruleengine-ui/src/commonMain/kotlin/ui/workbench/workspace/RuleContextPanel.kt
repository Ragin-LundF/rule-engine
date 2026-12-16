package ui.workbench.workspace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Divider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import ui.BorderColor
import ui.components.ConfirmDialog
import ui.tester.model.SimulationOutcome
import ui.tester.model.TestInputState
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ShellDimens
import ui.workbench.model.workspace.ContextScope
import ui.workbench.model.workspace.EarlierVariable

/**
 * The context column (C-20): the record the rule is tried against with the last run's answer, and what can
 * be named at the current selection.
 *
 * It answers the questions the editor does not — "what will this do to a real record" and "what can I
 * write here" — so the author never has to leave the row to find out. It is not an editing surface: the
 * editor is under the row. The shell gives it `ResponsiveDimens.asideWidth` of the window; everything in
 * here wraps or truncates inside it.
 *
 * [refusal] is a run started here that did not get as far as an answer; it is explained in a dialog until
 * [onDismissRefusal].
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun RuleContextPanel(
    ruleId: String,
    testInput: TestInputState,
    onJsonChange: (String) -> Unit,
    onRun: () -> Unit,
    onLoadJson: () -> Unit,
    scope: ContextScope,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    runsWholeEntry: Boolean,
    refusal: SimulationOutcome?,
    onDismissRefusal: () -> Unit,
    onViewTrace: () -> Unit,
    onOpenSchema: () -> Unit,
    onOpenProducer: (EarlierVariable) -> Unit,
    modifier: Modifier = Modifier,
) {
    // D-7: a hidden column leaves no strip; the app bar's Inspector toggle opens it again.
    if (!expanded) return
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag(tag = WorkspaceLayout.CONTEXT_TAG)
            .verticalScroll(state = rememberScrollState()),
    ) {
        ContextSection {
            TestRecordSection(
                ruleId = ruleId,
                testInput = testInput,
                onJsonChange = onJsonChange,
                onRun = onRun,
                onLoadJson = onLoadJson,
                onClose = onToggleExpanded,
                runsWholeEntry = runsWholeEntry,
                onViewTrace = onViewTrace,
            )
        }
        Divider(color = BorderColor, thickness = ControlDimens.BORDER)
        ContextSection {
            ScopeSection(scope = scope, onOpenSchema = onOpenSchema, onOpenProducer = onOpenProducer)
        }
    }
    refusal?.let { outcome ->
        RefusalDialog(
            outcome = outcome,
            onDismiss = onDismissRefusal,
            onLoadJson = onLoadJson,
            onViewTrace = onViewTrace,
        )
    }
}

/** `aside .section { padding: 16px }`; the column draws the dividers between sections. */
@Suppress("FunctionNaming")
@Composable
private fun ContextSection(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(all = ShellDimens.ASIDE_SECTION_PADDING),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        content = content,
    )
}

/**
 * "Invalid JSON" or "Run unavailable" with the reason. The answers are the next step each one needs: another
 * record, or the full report in Test.
 */
@Suppress("FunctionNaming")
@Composable
private fun RefusalDialog(
    outcome: SimulationOutcome,
    onDismiss: () -> Unit,
    onLoadJson: () -> Unit,
    onViewTrace: () -> Unit,
) {
    val invalidJson = outcome as? SimulationOutcome.InvalidJson
    val refused = outcome as? SimulationOutcome.ValidationFailed
    when {
        invalidJson != null -> ConfirmDialog(
            title = "Invalid JSON",
            message = invalidJson.reason,
            confirmLabel = "Load JSON…",
            onConfirm = {
                onDismiss()
                onLoadJson()
            },
            onDismiss = onDismiss,
            dismissLabel = "Close",
        )

        refused != null -> ConfirmDialog(
            title = "Run unavailable",
            message = refused.reason,
            confirmLabel = "View test & trace",
            onConfirm = {
                onDismiss()
                onViewTrace()
            },
            onDismiss = onDismiss,
            dismissLabel = "Close",
        )
    }
}
