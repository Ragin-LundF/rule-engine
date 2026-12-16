package ui.tester

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import ui.AccentRed
import ui.BgInput
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.components.dropdown.DropdownSelector
import ui.components.ModeTabs
import ui.components.PanelCard
import ui.components.PrimaryButton
import ui.components.TinyButton
import ui.components.input.FieldLabel
import ui.tester.model.RuleResult
import ui.tester.model.SimulationOutcome
import ui.tester.model.TestInputState
import ui.tester.model.TestResultTab
import ui.theme.LocalWindowSize
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ResponsiveDimens

private const val ALL_RULES = "All rules"

/** Marks the open rule's identity in the input column, for tests. */
const val OPEN_RULE_TAG = "test-open-rule"

/**
 * C-25 Test mode: the input on the left, the outcome on the right; at a narrow window the two stack.
 *
 * The rule being edited is named at the top of the input column. The "Report results for" target below it is
 * a different thing (it filters the run, and "All rules" is its normal value), so showing only that target
 * made the open rule vanish in this mode.
 *
 * @param state           Current [TestInputState].
 * @param onStateChange   Called on every user edit (selected rule or JSON).
 * @param onRunTest       Called when the user clicks [Run test].
 * @param ruleIds         Available rule ids to choose from.
 * @param openRuleId      The rule open in the other modes (the navigator's selection); blank when none.
 * @param onOpenRule      Opens a rule in the Builder; null hides the rule links.
 * @param runEnabled      Whether the run control is enabled.
 * @param runReason       Optional explanation shown when [runEnabled] is false.
 * @param onLoadJson      Called when the user picks an input JSON file; null hides the load control.
 * @param traceContent    Draws the recorded decision trees. Supplied by the platform because the
 *   diagram renderer is JVM-side, the same way `CenterEditorPanel` takes its `testContent`. Null
 *   leaves the results as the only presentation and hides the tab strip.
 */
@Suppress("LongParameterList")
@Composable
fun TestCenterPanel(
    state: TestInputState,
    onStateChange: (TestInputState) -> Unit,
    onRunTest: () -> Unit,
    ruleIds: List<String>,
    openRuleId: String = "",
    onOpenRule: ((ruleId: String) -> Unit)? = null,
    runEnabled: Boolean = true,
    runReason: String? = null,
    ruleSelectionEnabled: Boolean = true,
    onLoadJson: (() -> Unit)? = null,
    traceContent: (@Composable (List<RuleResult>) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val input: @Composable (Modifier) -> Unit = { columnModifier ->
        InputColumn(
            state = state,
            onStateChange = onStateChange,
            onRunTest = onRunTest,
            ruleIds = ruleIds,
            openRuleId = openRuleId,
            runEnabled = runEnabled,
            runReason = runReason,
            ruleSelectionEnabled = ruleSelectionEnabled,
            onLoadJson = onLoadJson,
            modifier = columnModifier,
        )
    }
    val result: @Composable (Modifier) -> Unit = { columnModifier ->
        ResultColumn(
            state = state,
            traceContent = traceContent,
            onOpenRule = onOpenRule,
            modifier = columnModifier,
        )
    }
    val stacked = ResponsiveDimens.isNarrow(window = LocalWindowSize.current)
    if (stacked) {
        Column(
            modifier = modifier.fillMaxSize().verticalScroll(state = rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(space = CanvasDimens.SPLIT_STACK_GAP),
        ) {
            input(Modifier.fillMaxWidth())
            result(Modifier.fillMaxWidth())
        }
        return
    }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val total = maxWidth
        val leftWidth = maxOf(CanvasDimens.SPLIT_LEFT_MIN, total * CanvasDimens.SPLIT_LEFT_FRACTION)
        Row(horizontalArrangement = Arrangement.spacedBy(space = CanvasDimens.SPLIT_GAP)) {
            input(Modifier.width(width = leftWidth).fillMaxHeight().verticalScroll(state = rememberScrollState()))
            result(Modifier.width(width = total - leftWidth - CanvasDimens.SPLIT_GAP).fillMaxHeight())
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun InputColumn(
    state: TestInputState,
    onStateChange: (TestInputState) -> Unit,
    onRunTest: () -> Unit,
    ruleIds: List<String>,
    openRuleId: String,
    runEnabled: Boolean,
    runReason: String?,
    ruleSelectionEnabled: Boolean,
    onLoadJson: (() -> Unit)?,
    modifier: Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP)) {
        Text(
            text = "Input JSON",
            style = WorkbenchType.h2,
            color = TextPrimary,
            modifier = Modifier.semantics { heading() },
        )
        if (openRuleId.isNotBlank()) {
            OpenRule(ruleId = openRuleId)
        }
        TargetSelector(
            state = state,
            onStateChange = onStateChange,
            ruleIds = ruleIds,
            enabled = ruleSelectionEnabled,
        )
        TestInputField(
            state = state,
            onJsonChange = { json -> onStateChange(state.copy(inputJson = json)) },
            textStyle = WorkbenchType.mono,
            fill = BgInput,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A real payload is far too large to paste into a text field, so it has to be loadable.
            if (onLoadJson != null) TinyButton(text = "Load JSON…", onClick = onLoadJson)
            PrimaryButton(
                text = if (state.isRunning) "Running…" else "Run test",
                enabled = runEnabled && !state.isRunning,
                onClick = onRunTest,
            )
        }
        runReason?.let { reason -> Text(text = reason, style = WorkbenchType.small, color = AccentRed) }
        VerdictText(outcome = state.outcome)
        Text(
            text = "Example runner · includes earlier variables. Use the supplied records to compare branches.",
            style = WorkbenchType.small,
            color = TextSecondary,
        )
    }
}

/** The rule open in the other modes, kept in view so switching to Test never loses which rule is being worked on. */
@Composable
private fun OpenRule(ruleId: String) {
    Column(modifier = Modifier.testTag(tag = OPEN_RULE_TAG)) {
        FieldLabel(text = "Open rule")
        Text(text = ruleId, style = WorkbenchType.mono, color = TextPrimary)
    }
}

@Composable
private fun TargetSelector(
    state: TestInputState,
    onStateChange: (TestInputState) -> Unit,
    ruleIds: List<String>,
    enabled: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(space = ControlDimens.LABEL_GAP)) {
        FieldLabel(text = "Report results for")
        if (enabled) {
            DropdownSelector(
                selected = state.selectedRuleId.ifBlank { ALL_RULES },
                options = listOf(ALL_RULES) + ruleIds,
                onSelected = { selected ->
                    onStateChange(state.copy(selectedRuleId = if (selected == ALL_RULES) "" else selected))
                },
                label = "Report results for",
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            // All-files mode runs every rule whatever was picked earlier, so the picker is not offered.
            Text(text = ALL_RULES, style = WorkbenchType.input, color = TextSecondary)
            Text(text = SINGLE_RULE_HINT, style = WorkbenchType.small, color = TextSecondary)
        }
    }
}

/** One-line summary of the last run. Renders nothing while idle. */
@Composable
private fun VerdictText(outcome: SimulationOutcome) {
    val (text, color) = when (outcome) {
        is SimulationOutcome.Idle -> return
        is SimulationOutcome.Completed -> verdictSummary(outcome = outcome) to TextSecondary
        is SimulationOutcome.ValidationFailed -> "Validation failed" to AccentRed
        is SimulationOutcome.InvalidJson -> "Invalid JSON" to AccentRed
    }
    Text(text = text, style = WorkbenchType.small, color = color)
}

private fun verdictSummary(outcome: SimulationOutcome.Completed): String {
    return "${outcome.matchedCount} of ${outcome.ruleResults.size} matched · ${outcome.actionCount} action(s)"
}

/**
 * The tabs and the outcome of the last run. Both presentations answer the same question at different depths,
 * so they are tabs, not a stack that would push the rules off the top on every run.
 */
@Composable
private fun ResultColumn(
    state: TestInputState,
    traceContent: (@Composable (List<RuleResult>) -> Unit)?,
    onOpenRule: ((String) -> Unit)?,
    modifier: Modifier,
) {
    var tab by remember { mutableStateOf(TestResultTab.RESULTS) }
    val completed = state.outcome as? SimulationOutcome.Completed
    // Only a completed run has trees to draw; a refusal has one message and no tabs.
    val showTabs = completed != null && traceContent != null

    Column(
        modifier = modifier.verticalScroll(state = rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.BLOCK_GAP),
    ) {
        if (showTabs) {
            ModeTabs(
                modes = TestResultTab.entries,
                current = tab,
                label = { entry -> entry.label() },
                onSelect = { selected -> tab = selected },
            )
        }
        when {
            showTabs && tab == TestResultTab.TRACE -> traceContent?.invoke(completed?.ruleResults.orEmpty())
            else -> OutcomeSection(outcome = state.outcome, onOpenRule = onOpenRule)
        }
    }
}

private fun TestResultTab.label(): String {
    return when (this) {
        TestResultTab.RESULTS -> "Results"
        TestResultTab.TRACE -> "Trace diagram"
    }
}

@Composable
private fun OutcomeSection(outcome: SimulationOutcome, onOpenRule: ((String) -> Unit)?) {
    when (outcome) {
        is SimulationOutcome.Idle -> Text(
            text = "Choose an input and run the test to see outcomes.",
            style = WorkbenchType.body,
            color = TextSecondary,
        )

        is SimulationOutcome.Completed -> RuleResultsView(results = outcome.ruleResults, onOpenRule = onOpenRule)
        is SimulationOutcome.ValidationFailed -> RefusalText(text = "Validation failed: ${outcome.reason}")
        is SimulationOutcome.InvalidJson -> RefusalText(text = "Invalid JSON: ${outcome.reason}")
    }
}

@Composable
private fun RefusalText(text: String) {
    PanelCard(modifier = Modifier.fillMaxWidth(), accent = AccentRed) {
        Text(text = text, style = WorkbenchType.body, color = AccentRed)
    }
}

/** Why the picker is missing with "All files" on, and how to get it back. */
internal const val SINGLE_RULE_HINT = "Open one file to pick a single rule."
