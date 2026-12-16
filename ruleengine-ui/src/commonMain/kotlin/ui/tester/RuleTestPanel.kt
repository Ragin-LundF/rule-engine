package ui.tester

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import ui.AccentGreen
import ui.AccentGreenSoft
import ui.AccentRed
import ui.AccentRedSoft
import ui.Bg
import ui.BorderColor
import ui.PrimaryBlue
import ui.TextPrimary
import ui.TextSecondary
import ui.components.PrimaryButton
import ui.components.SectionTitle
import ui.components.style.focusRing
import ui.components.text.rememberTextFieldStateOf
import ui.tester.model.SimulationOutcome
import ui.tester.model.TestInputState
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens

/**
 * Test panel composable — allows the user to paste sample JSON and run the selected rule.
 *
 * @param state         Current [TestInputState].
 * @param onJsonChange  Called when the user edits the JSON input.
 * @param onRunTest     Called when the user clicks [Run test].
 */
@Suppress("FunctionNaming")
@Composable
fun RuleTestPanel(
    state: TestInputState,
    onJsonChange: (String) -> Unit,
    onRunTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(state = rememberScrollState())
            .padding(all = ControlDimens.COL_GAP),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP),
    ) {
        SectionTitle(text = "Simulate")
        TestInputField(state = state, onJsonChange = onJsonChange)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            PrimaryButton(
                text = if (state.isRunning) "Running…" else "Run test",
                enabled = !state.isRunning && state.inputJson.isNotBlank(),
                onClick = onRunTest,
            )
        }
        TestOutcomeView(outcome = state.outcome)
    }
}

/**
 * The input JSON the simulation runs against: a `textarea` (1 dp border, control radius, the
 * focus ring on keyboard focus). [textStyle] and [fill] are the field's own: 12 px on `Bg` in the aside, 13 px
 * on paper in Test mode.
 */
@Suppress("FunctionNaming")
@Composable
internal fun TestInputField(
    state: TestInputState,
    onJsonChange: (String) -> Unit,
    height: Dp = CanvasDimens.TEST_INPUT_HEIGHT,
    textStyle: TextStyle = WorkbenchType.num,
    fill: Color = Bg,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    val field = rememberTextFieldStateOf(value = state.inputJson, onValueChange = onJsonChange)
    BasicTextField(
        state = field,
        modifier = modifier
            .fillMaxWidth()
            .height(height = height)
            .semantics { contentDescription = "Input JSON" }
            .clip(shape = shape)
            .background(color = fill)
            .focusRing(shape = shape)
            .border(width = ControlDimens.BORDER, color = BorderColor, shape = shape)
            .padding(horizontal = ControlDimens.CONTROL_PADDING_H, vertical = ControlDimens.CONTROL_PADDING_V),
        textStyle = textStyle.copy(color = TextPrimary),
        cursorBrush = SolidColor(value = PrimaryBlue),
        decorator = { innerTextField ->
            if (field.text.isEmpty()) {
                Text(text = INPUT_PLACEHOLDER, style = textStyle, color = TextSecondary)
            }
            innerTextField()
        },
    )
}

private const val INPUT_PLACEHOLDER = """
    {
      "purpose": "rent",
      "amount": 750
    }
""".trimIndent()

/** What the last run produced — nothing at all until one has been made. */
@Suppress("FunctionNaming")
@Composable
private fun TestOutcomeView(outcome: SimulationOutcome) {
    when (outcome) {
        is SimulationOutcome.Idle -> Unit

        is SimulationOutcome.Completed -> {
            val matched = outcome.matchedCount > 0
            OutcomeBlock(
                label = "${outcome.matchedCount} of ${outcome.ruleResults.size} rules matched",
                text = if (matched) AccentGreen else TextSecondary,
                background = if (matched) AccentGreenSoft else Bg,
            )
            RuleResultsView(results = outcome.ruleResults)
        }

        is SimulationOutcome.ValidationFailed -> RefusedOutcome(label = "Validation failed", reason = outcome.reason)
        is SimulationOutcome.InvalidJson -> RefusedOutcome(label = "Invalid JSON", reason = outcome.reason)
    }
}

@Composable
private fun RefusedOutcome(label: String, reason: String) {
    OutcomeBlock(label = label, text = AccentRed, background = AccentRedSoft)
    Text(text = reason, style = WorkbenchType.num, color = AccentRed)
}

@Composable
private fun OutcomeBlock(label: String, text: Color, background: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(color = background, shape = RoundedCornerShape(size = CanvasDimens.RESULT_RADIUS))
            .padding(all = CanvasDimens.RESULT_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = WorkbenchType.input.merge(other = WorkbenchType.strong), color = text)
    }
}
