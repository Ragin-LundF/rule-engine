package ui.builder.inspector

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import ui.AccentOrange
import ui.BgSurface
import ui.BorderColor
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.OperandRules
import ui.builder.OperandText
import ui.builder.model.BuilderOperand
import ui.components.Cap
import ui.components.SectionDivider
import ui.components.ToggleButton
import ui.components.WithTooltip
import ui.components.input.FieldLabel
import ui.components.style.focusRing
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens

/**
 * The small controls the builder inspector is built from.
 *
 * Gathered here because the inspector is now the only editing surface: the same labelled field, option
 * list, modifier switch and drill card appear for a condition, an operand, a path segment and a filter,
 * and one definition each is what keeps those four reading as one panel rather than four.
 */

/**
 * C-03: a `small` label above its control, `LABEL_GAP` apart; an optional hint follows the label on its line.
 *
 * A hint wraps to at most [HINT_MAX_LINES] lines; longer, it ends in "…" and shows in full on hover.
 * [labelLines] is how many lines the label line always takes: fields side by side pass the same number, so a
 * wrapping hint never pushes its control below its neighbours'.
 */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorField(
    label: String,
    hint: String? = null,
    modifier: Modifier = Modifier.fillMaxWidth().padding(bottom = ControlDimens.BLOCK_GAP),
    labelLines: Int = 1,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(space = ControlDimens.LABEL_GAP)) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        ) {
            FieldLabel(text = label)
            if (hint != null || labelLines > 1) {
                FieldHint(text = hint.orEmpty(), lines = labelLines)
            }
        }
        content()
    }
}

/** A field's hint: [lines] lines reserved, up to [HINT_MAX_LINES]; cut short, it ends in "…" and shows on hover. */
@Suppress("FunctionNaming")
@Composable
private fun FieldHint(text: String, lines: Int) {
    var cut by remember(text, lines) { mutableStateOf(value = false) }
    val hint: @Composable () -> Unit = {
        Text(
            text = text,
            style = WorkbenchType.small,
            color = TextSecondary,
            minLines = lines,
            maxLines = maxOf(lines, HINT_MAX_LINES),
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout -> cut = layout.hasVisualOverflow },
        )
    }
    if (cut) {
        WithTooltip(text = text, modifier = Modifier, content = hint)
    } else {
        hint()
    }
}

/** A section of one target's editor: a divider, then a `cap` title and an optional hint. */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorSection(
    title: String,
    hint: String? = null,
    /**
     * Whether to draw the rule that separates this section from what is above it.
     *
     * On by default because every section in the panel today follows something — an echo of the DSL the
     * control will generate, a field, or another section. The flag exists for the one case that would
     * look wrong: a section placed first, where a rule at the top of the panel would have nothing above
     * it to separate from.
     */
    divider: Boolean = true,
) {
    if (divider) {
        SectionDivider()
    }
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = ControlDimens.ROW_GAP)) {
        Cap(text = title)
        if (hint != null) {
            Text(text = hint, style = WorkbenchType.small, color = TextSecondary)
        }
    }
}

/** Explanatory text: why an option is missing, what a control will generate, what the engine does. */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorNote(text: String, warning: Boolean = false) {
    Text(
        text = text,
        style = WorkbenchType.small,
        color = if (warning) AccentOrange else TextSecondary,
        modifier = Modifier.fillMaxWidth().padding(bottom = ControlDimens.ROW_GAP),
    )
}

/** The generated DSL for whatever is selected, so the panel is always verifiable against the text. */
@Suppress("FunctionNaming")
@Composable
internal fun DslEcho(text: String) {
    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    Text(
        text = text,
        style = WorkbenchType.codeSmall,
        color = TextSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = ControlDimens.BLOCK_GAP)
            .clip(shape = shape)
            .background(color = BgSurface)
            .border(width = ControlDimens.BORDER, color = BorderColor, shape = shape)
            .padding(horizontal = ControlDimens.CONTROL_PADDING_H, vertical = ControlDimens.CONTROL_PADDING_V),
    )
}

/**
 * A vertical list of choices, each with an optional reason.
 *
 * Preferred over a dropdown wherever the *set* of choices is part of the explanation — which operators
 * a type allows, what each aggregate means. A dropdown hides exactly the thing the author is trying to
 * learn.
 */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorOptions(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    hints: Map<String, String> = emptyMap(),
) {
    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape = shape)
                    .background(color = if (isSelected) PrimaryGlow else BgSurface)
                    .focusRing(shape = shape)
                    .border(
                        width = ControlDimens.BORDER,
                        color = if (isSelected) PrimaryBlue else BorderColor,
                        shape = shape,
                    )
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(option) })
                    .padding(horizontal = ControlDimens.CONTROL_PADDING_H, vertical = ControlDimens.CONTROL_PADDING_V),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
            ) {
                Text(
                    text = option,
                    style = if (isSelected) WorkbenchType.button else WorkbenchType.input,
                    color = if (isSelected) PrimaryBlue else TextPrimary,
                    modifier = Modifier.weight(weight = 1f),
                )
                hints[option]?.let { hint ->
                    Text(text = hint, style = WorkbenchType.small, color = TextSecondary)
                }
            }
        }
    }
}

/**
 * A modifier switch with its own explanation, and a disabled state that says why.
 *
 * A checkbox that changes nothing reads as one that does, so `ignoreCase` on a number is shown
 * disabled with the reason rather than hidden — the author asked about it by looking.
 */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    hint: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = ControlDimens.ROW_GAP),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        ToggleButton(label = label, checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        if (hint != null) {
            Text(
                text = hint,
                style = WorkbenchType.small,
                color = TextSecondary,
                modifier = Modifier.weight(weight = 1f),
            )
        }
    }
}

/**
 * One side of something, shown as its generated text with a way in.
 *
 * This is what replaces inline expansion: the card names the operand and drills to it, so the panel
 * shows one level at a time and the row that owns it never moves.
 */
@Suppress("FunctionNaming")
@Composable
internal fun OperandCard(
    operand: BuilderOperand,
    onDrill: () -> Unit,
    label: String? = null,
    modifier: Modifier = Modifier.fillMaxWidth().padding(bottom = ControlDimens.ROW_GAP),
) {
    val kind = OperandRules.kindOf(operand = operand)
    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(space = ControlDimens.LABEL_GAP)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape = shape)
                .background(color = BgSurface)
                .focusRing(shape = shape)
                .border(width = ControlDimens.BORDER, color = BorderColor, shape = shape)
                .clickable(role = Role.Button, onClick = onDrill)
                .padding(horizontal = ControlDimens.CONTROL_PADDING_H, vertical = ControlDimens.CONTROL_PADDING_V),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        ) {
            Text(text = kind.badge, style = WorkbenchType.token, color = PrimaryBlue)
            Text(
                text = OperandText.toDsl(operand = operand).ifBlank { "…" },
                style = WorkbenchType.mono,
                color = TextPrimary,
                modifier = Modifier.weight(weight = 1f),
            )
            Text(text = "edit ›", style = WorkbenchType.small, color = TextSecondary)
        }
        if (label != null) {
            Text(text = label, style = WorkbenchType.small, color = TextSecondary)
        }
    }
}

/**
 * "What is this side?" — the one control that decides a row's DSL form.
 *
 * There is no mode button anywhere in this panel. Picking a computed kind is what turns a simple
 * condition into a comparison, and making both sides plain again is what turns it back; see
 * `ui.builder.RowForm`. A kind that is out of reach is shown disabled with the reason, because
 * vanishing options are how the old builder made its rules unlearnable.
 */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming")
@Composable
internal fun OperandKindPicker(
    current: OperandRules.OperandKind,
    onSelect: (OperandRules.OperandKind) -> Unit,
    disabledReason: String? = null,
) {
    // Code-only text is read-only: a side holding it cannot be switched, and no side can switch to it.
    if (current == OperandRules.OperandKind.CODE) {
        return
    }
    // The reason answers a click on a blocked kind. Shown up front, it read as an error on a row that is
    // perfectly valid — `purpose contains "rent"` carried a warning before anyone touched it.
    var explained by remember(disabledReason) { mutableStateOf(value = false) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.LABEL_GAP),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
            verticalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
        ) {
            OperandRules.OperandKind.entries.filter { kind -> kind != OperandRules.OperandKind.CODE }.forEach { kind ->
                val computed = kind == OperandRules.OperandKind.AGGREGATE ||
                    kind == OperandRules.OperandKind.CALCULATION ||
                    kind == OperandRules.OperandKind.FUNCTION
                val blocked = disabledReason != null && computed
                KindChip(
                    kind = kind,
                    selected = kind == current,
                    blocked = blocked,
                    onClick = {
                        if (blocked) {
                            explained = true
                        } else {
                            onSelect(kind)
                        }
                    },
                )
            }
        }
        if (disabledReason != null && explained) {
            InspectorNote(text = disabledReason, warning = true)
        }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun KindChip(
    kind: OperandRules.OperandKind,
    selected: Boolean,
    blocked: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(size = ControlDimens.TAG_RADIUS)
    val color = if (selected) PrimaryBlue else TextPrimary
    Row(
        modifier = Modifier
            .alpha(alpha = if (blocked) ControlDimens.DISABLED_ALPHA else 1f)
            .clip(shape = shape)
            .background(color = if (selected) PrimaryGlow else BgSurface)
            .focusRing(shape = shape)
            .border(width = ControlDimens.BORDER, color = if (selected) PrimaryBlue else BorderColor, shape = shape)
            // Still clickable when blocked: the click is what shows the reason.
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = ControlDimens.TAG_PADDING_H, vertical = ControlDimens.TAG_PADDING_V),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
    ) {
        Text(text = kind.badge, style = WorkbenchType.tag, color = if (selected) PrimaryBlue else TextSecondary)
        Text(text = kind.label, style = WorkbenchType.tag, color = color)
    }
}

/** A row of small actions at the foot of an editor — duplicate, remove, change shape. */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorActions(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = ControlDimens.TAG_GAP),
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

/** A hover-highlighted clickable line, used by the crumb trail and the expression outline. */
@Suppress("FunctionNaming")
@Composable
internal fun InspectorLine(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    indent: Int = 0,
) {
    val shape = RoundedCornerShape(size = ControlDimens.TAG_RADIUS)
    Text(
        text = text,
        style = if (selected) WorkbenchType.small.merge(other = WorkbenchType.strong) else WorkbenchType.small,
        color = if (selected) PrimaryBlue else TextSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape = shape)
            .background(color = if (selected) PrimaryGlow else Color.Transparent)
            .focusRing(shape = shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(
                start = CanvasDimens.GROUP_MARGIN_START * indent + ControlDimens.TAG_GAP,
                top = ControlDimens.TAG_PADDING_V,
                bottom = ControlDimens.TAG_PADDING_V,
                end = ControlDimens.TAG_GAP,
            ),
    )
}

/** A hint longer than this many lines ends in "…" (C-03 hints are one short phrase). */
private const val HINT_MAX_LINES: Int = 2
