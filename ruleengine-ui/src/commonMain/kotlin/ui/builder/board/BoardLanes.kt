package ui.builder.board

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import ruleengine.core.domain.dto.RuleBranch
import ui.AccentCyan
import ui.AccentRed
import ui.BgSurface
import ui.BorderColor
import ui.PrimaryGlow
import ui.builder.board.model.DropTarget
import ui.builder.model.catalog.CatalogActionInfo
import ui.builder.model.containsRaw
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.outline.EmptyOutcomeNote
import ui.builder.outline.OutcomeAddLink
import ui.builder.outline.OutcomeHeader
import ui.builder.outline.StatementLine
import ui.builder.outline.StopRow
import ui.builder.outline.branchAccent
import ui.builder.outline.branchName
import ui.builder.outline.editLabel
import ui.builder.outline.isCodeOnly
import ui.builder.outline.removeStop
import ui.builder.outline.statementText
import ui.components.TinyButton
import ui.components.accentRail
import ui.components.icons.WorkbenchIcons
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens

/**
 * The three outcomes side by side (C-15 on the Board: each a `.section.box`), with the outline's rows.
 *
 * The outline shows them stacked in DSL order, which is right for reading the file. Side by side is right for a
 * different question: *what does this rule do in each case*.
 *
 * All three lanes are always drawn, including the ones the rule does not have. An absent `else` is a decision — the
 * rule does nothing when the condition is false — and a lane that says "When false" with nothing in it shows it.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun BoardLanes(
    state: BuilderEditorState,
    catalogActions: List<CatalogActionInfo>,
    drag: BoardDragState,
    selectedStatementId: String?,
    onSelectStatement: (RuleBranch, String) -> Unit,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // `.scroll > .lanes { grid-template-columns: repeat(3, minmax(170px, 1fr)) }`: a share of the width, never under
    // LANES_MIN_WIDTH — below that the lanes scroll sideways instead of squeezing.
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = CanvasDimens.LANES_COLUMNS
        val share = (maxWidth - CanvasDimens.LANES_GAP * (columns - 1)) / columns
        val laneWidth = maxOf(CanvasDimens.LANES_MIN_WIDTH, share)
        // Max intrinsic height: every lane, and so every drop target, is as tall as the tallest.
        Row(
            modifier = Modifier
                .horizontalScroll(state = rememberScrollState())
                .height(intrinsicSize = IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(space = CanvasDimens.LANES_GAP),
            verticalAlignment = Alignment.Top,
        ) {
            BoardLaneRow(
                state = state,
                catalogActions = catalogActions,
                drag = drag,
                selectedStatementId = selectedStatementId,
                onSelectStatement = onSelectStatement,
                onEdited = onEdited,
                onMessage = onMessage,
                laneWidth = laneWidth,
            )
        }
    }
}

/** The three lanes, each [laneWidth] wide. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun BoardLaneRow(
    state: BuilderEditorState,
    catalogActions: List<CatalogActionInfo>,
    drag: BoardDragState,
    selectedStatementId: String?,
    onSelectStatement: (RuleBranch, String) -> Unit,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
    laneWidth: Dp,
) {
    RuleBranch.entries.forEach { branch ->
        Lane(
            branch = branch,
            state = state,
            catalogActions = catalogActions,
            drag = drag,
            selectedStatementId = selectedStatementId,
            onSelectStatement = onSelectStatement,
            onEdited = onEdited,
            onMessage = onMessage,
            modifier = Modifier.width(width = laneWidth),
        )
    }
}

/** One lane: its header, its statements, and a stop at the foot if it has one. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun Lane(
    branch: RuleBranch,
    state: BuilderEditorState,
    catalogActions: List<CatalogActionInfo>,
    drag: BoardDragState,
    selectedStatementId: String?,
    onSelectStatement: (RuleBranch, String) -> Unit,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val target = DropTarget.Lane(branch = branch)
    val isHovered = drag.hovered == target
    val shape = RoundedCornerShape(size = CanvasDimens.BOX_RADIUS)

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape = shape)
            .background(color = if (isHovered && drag.refusal == null) PrimaryGlow else BgSurface)
            .border(
                width = ControlDimens.BORDER,
                color = when {
                    isHovered && drag.refusal != null -> AccentRed
                    isHovered -> AccentCyan
                    else -> BorderColor
                },
                shape = shape,
            )
            .accentRail(color = branchAccent(branch = branch), shape = shape)
            .dropTarget(state = drag, target = target)
            .padding(horizontal = CanvasDimens.SECTION_PADDING_H, vertical = CanvasDimens.SECTION_PADDING_V),
    ) {
        val statements = state.variablesOf(branch = branch).size + state.actionsOf(branch = branch).size
        OutcomeHeader(branch = branch) {
            OutcomeAddLink(
                state = state,
                branch = branch,
                catalogActions = catalogActions,
                empty = statements == 0 && !state.stopOf(branch = branch),
                onEdited = onEdited,
                onMessage = onMessage,
            )
        }
        DropRefusal(drag = drag, target = target)
        EmptyOutcomeNote(state = state, branch = branch)

        LaneStatements(
            branch = branch,
            state = state,
            drag = drag,
            selectedStatementId = selectedStatementId,
            onSelectStatement = onSelectStatement,
            onEdited = onEdited,
            onMessage = onMessage,
        )

        if (state.stopOf(branch = branch)) {
            StopRow(
                onRemove = { removeStop(state = state, branch = branch, onEdited = onEdited, onMessage = onMessage) },
            )
        }
    }
}

/** A lane's statements, assignments first — the engine's order, as in the outline. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun LaneStatements(
    branch: RuleBranch,
    state: BuilderEditorState,
    drag: BoardDragState,
    selectedStatementId: String?,
    onSelectStatement: (RuleBranch, String) -> Unit,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val variables = state.variablesOf(branch = branch)
    val rows = variables.map { variable ->
        LaneRow(
            id = variable.id,
            text = statementText(assignment = variable),
            codeOnly = variable.expression.containsRaw,
        )
    } + state.actionsOf(branch = branch).map { action ->
        LaneRow(id = action.id, text = statementText(action = action), codeOnly = isCodeOnly(action = action))
    }
    rows.forEachIndexed { index, row ->
        // Keyed by id: a moved statement keeps its own grip, and with it the keyboard focus.
        key(row.id) {
            StatementLine(
                text = row.text,
                codeOnly = row.codeOnly,
                // Selecting a statement on the Board opens it under its row in the Outline, where it is edited.
                editLabel = editLabel(branch = branch, number = index + 1),
                selected = row.id == selectedStatementId,
                onSelect = { onSelectStatement(branch, row.id) },
                lead = {
                    StatementGrip(
                        statementId = row.id,
                        text = row.text,
                        branch = branch,
                        state = state,
                        drag = drag,
                        onEdited = onEdited,
                        onMessage = onMessage,
                    )
                },
                trail = {
                    TinyButton(
                        text = "Remove ${branchName(branch = branch)} outcome ${index + 1}",
                        icon = WorkbenchIcons.Close,
                        muted = true,
                        onClick = {
                            removeStatement(
                                state = state,
                                id = row.id,
                                onEdited = onEdited,
                                onMessage = onMessage,
                            )
                        },
                    )
                },
            )
        }
    }
}

/** Removes the statement, or says why it has to stay — the same guard as the editor's "Remove statement". */
private fun removeStatement(state: BuilderEditorState, id: String, onEdited: () -> Unit, onMessage: (String) -> Unit) {
    val blocked = state.blockedRemoval(id = id)
    if (blocked != null) {
        onMessage(blocked)
        return
    }
    state.removeAction(id = id)
    state.removeVariable(id = id)
    onEdited()
}

/** What a lane row shows: the statement's id, text and whether part of it is code only. */
private class LaneRow(val id: String, val text: String, val codeOnly: Boolean)

/** The `⠿` grip that drags a statement to another lane, or opens its moves from the keyboard. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun StatementGrip(
    statementId: String,
    text: String,
    branch: RuleBranch,
    state: BuilderEditorState,
    drag: BoardDragState,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val subject = BoardDragState.DragSubject.Statement(
        statementId = statementId,
        from = DropTarget.Lane(branch = branch),
    )
    MoveGrip(
        label = text,
        moves = statementMoves(state = state, statementId = statementId, branch = branch),
        drag = Modifier.draggable(
            state = drag,
            subject = subject,
            label = text,
            validate = { dragged, target -> validateDrop(state = state, subject = dragged, target = target) },
            onDrop = { target ->
                applyStatementDrop(state = state, statementId = statementId, from = branch, target = target)
                onEdited()
            },
            onRefused = onMessage,
        ),
        onEdited = onEdited,
        onMessage = onMessage,
    )
}
