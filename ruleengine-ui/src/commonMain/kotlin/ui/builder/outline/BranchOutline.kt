package ui.builder.outline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ruleengine.core.domain.dto.RuleBranch
import ruleengine.dsl.ast.rule.AssignmentKindAst
import ui.TextSecondary
import ui.builder.BuilderToRuleDsl
import ui.builder.OperandText
import ui.builder.model.LiteralKind
import ui.builder.model.catalog.CatalogActionInfo
import ui.builder.model.containsRaw
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableBuilderAction
import ui.builder.model.mutable.MutableBuilderVariable
import ui.components.StatusBadge
import ui.components.TinyButton
import ui.components.header.model.BadgeTone
import ui.components.icons.WorkbenchIcons
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens

/**
 * C-15: one outcome block as an outline section — its header with the add link, its statements, its stop.
 *
 * The three blocks read in the order the DSL requires — `then`, `else`, `not_exists` — so a rule edited here always
 * parses back. An empty optional block is a section with nothing in it: the file has no such block until something
 * is added, because an empty `else` does not parse.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun BranchOutline(
    state: BuilderEditorState,
    branch: RuleBranch,
    catalogActions: List<CatalogActionInfo>,
    selectedStatementId: String?,
    onSelectStatement: (RuleBranch, String) -> Unit,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
    inlineEditor: @Composable () -> Unit,
) {
    val stops = state.stopOf(branch = branch)
    val statements = state.variablesOf(branch = branch).size + state.actionsOf(branch = branch).size

    Column(modifier = Modifier.fillMaxWidth()) {
        OutcomeHeader(branch = branch) {
            OutcomeAddLink(
                state = state,
                branch = branch,
                catalogActions = catalogActions,
                empty = statements == 0 && !stops,
                onEdited = onEdited,
                onMessage = onMessage,
            )
        }
        EmptyOutcomeNote(state = state, branch = branch)

        StatementRows(
            state = state,
            branch = branch,
            selectedStatementId = selectedStatementId,
            onSelectStatement = onSelectStatement,
            inlineEditor = inlineEditor,
        )

        // `stop` is a tag and never a statement row: there is nothing about it to edit. It is held as a flag on the
        // branch, which is what keeps it pinned to the end however the author edits around it.
        if (stops) {
            StopRow(
                onRemove = { removeStop(state = state, branch = branch, onEdited = onEdited, onMessage = onMessage) },
            )
        }
    }
}

/**
 * The block's statements, assignments first.
 *
 * That order is the engine's, not a presentation choice: an assignment publishes its value before the same rule's
 * actions resolve, so an action that reads `$total` sees what the `set` above it wrote.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun StatementRows(
    state: BuilderEditorState,
    branch: RuleBranch,
    selectedStatementId: String?,
    onSelectStatement: (RuleBranch, String) -> Unit,
    inlineEditor: @Composable () -> Unit,
) {
    val variables = state.variablesOf(branch = branch)
    variables.forEachIndexed { index, variable ->
        StatementLine(
            text = statementText(assignment = variable),
            codeOnly = variable.expression.containsRaw,
            editLabel = editLabel(branch = branch, number = index + 1),
            selected = variable.id == selectedStatementId,
            onSelect = { onSelectStatement(branch, variable.id) },
        )
        if (variable.id == selectedStatementId) {
            InlineEditorFrame(content = inlineEditor)
        }
    }

    state.actionsOf(branch = branch).forEachIndexed { index, action ->
        StatementLine(
            text = statementText(action = action),
            codeOnly = isCodeOnly(action = action),
            editLabel = editLabel(branch = branch, number = variables.size + index + 1),
            selected = action.id == selectedStatementId,
            onSelect = { onSelectStatement(branch, action.id) },
        )
        if (action.id == selectedStatementId) {
            InlineEditorFrame(content = inlineEditor)
        }
    }
}

/** C-15 header row: the branch tag, what it means, then [end] — the add link in the outline. */
@Suppress("FunctionNaming")
@Composable
internal fun OutcomeHeader(branch: RuleBranch, end: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        StatusBadge(label = branchName(branch = branch).uppercase(), tone = branchTone(branch = branch))
        Text(
            text = branchMeaning(branch = branch),
            style = WorkbenchType.small,
            color = TextSecondary,
            modifier = Modifier.weight(weight = 1f),
        )
        end()
    }
}

/**
 * C-15 statement row: an optional [lead] (the Board's grip), the statement as one token, the edit icon, and an
 * optional [trail] (the Board's remove icon) at the end. Both the token and the edit icon open the statement's editor;
 * with no [editLabel] the edit icon is left out.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun StatementLine(
    text: String,
    codeOnly: Boolean,
    editLabel: String?,
    selected: Boolean,
    onSelect: () -> Unit,
    lead: @Composable () -> Unit = {},
    trail: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().rowSurface(selected = selected),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        lead()
        Box(modifier = Modifier.weight(weight = 1f)) {
            StatementTokens(text = text, codeOnly = codeOnly, onClick = onSelect)
        }
        if (editLabel != null) {
            TinyButton(text = editLabel, icon = WorkbenchIcons.Edit, muted = true, onClick = onSelect)
        }
        trail()
    }
}

/**
 * What an empty optional block means, under its header: without `else` nothing happens when the conditions are
 * false; without `not_exists` missing data goes to `else`, and declaring it changes what NOT means for missing data
 * (docs/rules.md, `not_exists`).
 */
@Suppress("FunctionNaming")
@Composable
internal fun EmptyOutcomeNote(state: BuilderEditorState, branch: RuleBranch) {
    if (state.hasBranch(branch = branch)) {
        return
    }
    val note = when (branch) {
        RuleBranch.THEN -> return
        RuleBranch.ELSE -> "Without Else, nothing happens when the conditions are false."
        RuleBranch.NOT_EXISTS ->
            "Without it, missing data goes to Else. Adding it changes what NOT means for missing data."
    }
    Text(text = note, style = WorkbenchType.small, color = TextSecondary)
}

/** C-15 stop: the amber "Stop run" tag, what it does, and the close icon that removes it. */
@Suppress("FunctionNaming")
@Composable
internal fun StopRow(onRemove: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        StatusBadge(label = "Stop run", tone = BadgeTone.WARNING)
        Text(
            text = "Later rules will be skipped.",
            style = WorkbenchType.small,
            color = TextSecondary,
            modifier = Modifier.weight(weight = 1f),
        )
        TinyButton(text = "Remove stop", icon = WorkbenchIcons.Close, onClick = onRemove)
    }
}

/** Removes the stop of [branch], or says why not: a `then` holding only its stop would be empty and not parse. */
internal fun removeStop(
    state: BuilderEditorState,
    branch: RuleBranch,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val statements = state.variablesOf(branch = branch).size + state.actionsOf(branch = branch).size
    if (branch == RuleBranch.THEN && statements == 0) {
        onMessage(KEEP_THEN)
        return
    }
    state.setStop(branch = branch, stop = false)
    onEdited()
}

/** "Then", "Else", "Not exists": the branch as C-15 names it. */
internal fun branchName(branch: RuleBranch): String {
    return when (branch) {
        RuleBranch.THEN -> "Then"
        RuleBranch.ELSE -> "Else"
        RuleBranch.NOT_EXISTS -> "Not exists"
    }
}

private fun branchMeaning(branch: RuleBranch): String {
    return when (branch) {
        RuleBranch.THEN -> "When true"
        RuleBranch.ELSE -> "When false"
        RuleBranch.NOT_EXISTS -> "When data is missing"
    }
}

private fun branchTone(branch: RuleBranch): BadgeTone {
    return when (branch) {
        RuleBranch.THEN -> BadgeTone.SUCCESS
        RuleBranch.ELSE -> BadgeTone.NEUTRAL
        RuleBranch.NOT_EXISTS -> BadgeTone.WARNING
    }
}

/** The edit icon's name: "Edit Then outcome 2" — the number tells the block's statements apart. */
internal fun editLabel(branch: RuleBranch, number: Int): String {
    return "Edit ${branchName(branch = branch)} outcome $number"
}

/** An action as the file writes it, its `extract` clause included. */
internal fun statementText(action: MutableBuilderAction): String {
    return BuilderToRuleDsl.renderAction(action = action).ifBlank { "…" }
}

/** A `set` or `add` as the file writes it. */
internal fun statementText(assignment: MutableBuilderVariable): String {
    val value = OperandText.toDsl(operand = assignment.expression)
    val name = assignment.name.ifBlank { "…" }
    return when (assignment.kind) {
        AssignmentKindAst.SET -> "set $name = $value"
        AssignmentKindAst.ADD -> "add $value to $name"
    }
}

/** True when an argument of [action] is kept as written (a list), which only Code or its code field edits. */
internal fun isCodeOnly(action: MutableBuilderAction): Boolean {
    return action.arguments.indices.any { index -> action.argumentKind(index = index) == LiteralKind.RAW }
}

private const val KEEP_THEN = "A rule needs at least one outcome in THEN — add another before removing the stop."
