package ui.builder.board

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.round
import kotlinx.coroutines.isActive
import ruleengine.core.domain.dto.RuleBranch
import ui.AccentCyan
import ui.AccentRed
import ui.BgElevated
import ui.PrimaryBlue
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.BuilderToRuleDsl
import ui.builder.board.ribbon.EntryRibbon
import ui.builder.board.ribbon.RibbonModel
import ui.builder.board.ribbon.VariableFlow
import ui.builder.board.ribbon.model.RibbonGroup
import ui.builder.keyed.ExpressionShapes
import ui.builder.model.BuilderRule
import ui.builder.model.catalog.CatalogActionInfo
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.outline.LockedRuleView
import ui.builder.outline.OutlineSection
import ui.builder.outline.RuleBox
import ui.builder.outline.RuleHeading
import ui.builder.outline.WhenSection
import ui.components.ToggleButton
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.workbench.model.catalog.RuleTreeFile

/**
 * C-19 Board: the run along the top, the hint row, and the selected rule laid out below it — all in one vertical
 * scroll, so every lane stays reachable however short the space above the dock is.
 *
 * The board and the outline are two renderings of one rule and one selection. Nothing here holds
 * editing state of its own — the ribbon is derived from the loaded rules, the rails and lanes read the
 * same `BuilderEditorState`, and a click writes to the same selection the Inspector reads. That is what
 * makes switching canvas keep your place: there is nothing to carry across, because neither canvas owns
 * anything.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun BoardCanvas(
    state: BuilderEditorState,
    catalogActions: List<CatalogActionInfo>,
    files: List<RuleTreeFile>,
    rules: List<BuilderRule>,
    selectedNodeId: String?,
    selectedStatementId: String?,
    onSelectNode: (String) -> Unit,
    onSelectStatement: (RuleBranch, String) -> Unit,
    onSelectRule: (relativePath: String, ruleId: String) -> Unit,
    onDslChange: (String) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    /** Renames the rule and sets its description; returns why it refused, or null when applied. */
    onRenameRule: (oldId: String, newId: String, description: String) -> String? = { _, _, _ -> null },
    /** Every rule id of the entry in run order: the heading's "NN of M" and the rename dialog's taken ids. */
    ruleIds: List<String> = emptyList(),
    /** Hoisted so the workbench can draw a scrollbar beside the board. */
    scroll: ScrollState = rememberScrollState(),
) {
    val drag = remember { BoardDragState() }
    val groups = remember(files, rules) { RibbonModel.groups(files = files, rules = rules) }

    // Which variable's flow is lit, and where the scrolling area is. Both are pure view state — nothing
    // about the rule — so they live here rather than in the selection the Inspector reads.
    var highlightedVariable by remember(state) { mutableStateOf<String?>(value = null) }
    var viewportBounds by remember { mutableStateOf<Rect?>(value = null) }

    val flow = highlightedVariable?.let { name ->
        VariableFlow.of(variable = name, groups = groups)
    }

    // A drag has no scroll of its own, so a card dragged to the bottom edge would otherwise have
    // nowhere to go. This nudges the canvas while the pointer sits near an edge.
    AutoScrollWhileDragging(drag = drag, scroll = scroll, viewport = { viewportBounds })

    fun emit() {
        BuilderToRuleDsl.generate(state = state)?.let(onDslChange)
    }

    Box(modifier = modifier.fillMaxSize()) {
        BoardScroll(
            scroll = scroll,
            contentPadding = contentPadding,
            onViewport = { bounds -> viewportBounds = bounds },
        ) {
            BoardContent(
                state = state,
                catalogActions = catalogActions,
                groups = groups,
                drag = drag,
                flow = flow,
                highlightedVariable = highlightedVariable,
                onHighlight = { name -> highlightedVariable = name },
                selectedNodeId = selectedNodeId,
                selectedStatementId = selectedStatementId,
                onSelectNode = onSelectNode,
                onSelectStatement = onSelectStatement,
                onSelectRule = onSelectRule,
                onEdited = ::emit,
                onMessage = onMessage,
                ruleIds = ruleIds,
                onRename = { newId, description -> onRenameRule(state.ruleId, newId, description) },
            )
        }
        DragGhost(drag = drag, origin = viewportBounds?.topLeft ?: Offset.Zero)
    }
}

/** The one vertical scroll the whole board sits in, content centred; reports its own bounds for edge scrolling. */
@Suppress("FunctionNaming")
@Composable
private fun BoardScroll(
    scroll: ScrollState,
    contentPadding: PaddingValues,
    onViewport: (Rect) -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates -> onViewport(coordinates.boundsInRoot()) }
            .verticalScroll(state = scroll)
            .padding(paddingValues = contentPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content()
    }
}

/**
 * What is being dragged, drawn at the pointer, so the item visibly travels with it. [origin] is the board's top-left
 * in root space, where the drag state keeps the pointer.
 */
@Suppress("FunctionNaming")
@Composable
private fun DragGhost(drag: BoardDragState, origin: Offset) {
    val pointer = drag.pointer ?: return
    if (drag.dragged == null) return
    val shape = RoundedCornerShape(size = CanvasDimens.ROW_RADIUS)
    Text(
        text = drag.label,
        style = WorkbenchType.token,
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .offset { (pointer - origin).round() }
            .widthIn(max = CanvasDimens.RIBBON_CARD_MAX)
            .clip(shape = shape)
            .background(color = BgElevated)
            .border(
                width = ControlDimens.BORDER,
                color = if (drag.refusal == null) PrimaryBlue else AccentRed,
                shape = shape,
            )
            .padding(horizontal = CanvasDimens.ROW_BUTTON_PADDING_H, vertical = CanvasDimens.ROW_BUTTON_PADDING_V),
    )
}

/** `.content`: the ribbon, the hint row and the rule, capped at `CONTENT_MAX_WIDTH` and centred. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun BoardContent(
    state: BuilderEditorState,
    catalogActions: List<CatalogActionInfo>,
    groups: List<RibbonGroup>,
    drag: BoardDragState,
    flow: VariableFlow.Flow?,
    highlightedVariable: String?,
    onHighlight: (String?) -> Unit,
    selectedNodeId: String?,
    selectedStatementId: String?,
    onSelectNode: (String) -> Unit,
    onSelectStatement: (RuleBranch, String) -> Unit,
    onSelectRule: (relativePath: String, ruleId: String) -> Unit,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
    ruleIds: List<String>,
    onRename: (newId: String, description: String) -> String?,
) {
    Column(
        modifier = Modifier.widthIn(max = CanvasDimens.CONTENT_MAX_WIDTH).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.BLOCK_GAP),
    ) {
        Column {
            EntryRibbon(
                groups = groups,
                selectedRuleId = state.ruleId,
                highlighted = flow,
                onSelectRule = onSelectRule,
                modifier = Modifier.fillMaxWidth(),
            )
            BoardHint(
                variables = groups.flatMap { group -> group.cards }
                    .firstOrNull { card -> card.ruleId == state.ruleId }
                    ?.let { card -> (card.reads + card.sets).distinct() }
                    .orEmpty(),
                highlighted = highlightedVariable,
                onHighlight = onHighlight,
            )
            flow?.let { lit -> FlowNote(flow = lit) }
        }

        // C-11 / C-12 as in the outline, with the grip in the pick box's place; the outcomes follow as lanes.
        RuleHeading(state = state, ruleIds = ruleIds, onRename = onRename)
        if (state.isLocked) {
            LockedRuleView(state = state)
            return@Column
        }
        RuleBox {
            OutlineSection(long = ExpressionShapes.hasKeyedSum(nodes = state.conditionNodes), accent = PrimaryBlue) {
                WhenSection(
                    state = state,
                    picked = remember(state) { mutableStateListOf() },
                    selectedNodeId = selectedNodeId,
                    selectedSteps = null,
                    onSelectNode = { nodeId, _ -> onSelectNode(nodeId) },
                    onEdited = onEdited,
                    onTogglePick = {},
                    onMessage = onMessage,
                    inlineEditor = null,
                    slots = boardRowSlots(state = state, drag = drag, onEdited = onEdited, onMessage = onMessage),
                )
            }
        }
        BoardLanes(
            state = state,
            catalogActions = catalogActions,
            drag = drag,
            selectedStatementId = selectedStatementId,
            onSelectStatement = onSelectStatement,
            onEdited = onEdited,
            onMessage = onMessage,
        )
    }
}

/**
 * C-19 hint row: what the two gestures do, then one toggle per `$variable` the selected rule reads or sets — on
 * lights that variable's flow along the ribbon (a click, not a hover: it must be reachable from the keyboard and
 * stay lit while the eye travels).
 */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming")
@Composable
private fun BoardHint(variables: List<String>, highlighted: String?, onHighlight: (String?) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Drag conditions together to group them. Drag outputs between branches.",
            style = WorkbenchType.small,
            color = TextSecondary,
        )
        variables.forEach { name ->
            ToggleButton(
                label = "\$$name",
                checked = name == highlighted,
                onCheckedChange = { on -> onHighlight(if (on) name else null) },
            )
        }
    }
}

/**
 * Scrolls the canvas while a drag hovers near its top or bottom edge.
 *
 * A drag carries no scroll of its own, so without this a card dragged to the bottom of the viewport has
 * nowhere further to go and a lane below the fold is unreachable.
 *
 * The loop reads [BoardDragState.pointer] fresh each frame rather than depending on it as an effect key:
 * keying on the pointer would restart the effect on every pointer move, which is every frame of a drag.
 * Keying on *whether* a drag is active starts it once and cancels it once, and `withFrameNanos` paces it
 * to the display instead of to a timer.
 */
@Suppress("FunctionNaming")
@Composable
private fun AutoScrollWhileDragging(
    drag: BoardDragState,
    scroll: ScrollState,
    viewport: () -> Rect?,
) {
    val dragging = drag.dragged != null

    LaunchedEffect(dragging) {
        if (!dragging) {
            return@LaunchedEffect
        }
        // One exit condition, checked once: the pointer going null is the drag ending.
        while (isActive && drag.pointer != null) {
            withFrameNanos { }
            val delta = edgeScrollDelta(pointer = drag.pointer, viewport = viewport())
            if (delta != 0f) {
                scroll.scrollBy(value = delta)
            }
        }
    }
}

/**
 * What lighting up a variable actually revealed.
 *
 * The highlight alone shows *which* cards are involved; this line says what the relationship is, and in
 * particular names the readers that no earlier rule publishes to. That case is the board's one genuine
 * warning: the rule parses, validates, runs, and silently never fires, and no single-rule view can see
 * it. Saying it in words is the difference between a pretty highlight and a diagnosis.
 */
@Suppress("FunctionNaming")
@Composable
private fun FlowNote(flow: VariableFlow.Flow) {
    val summary = buildString {
        append("\$${flow.variable}: ")
        append(if (flow.producers.isEmpty()) "set by no rule" else "set by ${flow.producers.size}")
        append(", read by ${flow.readers.size + flow.orphanReaders.size}")
    }

    Column {
        Text(text = summary, style = WorkbenchType.small, color = AccentCyan)
        if (flow.orphanReaders.isNotEmpty()) {
            Text(
                text = "⚠ rule ${flow.orphanReaders.joinToString(separator = ", ")} " +
                    "read it before anything sets it — those rules can never fire",
                style = WorkbenchType.small,
                color = AccentRed,
            )
        }
    }
}

/**
 * How far to scroll for a pointer sitting near an edge of [viewport]: negative up, positive down, zero
 * when it is not near one — or when either input is missing, which is the same answer.
 */
private fun edgeScrollDelta(pointer: Offset?, viewport: Rect?): Float {
    if (pointer == null || viewport == null) {
        return 0f
    }
    return when {
        pointer.y < viewport.top + EDGE_BAND -> -SCROLL_STEP
        pointer.y > viewport.bottom - EDGE_BAND -> SCROLL_STEP
        else -> 0f
    }
}

/** How close to an edge the pointer must be, in pixels, before the canvas starts scrolling. */
private const val EDGE_BAND: Float = 48f

/** Pixels per frame while auto-scrolling — about 8 lines a second, fast enough to be useful. */
private const val SCROLL_STEP: Float = 12f
