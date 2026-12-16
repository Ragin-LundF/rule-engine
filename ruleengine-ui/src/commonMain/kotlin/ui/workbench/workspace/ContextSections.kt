package ui.workbench.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import ui.AccentGreen
import ui.AccentGreenSoft
import ui.AccentOrange
import ui.AccentOrangeSoft
import ui.Bg
import ui.PrimaryBlue
import ui.TextOnPrimary
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.model.catalog.CatalogFieldInfo
import ui.components.ButtonLabel
import ui.components.Cap
import ui.components.TinyButton
import ui.components.WorkbenchButton
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.tester.TestInputField
import ui.tester.model.RuleMatchStatus
import ui.tester.model.RuleResult
import ui.tester.model.SimulationOutcome
import ui.tester.model.TestInputState
import ui.tester.model.displayLabel
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ShellDimens
import ui.workbench.model.workspace.ContextScope
import ui.workbench.model.workspace.EarlierVariable

/**
 * "Test record": the record, its run, and what the open rule did with it.
 *
 * The result is read from the last run rather than run on every keystroke, because a run is the engine's
 * own answer — the same one the Test mode reports — and a second, quicker evaluator here would be a second
 * answer. An edit of the entry clears it, so the box never describes rules that are no longer there.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun TestRecordSection(
    ruleId: String,
    testInput: TestInputState,
    onJsonChange: (String) -> Unit,
    onRun: () -> Unit,
    onLoadJson: () -> Unit,
    onClose: () -> Unit,
    runsWholeEntry: Boolean,
    onViewTrace: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "Test record",
            style = WorkbenchType.h2,
            color = TextPrimary,
            modifier = Modifier
                .weight(weight = 1f)
                .semantics { heading() },
        )
        TinyButton(text = "Close Inspector", icon = WorkbenchIcons.Close, onClick = onClose)
    }
    TestInputField(state = testInput, onJsonChange = onJsonChange, height = ShellDimens.ASIDE_RECORD_HEIGHT)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TinyButton(text = "Load JSON…", onClick = onLoadJson)
        RunButton(
            // R6: the label says what runs — the buffer holds either the whole entry or one file of it.
            text = when {
                testInput.isRunning -> "Running…"
                runsWholeEntry -> "Run entry"
                else -> "Run file"
            },
            enabled = !testInput.isRunning && testInput.inputJson.isNotBlank(),
            onClick = onRun,
        )
    }
    val outcome = testInput.outcome
    if (outcome is SimulationOutcome.Completed) {
        // A scoped entry runs the rule once per member, so there may be several results for one id.
        val results = outcome.ruleResults.filter { result -> result.ruleId == ruleId }
        when (results.size) {
            0 -> ContextNote(text = notReported(target = testInput.selectedRuleId))
            1 -> ResultBox(result = results.single())
            else -> MembersBox(ruleId = ruleId, results = results)
        }
    }
    TinyButton(text = "View test & trace →", onClick = onViewTrace)
}

/** The primary "Run" with its play icon (C-01 primary). */
@Suppress("FunctionNaming")
@Composable
private fun RunButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    WorkbenchButton(
        onClick = onClick,
        modifier = Modifier,
        restColor = TextOnPrimary,
        enabled = enabled,
        primary = true,
        // PrimaryBlue would vanish on the light theme's primary fill.
        ringColor = TextOnPrimary,
    ) { color ->
        WorkbenchIcon(icon = WorkbenchIcons.Play, contentDescription = null, tint = color)
        ButtonLabel(text = text, color = color)
    }
}

/** Why the open rule has no result: a Test-mode target filtered the run, or the rule was not in it. */
private fun notReported(target: String): String {
    if (target.isNotBlank()) {
        return "The last run reported only $target, the test target set in Test."
    }
    return "The last run did not include this rule. Run again to include it."
}

/**
 * `.result` in the tone of the branch that ran: bold "<status> · id" (with the member for a scoped entry of
 * one member), then the outputs or "No output".
 */
@Suppress("FunctionNaming")
@Composable
private fun ResultBox(result: RuleResult) {
    val outputs = result.assignments.map { line -> "set $line" } + result.actions
    ResultFrame(
        tone = toneOf(status = result.status),
        headline = "${statusLabel(status = result.status)} · ${result.displayLabel}",
    ) { color ->
        Text(
            text = outputs.joinToString(separator = " · ").ifEmpty { "No output" },
            style = WorkbenchType.mono,
            color = color,
        )
    }
}

/**
 * A scoped entry's answer: how many members ended in each status, never one member's answer as the rule's.
 * The tone is a status's only when every member agrees; the outputs differ per member, so they are in Test.
 */
@Suppress("FunctionNaming")
@Composable
private fun MembersBox(ruleId: String, results: List<RuleResult>) {
    val counts = results.groupingBy { result -> result.status }.eachCount()
        .entries.sortedByDescending { entry -> entry.value }
    val tone = counts.singleOrNull()?.let { only -> toneOf(status = only.key) } ?: (TextSecondary to Bg)
    ResultFrame(tone = tone, headline = "$ruleId · ${results.size} members") { color ->
        Text(
            text = counts.joinToString(separator = " · ") { (status, count) ->
                "${statusLabel(status = status)} for $count of ${results.size}"
            },
            style = WorkbenchType.input,
            color = color,
        )
        Text(text = "Outputs per member are in Test & trace.", style = WorkbenchType.small, color = color)
    }
}

@Suppress("FunctionNaming")
@Composable
private fun ResultFrame(
    tone: Pair<Color, Color>,
    headline: String,
    content: @Composable ColumnScope.(Color) -> Unit,
) {
    val (text, background) = tone
    Column(
        modifier = Modifier
            // `.result { margin-top: 10px }`, of which the section's gap already gives ROW_GAP.
            .padding(top = CanvasDimens.RESULT_MARGIN_TOP - ControlDimens.ROW_GAP)
            .fillMaxWidth()
            .background(color = background, shape = RoundedCornerShape(size = CanvasDimens.RESULT_RADIUS))
            .padding(all = CanvasDimens.RESULT_PADDING),
    ) {
        Text(text = headline, style = WorkbenchType.input.merge(other = WorkbenchType.strong), color = text)
        content(text)
    }
}

/** The prototype's tones by branch: `then` green, `else` gray, `not exists` amber, no output gray. */
private fun toneOf(status: RuleMatchStatus): Pair<Color, Color> {
    return when (status) {
        RuleMatchStatus.MATCHED -> AccentGreen to AccentGreenSoft
        RuleMatchStatus.NOT_EXISTS_MATCHED -> AccentOrange to AccentOrangeSoft
        else -> TextSecondary to Bg
    }
}

private fun statusLabel(status: RuleMatchStatus): String {
    return when (status) {
        RuleMatchStatus.MATCHED -> "Matched"
        RuleMatchStatus.ELSE_MATCHED -> "Else"
        RuleMatchStatus.NOT_EXISTS_MATCHED -> "Not exists"
        RuleMatchStatus.PARTIAL -> "Partial"
        RuleMatchStatus.NO_MATCH -> "No match"
        RuleMatchStatus.NOT_EVALUATED -> "Not evaluated"
    }
}

/**
 * "In scope": what can be named at the selection — the variables earlier rules publish, each linked to the
 * rule that publishes it, and the record's fields; or, inside a list, the element's members.
 */
@Suppress("FunctionNaming")
@Composable
internal fun ScopeSection(
    scope: ContextScope,
    onOpenSchema: () -> Unit,
    onOpenProducer: (EarlierVariable) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "In scope",
            style = WorkbenchType.h3,
            color = TextPrimary,
            modifier = Modifier
                .weight(weight = 1f)
                .semantics { heading() },
        )
        TinyButton(text = "Schema →", onClick = onOpenSchema)
    }
    if (scope.variables.isNotEmpty()) {
        Cap(text = "Earlier variables")
        scope.variables.forEach { variable ->
            ProducerLink(variable = variable, onClick = { onOpenProducer(variable) })
        }
    }
    Cap(text = scope.title)
    if (scope.fields.isEmpty()) {
        ContextNote(text = "Nothing declared here. Load a schema to see what a rule can name.")
    }
    scope.fields.forEach { field -> FieldRow(field = field) }
    scope.note?.let { note -> ContextNote(text = note) }
}

/** A `TinyButton` link that ends in an ellipsis instead of being cut off in the narrow column. */
@Suppress("FunctionNaming")
@Composable
private fun ProducerLink(variable: EarlierVariable, onClick: () -> Unit) {
    WorkbenchButton(
        onClick = onClick,
        modifier = Modifier,
        restColor = PrimaryBlue,
        bordered = false,
        paddingH = ControlDimens.LINK_PADDING_H,
        paddingV = ControlDimens.LINK_PADDING_V,
    ) { color ->
        ButtonLabel(
            text = "${variable.name} ← ${variable.producerRuleId}",
            color = color,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(weight = 1f, fill = false),
        )
    }
}

/** A record field: its name as a `token`, its type `small` at the end. */
@Suppress("FunctionNaming")
@Composable
private fun FieldRow(field: CatalogFieldInfo) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        Text(
            text = field.id,
            style = WorkbenchType.token,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(weight = 1f),
        )
        Text(
            text = field.type,
            style = WorkbenchType.small,
            color = TextSecondary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Suppress("FunctionNaming")
@Composable
private fun ContextNote(text: String) {
    Text(text = text, style = WorkbenchType.small, color = TextSecondary)
}
