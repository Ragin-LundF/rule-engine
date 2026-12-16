package ui.builder.outline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import ui.AccentOrange
import ui.Bg
import ui.BorderColor
import ui.PrimaryBlue
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.RowIssues
import ui.builder.code.LocalCodeSupport
import ui.builder.components.row.GroupRailLabel
import ui.builder.components.row.JoinButton
import ui.builder.components.row.PickBox
import ui.builder.components.row.RowSlots
import ui.builder.components.row.groupRail
import ui.builder.components.row.removeCondition
import ui.builder.components.row.setAllJoins
import ui.builder.components.row.ungroupOrRefuse
import ui.builder.inspector.InspectorAnchor
import ui.builder.keyed.ExpressionShapes
import ui.builder.keyed.KeyedSumBody
import ui.builder.keyed.KeyedSumSummary
import ui.builder.keyed.SourceEdits
import ui.builder.keyed.join.JoinBody
import ui.builder.keyed.join.JoinEdits
import ui.builder.keyed.join.JoinRewrites
import ui.builder.model.keyed.KeyedSumView
import ui.builder.model.keyed.join.JoinView
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.selection.SelectionStep
import ui.components.StatusBadge
import ui.components.TinyButton
import ui.components.header.model.BadgeTone
import ui.components.icons.WorkbenchIcons
import ui.components.style.startAccentBar
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens

/**
 * The `when` block as an outline (C-13/C-14): one line per row, joins in the row's gutter, groups as bracket rails.
 *
 * A row carries only its pick box, number, join, tokens and edit icon; selecting it opens the C-16 editor directly
 * underneath, which holds everything else (NOT, options, "Remove condition"). A join is a pill in the row rather
 * than a row of its own, and a group is a rail, so precedence is geometry rather than keywords to parse.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun OutlineRows(
    nodes: List<MutableConditionNode>,
    state: BuilderEditorState,
    selectedNodeId: String?,
    selectedSteps: List<SelectionStep>?,
    picked: List<String>,
    onSelectNode: (String, List<SelectionStep>) -> Unit,
    onTogglePick: (String) -> Unit,
    onEdited: () -> Unit,
    /** Says why an edit was refused (the toast). */
    onMessage: (String) -> Unit,
    /** The editor drawn under the selected row; null on the Board, which edits in the outline. */
    inlineEditor: (@Composable () -> Unit)?,
    numberPrefix: String = "",
    /** The Board's grip, drop target and drop note; null in the outline, which has the pick box instead. */
    slots: RowSlots? = null,
) {
    // Keyed by id: a moved row keeps its own state (and keyboard focus) instead of handing it to the row now in
    // its old place.
    nodes.forEachIndexed { index, node ->
        key(node.id) {
            val number = numberPrefix + "${index + 1}"
            val toggleJoin: (() -> Unit)? = if (index == 0) {
                null
            } else {
                {
                    node.joinToPrevious = if (node.joinToPrevious == "or") "and" else "or"
                    onEdited()
                }
            }
            when (node) {
                is MutableConditionNode.Group -> {
                    GroupRail(
                        group = node,
                        state = state,
                        number = number,
                        onToggleJoin = toggleJoin,
                        selectedNodeId = selectedNodeId,
                        selectedSteps = selectedSteps,
                        picked = picked,
                        onSelectNode = onSelectNode,
                        onTogglePick = onTogglePick,
                        onEdited = onEdited,
                        onMessage = onMessage,
                        inlineEditor = inlineEditor,
                        slots = slots,
                    )
                }

                else -> ConditionOutlineRow(
                    node = node,
                    line = RowLine(
                        number = number,
                        selected = node.id == selectedNodeId,
                        selectedSteps = if (node.id == selectedNodeId) selectedSteps else null,
                        pickedForGrouping = node.id in picked,
                    ),
                    onToggleJoin = toggleJoin,
                    onSelect = { steps -> onSelectNode(node.id, steps) },
                    onTogglePick = { onTogglePick(node.id) },
                    onRemove = {
                        removeCondition(state = state, id = node.id, onEdited = onEdited, onMessage = onMessage)
                    },
                    state = state,
                    onEdited = onEdited,
                    onMessage = onMessage,
                    inlineEditor = inlineEditor,
                    slots = slots,
                )
            }
        }
    }
}

/** What a row shows about itself: its number and whether it is selected or picked. */
private class RowLine(
    val number: String,
    val selected: Boolean,
    val selectedSteps: List<SelectionStep>?,
    val pickedForGrouping: Boolean,
)

/**
 * One row and — only when selected — its editor open directly underneath.
 *
 * The editor used to be the Inspector on the far side of the window, so the eye travelled between the
 * part being changed and the row it changes. Under the row, the two are read together; depth inside the
 * editor is still navigation (the selection path), so opening a nested level replaces the editor in the
 * same place rather than stacking another one below it.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun ConditionOutlineRow(
    node: MutableConditionNode,
    line: RowLine,
    onToggleJoin: (() -> Unit)?,
    onSelect: (List<SelectionStep>) -> Unit,
    onTogglePick: () -> Unit,
    onRemove: () -> Unit,
    state: BuilderEditorState,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
    inlineEditor: (@Composable () -> Unit)?,
    slots: RowSlots?,
) {
    val support = LocalCodeSupport.current
    val comparison = (node as? MutableConditionNode.ComparisonLeaf)?.inner
    val keyed = comparison?.let { row -> ExpressionShapes.keyedSums(left = row.left, right = row.right) }.orEmpty()
    val joins = comparison?.let { row -> ExpressionShapes.joins(left = row.left, right = row.right) }.orEmpty()
    val steps = line.selectedSteps.orEmpty().takeIf { line.selected }
    // A join inside a keyed sum gets its own view under the keyed one, and holds the editor while one of its inputs
    // is selected.
    val joinSelected = selectsJoinInput(joins = joins, steps = steps)
    val plainEditor = slots != null || keyed.isEmpty() && joins.isEmpty()
    val editor = framed(inlineEditor = inlineEditor)
    Column(modifier = Modifier.fillMaxWidth()) {
        ConditionLine(
            node = node,
            line = line,
            keyed = keyed,
            onToggleJoin = onToggleJoin,
            onSelect = onSelect,
            onTogglePick = onTogglePick,
            onRemove = onRemove,
            slots = slots,
        )
        if (slots == null && comparison != null && keyed.isNotEmpty()) {
            KeyedSumBody(
                comparison = comparison,
                views = keyed,
                selectedSteps = steps.takeIf { !joinSelected },
                onSelect = onSelect,
                edits = SourceEdits(
                    state = state,
                    conditionId = node.id,
                    support = support,
                    selectedSteps = line.selectedSteps,
                    onSelect = onSelect,
                    onEdited = onEdited,
                    onMessage = onMessage,
                ),
                editor = editor,
            )
        }
        if (slots == null && joins.isNotEmpty()) {
            JoinBody(
                views = joins,
                selectedSteps = steps.takeIf { joinSelected || keyed.isEmpty() },
                onSelect = onSelect,
                edits = JoinEdits(
                    state = state,
                    anchor = InspectorAnchor.Condition(conditionId = node.id),
                    support = support,
                    selectedSteps = line.selectedSteps,
                    onSelect = onSelect,
                    onEdited = onEdited,
                    onMessage = onMessage,
                ),
                editor = editor,
            )
        }
        if (plainEditor && line.selected && inlineEditor != null) {
            InlineEditorFrame(content = inlineEditor)
        }
    }
}

/** [inlineEditor] in its frame, or nothing without one. */
private fun framed(inlineEditor: (@Composable () -> Unit)?): @Composable () -> Unit {
    return { inlineEditor?.let { content -> InlineEditorFrame(content = content) } }
}

/** True when [steps] select a named input of one of [joins]. */
private fun selectsJoinInput(joins: List<JoinView>, steps: List<SelectionStep>?): Boolean {
    return steps != null && joins.any { view -> JoinRewrites.selectedInput(view = view, steps = steps) != null }
}

/**
 * C-13: pick box, number, join, NOT tag, the tokens, and the edit and remove icons at the end.
 *
 * The number is the one the trail names — "Condition 2.1" — so a nested row carries its full position.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun ConditionLine(
    node: MutableConditionNode,
    line: RowLine,
    keyed: List<KeyedSumView>,
    onToggleJoin: (() -> Unit)?,
    onSelect: (List<SelectionStep>) -> Unit,
    onTogglePick: () -> Unit,
    onRemove: () -> Unit,
    slots: RowSlots?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(other = slots?.target?.invoke(node) ?: Modifier)
            .rowSurface(selected = line.selected),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = CanvasDimens.ROW_GAP),
    ) {
        RowLead(node = node, line = line, onToggleJoin = onToggleJoin, onTogglePick = onTogglePick, slots = slots)
        Column(modifier = Modifier.weight(weight = 1f)) {
            when (node) {
                is MutableConditionNode.Leaf -> ConditionTokens(condition = node.inner, onSelect = onSelect)

                is MutableConditionNode.ComparisonLeaf -> if (keyed.isEmpty()) {
                    ComparisonTokens(comparison = node.inner, selectedSteps = line.selectedSteps, onSelect = onSelect)
                } else {
                    KeyedSumSummary(comparison = node.inner, views = keyed, withMeta = slots != null)
                }

                is MutableConditionNode.Group -> Unit
            }
            RowIssues.of(node = node)?.let { issue ->
                IssueNote(text = issue)
            }
            slots?.note?.invoke(node)
        }
        TinyButton(
            text = if (keyed.isEmpty()) "Edit condition ${line.number}" else "Comparison",
            // A keyed sum's row reads as its decision, so its way into the comparison is a named link (C-21).
            icon = if (keyed.isEmpty()) WorkbenchIcons.Edit else null,
            muted = true,
            onClick = { onSelect(emptyList()) },
            modifier = if (keyed.isEmpty()) {
                Modifier
            } else {
                Modifier.semantics { contentDescription = "Comparison, condition ${line.number}" }
            },
        )
        TinyButton(
            text = "Remove condition ${line.number}",
            icon = WorkbenchIcons.Close,
            muted = true,
            onClick = onRemove,
        )
    }
}

/**
 * C-13 `.cond`: the row's height and padding, and `.selected`: `Bg` behind the whole row while hovered or selected —
 * the row is the mark, its tokens carry none of their own. Shared by every row; a screen reader hears "selected".
 */
@Composable
internal fun Modifier.rowSurface(selected: Boolean): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val shape = RoundedCornerShape(size = CanvasDimens.ROW_RADIUS)
    return semantics { this.selected = selected }
        .heightIn(min = CanvasDimens.ROW_MIN_HEIGHT)
        .clip(shape = shape)
        .background(color = if (selected || hovered) Bg else Color.Transparent)
        .hoverable(interactionSource = interaction)
        .padding(horizontal = CanvasDimens.ROW_PADDING_H, vertical = CanvasDimens.ROW_PADDING_V)
}

/**
 * What a row starts with: pick box (the Board's grip), number, join (an empty column on a level's first row), NOT
 * tag.
 */
@Suppress("FunctionNaming")
@Composable
private fun RowLead(
    node: MutableConditionNode,
    line: RowLine,
    onToggleJoin: (() -> Unit)?,
    onTogglePick: () -> Unit,
    slots: RowSlots?,
) {
    if (slots != null) {
        slots.lead(node)
    } else {
        PickBox(
            checked = line.pickedForGrouping,
            label = "Select row ${line.number} for grouping",
            onToggle = onTogglePick,
        )
    }
    Text(
        text = line.number,
        style = WorkbenchType.num,
        color = TextSecondary,
        softWrap = false,
        modifier = Modifier.widthIn(min = CanvasDimens.ROW_NUMBER_MIN_WIDTH),
    )
    if (onToggleJoin != null) {
        JoinButton(join = node.joinToPrevious, onToggle = onToggleJoin)
    } else {
        Spacer(modifier = Modifier.width(width = CanvasDimens.JOIN_MIN_WIDTH))
    }
    if (node.negated) {
        StatusBadge(label = "NOT", tone = BadgeTone.WARNING)
    }
}

/**
 * What this row still needs, under the row.
 *
 * A note rather than a wavy underline: the underline says *that* something is wrong and makes the
 * author hunt for what, which on a one-line row with four parts is a guess. There is room to say it.
 */
@Suppress("FunctionNaming")
@Composable
private fun IssueNote(text: String) {
    Text(
        text = "⚠ $text",
        style = WorkbenchType.small,
        color = AccentOrange,
        modifier = Modifier.padding(horizontal = CanvasDimens.ROW_TOKEN_PADDING_H),
    )
}

/** C-14: a group as a bracket rail, its join and meaning on the rail's header. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun GroupRail(
    group: MutableConditionNode.Group,
    state: BuilderEditorState,
    number: String,
    onToggleJoin: (() -> Unit)?,
    selectedNodeId: String?,
    selectedSteps: List<SelectionStep>?,
    picked: List<String>,
    onSelectNode: (String, List<SelectionStep>) -> Unit,
    onTogglePick: (String) -> Unit,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
    inlineEditor: (@Composable () -> Unit)?,
    slots: RowSlots?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(other = slots?.target?.invoke(group) ?: Modifier)
            .groupRail(),
    ) {
        GroupRailHeader(
            group = group,
            state = state,
            number = number,
            onToggleJoin = onToggleJoin,
            selected = group.id == selectedNodeId,
            onSelect = { onSelectNode(group.id, emptyList()) },
            onEdited = onEdited,
            onMessage = onMessage,
        )
        slots?.note?.invoke(group)
        if (group.id == selectedNodeId && inlineEditor != null) {
            InlineEditorFrame(content = inlineEditor)
        }
        OutlineRows(
            nodes = group.nodes.toList(),
            state = state,
            selectedNodeId = selectedNodeId,
            selectedSteps = selectedSteps,
            picked = picked,
            onSelectNode = onSelectNode,
            onTogglePick = onTogglePick,
            onEdited = onEdited,
            onMessage = onMessage,
            inlineEditor = inlineEditor,
            numberPrefix = "$number.",
            slots = slots,
        )
        if (group.nodes.isEmpty()) {
            Text(
                text = "(empty group — it renders as () and does not parse)",
                style = WorkbenchType.small,
                color = TextSecondary,
            )
        }
    }
}

/**
 * The rail's header: its join (or "GROUP" on a level's first row), what it means, "Group N", "Ungroup", and — while
 * selected — the bulk joins and "+ row".
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun GroupRailHeader(
    group: MutableConditionNode.Group,
    state: BuilderEditorState,
    number: String,
    onToggleJoin: (() -> Unit)?,
    selected: Boolean,
    onSelect: () -> Unit,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        if (onToggleJoin != null) {
            JoinButton(join = group.joinToPrevious, onToggle = onToggleJoin)
        } else {
            Text(
                text = "GROUP",
                style = WorkbenchType.join,
                color = PrimaryBlue,
                softWrap = false,
                modifier = Modifier
                    .widthIn(min = CanvasDimens.JOIN_MIN_WIDTH)
                    .padding(horizontal = CanvasDimens.ROW_BUTTON_PADDING_H),
            )
        }
        GroupRailLabel(group = group, number = number, selected = selected, onClick = onSelect)
        TinyButton(
            text = "Ungroup",
            // Every group shows the same word; the name says which group, like "Remove condition N".
            modifier = Modifier.semantics { contentDescription = "Ungroup group $number" },
            onClick = {
                ungroupOrRefuse(state = state, groupId = group.id, onEdited = onEdited, onMessage = onMessage)
            },
        )
        if (selected) {
            TinyButton(text = "all AND", onClick = { setAllJoins(group = group, join = "and", onEdited = onEdited) })
            TinyButton(text = "all OR", onClick = { setAllJoins(group = group, join = "or", onEdited = onEdited) })
            TinyButton(
                text = "+ row",
                onClick = {
                    state.addConditionInside(groupId = group.id)
                    onEdited()
                },
            )
        }
    }
}

/**
 * C-16: the frame the open editor sits in, directly under the row it edits — `Bg`, a 1 dp line, the primary start
 * bar, and a 12 dp column gap between the header and the editor's rows. It never scrolls on its own: the outline
 * around it does.
 */
@Suppress("FunctionNaming")
@Composable
internal fun InlineEditorFrame(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(size = CanvasDimens.EDITOR_RADIUS)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = CanvasDimens.EDITOR_MARGIN_V)
            .clip(shape = shape)
            .background(color = Bg)
            .border(width = ControlDimens.BORDER, color = BorderColor, shape = shape)
            .padding(all = ControlDimens.BORDER)
            .startAccentBar()
            .padding(all = CanvasDimens.EDITOR_PADDING)
            .testTag(tag = INLINE_EDITOR_TAG),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP),
    ) {
        content()
    }
}

/**
 * C-16 header: bold "Condition 2.1" (the number the row, the trail and the preview line use), `small` "Editing
 * <part>", and the end link "Done", which closes the editor.
 */
@Suppress("FunctionNaming")
@Composable
internal fun InlineEditorHeader(title: String, part: String, onDone: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        Text(text = title, style = WorkbenchType.body.merge(other = WorkbenchType.strong), color = TextPrimary)
        Text(
            text = "Editing $part",
            style = WorkbenchType.small,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(weight = 1f),
        )
        TinyButton(text = "Done", onClick = onDone)
    }
}

/** What a test looks the open editor up by. */
const val INLINE_EDITOR_TAG: String = "inline-editor"
