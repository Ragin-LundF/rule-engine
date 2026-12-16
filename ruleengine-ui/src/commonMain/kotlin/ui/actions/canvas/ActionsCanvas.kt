package ui.actions.canvas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import ui.AccentOrange
import ui.AccentPurple
import ui.AccentPurpleSoft
import ui.AccentRed
import ui.TextMuted
import ui.TextSecondary
import ui.actions.ActionIssues
import ui.actions.model.ActionEditorState
import ui.actions.model.EditableAction
import ui.actions.model.withNewAction
import ui.components.AccentTile
import ui.components.CanvasHeading
import ui.components.DeclarationRow
import ui.components.TinyButton
import ui.components.UsageChip
import ui.components.icons.WorkbenchIcons
import ui.schema.IssueLevel
import ui.schema.SchemaIssue
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.workbench.unparsableRefusal

/**
 * The action schema as an outline: one line per action, written as the call a rule makes.
 *
 * `decision(string)` rather than a name beside a row of tick-boxes, because the signature is the thing:
 * `argTypes` declares **whether** the action takes an argument (at most one) and **its type**, and a set
 * of chips can say neither. Reading the declaration the way a rule writes it is what makes an arity
 * mismatch visible before the rule is written rather than after it fails to compile.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun ActionsCanvas(
    state: ActionEditorState,
    onStateChange: (ActionEditorState) -> Unit,
    modifier: Modifier = Modifier,
    /** The action the Inspector is on, highlighted here. */
    selectedName: String? = null,
    onSelectName: (String) -> Unit = {},
    /** How many loaded rules emit each action. Empty when nothing is parsed. */
    emittedBy: Map<String, Int> = emptyMap(),
    /** A rule file that does not parse: emitters are unknown, so no action is removed. */
    unparsableFile: String? = null,
    onMessage: (String) -> Unit = {},
) {
    val editable = !state.isReadOnly

    Column(modifier = modifier.fillMaxSize().verticalScroll(state = rememberScrollState())) {
        Column(modifier = Modifier.widthIn(max = CanvasDimens.CONTENT_MAX_WIDTH).fillMaxWidth()) {
            if (state.isReadOnly) {
                Text(
                    text = "Read-only: the YAML uses constructs this editor cannot round-trip. " +
                        "Edit the text directly.",
                    style = WorkbenchType.small,
                    color = AccentOrange,
                    modifier = Modifier.padding(bottom = ControlDimens.ROW_GAP),
                )
            }
            CanvasHeading(
                title = "Available actions",
                summary = "Calls a rule can emit, each with at most one argument.",
            )
            if (editable) {
                TinyButton(
                    text = "+ action",
                    onClick = {
                        val added = state.withNewAction()
                        onStateChange(added)
                        onSelectName(added.actions.last().name)
                    },
                    modifier = Modifier.padding(bottom = ControlDimens.ROW_GAP),
                )
            }
            state.actions.forEachIndexed { index, action ->
                ActionRow(
                    action = action,
                    selected = action.name == selectedName,
                    editable = editable,
                    emitted = emittedBy[action.name],
                    onSelect = { onSelectName(action.name) },
                    onRemove = {
                        val blocked = ActionCanvasGuards.blockedRemoval(
                            name = action.name,
                            emittedBy = emittedBy[action.name] ?: 0,
                            unparsableFile = unparsableFile,
                        )
                        if (blocked != null) {
                            onMessage(blocked)
                        } else {
                            onStateChange(state.copy(actions = state.actions.filterIndexed { at, _ -> at != index }))
                        }
                    },
                )
            }
            if (state.actions.isEmpty()) {
                Text(
                    text = "(no actions yet — a rule's then block has nothing it may emit)",
                    style = WorkbenchType.small,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = CanvasDimens.SECTION_PADDING_V),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun ActionRow(
    action: EditableAction,
    selected: Boolean,
    editable: Boolean,
    emitted: Int?,
    onSelect: () -> Unit,
    onRemove: () -> Unit,
) {
    val issues = ActionIssues.ofAction(action = action, emittedBy = emitted)

    DeclarationRow(
        selected = selected,
        onClick = onSelect,
        accent = AccentPurple,
        actions = {
            if (selected && editable) {
                TinyButton(text = "×", onClick = onRemove)
            }
        },
    ) {
        Column(
            modifier = Modifier.weight(weight = 1f),
            verticalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
        ) {
            FlowRow(
                verticalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                AccentTile(
                    icon = WorkbenchIcons.Actions,
                    color = AccentPurple,
                    soft = AccentPurpleSoft,
                    modifier = Modifier.padding(end = ControlDimens.TAG_GAP),
                )
                Mono(text = action.name.ifBlank { "…" }, color = AccentPurple, bold = true)
                Mono(text = "(", color = TextMuted)
                action.argTypes.forEachIndexed { index, type ->
                    if (index > 0) Mono(text = ", ", color = TextMuted)
                    Mono(text = type, color = AccentOrange)
                }
                Mono(text = ")", color = TextMuted)
            }
            if (action.purpose.isNotBlank()) {
                Text(text = action.purpose, style = WorkbenchType.small, color = TextSecondary, maxLines = 1)
            }
            issues.firstOrNull { issue -> issue.level != IssueLevel.NOTE }
                ?.let { issue -> IssueNote(issue = issue) }
        }
        emitted?.let { count -> UsageChip(count = count, zeroLabel = "unused") }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun Mono(text: String, color: Color, bold: Boolean = false) {
    Text(
        text = text,
        style = if (bold) WorkbenchType.token else WorkbenchType.mono,
        color = color,
        // The signature wraps between its parts, never inside one: a type split across two lines is the
        // `inte` / `ger` defect the prototype's measurement pass caught.
        maxLines = 1,
        softWrap = false,
    )
}

@Suppress("FunctionNaming")
@Composable
private fun IssueNote(issue: SchemaIssue) {
    Text(
        text = issue.message,
        style = WorkbenchType.small,
        color = if (issue.level == IssueLevel.ERROR) AccentRed else AccentOrange,
    )
}

/** Guards on the canvas's structural gestures. */
internal object ActionCanvasGuards {

    /**
     * Why [name] may not be removed, or null when it may.
     *
     * An action a loaded rule emits is not deleted silently: a rule emitting an undeclared action does
     * not compile, so the delete would break the entry. Same rule as the schema canvas's, and as the
     * Builder's. While a rule file does not parse, its emitters are unknown and nothing is removed.
     */
    fun blockedRemoval(name: String, emittedBy: Int, unparsableFile: String?): String? {
        if (unparsableFile != null) {
            return unparsableRefusal(file = unparsableFile)
        }
        if (emittedBy <= 0) {
            return null
        }
        return "Not removed: $name is emitted by " + (if (emittedBy == 1) "1 rule" else "$emittedBy rules") +
            ". A rule emitting an undeclared action does not compile."
    }
}
