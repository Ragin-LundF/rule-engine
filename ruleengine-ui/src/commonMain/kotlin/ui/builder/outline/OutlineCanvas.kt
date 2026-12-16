package ui.builder.outline

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Divider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import ruleengine.core.domain.dto.RuleBranch
import ui.BorderColor
import ui.PrimaryBlue
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.BuilderToRuleDsl
import ui.builder.OperatorOptions
import ui.builder.components.row.RowSlots
import ui.builder.keyed.ExpressionShapes
import ui.builder.model.BuilderOperand
import ui.builder.model.LiteralKind
import ui.builder.model.catalog.CatalogActionInfo
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.groupRows
import ui.builder.model.selection.SelectionStep
import ui.components.SecondaryButton
import ui.components.StatusBadge
import ui.components.TinyButton
import ui.components.accentRail
import ui.components.header.model.BadgeTone
import ui.theme.LocalWindowSize
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.LongExpressionDimens
import ui.theme.dimens.ResponsiveDimens

/**
 * The builder's reading layout: one rule as a continuous outline.
 *
 * What this replaces was a vertical stack of bordered cards — DESCRIPTION, WHEN, THEN, and one more for
 * each optional branch — inside a scroll view. A rule with all three branches was five cards, so WHEN
 * scrolled out of sight while its outcome was being edited and the three outcomes could never be
 * compared with each other.
 *
 * Here the whole rule reads top to bottom in one flow, at one line per row. Editing happens in the
 * Inspector, so nothing in this canvas expands and the row being worked on never moves.
 *
 * The generated text and the rule's problems are not here either: they belong to `EditorDock`, which
 * `CanvasDockScaffold` puts under *both* Builder canvases. This one only draws the rule.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun OutlineCanvas(
    state: BuilderEditorState,
    catalogActions: List<CatalogActionInfo>,
    selectedNodeId: String?,
    selectedStatementId: String?,
    selectedSteps: List<SelectionStep>?,
    onSelectNode: (String, List<SelectionStep>) -> Unit,
    onSelectStatement: (RuleBranch, String) -> Unit,
    onDslChange: (String) -> Unit,
    onMessage: (String) -> Unit,
    /** Renames the rule and sets its description; returns why it refused, or null when applied. */
    onRenameRule: (oldId: String, newId: String, description: String) -> String? = { _, _, _ -> null },
    /** Every rule id of the entry in run order: the heading's "NN of M" and the rename dialog's taken ids. */
    ruleIds: List<String> = emptyList(),
    /** The editor for whatever is selected; drawn directly under the selected row or statement. */
    inlineEditor: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
    /** Hoisted by the workbench so the location history can restore it. */
    scrollState: ScrollState = rememberScrollState(),
    /** The canvas padding, inside the scroll so it scrolls with the rule. */
    contentPadding: PaddingValues = PaddingValues(all = CanvasDimens.CANVAS_PADDING_COMPACT),
) {
    // Which rows are picked for grouping. Held here rather than in the selection: it is a transient
    // gesture, not a thing the Inspector describes, and it is cleared by every structural edit.
    val picked = remember(state) { mutableStateListOf<String>() }

    fun emit() {
        BuilderToRuleDsl.generate(state = state)?.let(onDslChange)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(weight = 1f)
                .verticalScroll(state = scrollState)
                .padding(paddingValues = contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // `.content { max-width: 1100px; margin: auto }`
            Column(modifier = Modifier.widthIn(max = CanvasDimens.CONTENT_MAX_WIDTH).fillMaxWidth()) {
                OutlineBody(
                    state = state,
                    catalogActions = catalogActions,
                    picked = picked,
                    selectedNodeId = selectedNodeId,
                    selectedStatementId = selectedStatementId,
                    selectedSteps = selectedSteps,
                    onSelectNode = onSelectNode,
                    onSelectStatement = onSelectStatement,
                    ruleIds = ruleIds,
                    onRename = { newId, newDescription -> onRenameRule(state.ruleId, newId, newDescription) },
                    onEdited = ::emit,
                    onMessage = onMessage,
                    inlineEditor = inlineEditor,
                )
            }
        }
    }
}

/**
 * The rule itself, top to bottom: heading with description, conditions, then each outcome block.
 *
 * Split from [OutlineCanvas] so that function is just the frame — the scrolling half, the dock, and
 * what the dock is told. This half is the part that changes when the DSL grows a clause.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun OutlineBody(
    state: BuilderEditorState,
    catalogActions: List<CatalogActionInfo>,
    picked: MutableList<String>,
    selectedNodeId: String?,
    selectedStatementId: String?,
    selectedSteps: List<SelectionStep>?,
    onSelectNode: (String, List<SelectionStep>) -> Unit,
    onSelectStatement: (RuleBranch, String) -> Unit,
    ruleIds: List<String>,
    onRename: (newId: String, newDescription: String) -> String?,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
    inlineEditor: @Composable () -> Unit,
) {
    RuleHeading(state = state, ruleIds = ruleIds, onRename = onRename)

    if (state.isLocked) {
        LockedRuleView(state = state)
        return
    }

    OutlineBox(
        state = state,
        catalogActions = catalogActions,
        picked = picked,
        selectedNodeId = selectedNodeId,
        selectedStatementId = selectedStatementId,
        selectedSteps = selectedSteps,
        onSelectNode = onSelectNode,
        onSelectStatement = onSelectStatement,
        onEdited = onEdited,
        onMessage = onMessage,
        inlineEditor = inlineEditor,
    )
}

/** C-12: one box; WHEN and each outcome (C-15) is a section, divided by a line. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun OutlineBox(
    state: BuilderEditorState,
    catalogActions: List<CatalogActionInfo>,
    picked: MutableList<String>,
    selectedNodeId: String?,
    selectedStatementId: String?,
    selectedSteps: List<SelectionStep>?,
    onSelectNode: (String, List<SelectionStep>) -> Unit,
    onSelectStatement: (RuleBranch, String) -> Unit,
    onEdited: () -> Unit,
    onMessage: (String) -> Unit,
    inlineEditor: @Composable () -> Unit,
) {
    val long = ExpressionShapes.hasKeyedSum(nodes = state.conditionNodes)
    RuleBox {
        OutlineSection(long = long, accent = PrimaryBlue) {
            WhenSection(
                state = state,
                picked = picked,
                selectedNodeId = selectedNodeId,
                selectedSteps = selectedSteps,
                onSelectNode = onSelectNode,
                onEdited = {
                    picked.clear()
                    onEdited()
                },
                onTogglePick = { id ->
                    if (id in picked) picked.remove(id) else picked.add(id)
                },
                onMessage = onMessage,
                inlineEditor = inlineEditor,
            )
        }
        RuleBranch.entries.forEach { branch ->
            SectionLine()
            OutlineSection(long = long, accent = branchAccent(branch = branch)) {
                BranchOutline(
                    state = state,
                    branch = branch,
                    catalogActions = catalogActions,
                    selectedStatementId = selectedStatementId,
                    onSelectStatement = onSelectStatement,
                    onEdited = onEdited,
                    onMessage = onMessage,
                    inlineEditor = inlineEditor,
                )
            }
        }
    }
}

/** C-12 `.box`: 10 dp corners and a 1 dp line around the rule's sections. */
@Suppress("FunctionNaming")
@Composable
internal fun RuleBox(content: @Composable ColumnScope.() -> Unit) {
    val boxShape = RoundedCornerShape(size = CanvasDimens.BOX_RADIUS)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape = boxShape)
            .border(width = ControlDimens.BORDER, color = BorderColor, shape = boxShape),
        content = content,
    )
}

/** `.section`: one part of the outline box; 10 dp all round at ≤ 1350 wide, 10 / 14 dp for a [long] expression. */
@Suppress("FunctionNaming")
@Composable
internal fun OutlineSection(
    long: Boolean = false,
    accent: Color? = null,
    content: @Composable () -> Unit,
) {
    val padding = when {
        long -> PaddingValues(
            horizontal = LongExpressionDimens.LONG_SECTION_PADDING_H,
            vertical = LongExpressionDimens.LONG_SECTION_PADDING_V,
        )

        ResponsiveDimens.isCompact(window = LocalWindowSize.current) ->
            PaddingValues(all = CanvasDimens.SECTION_PADDING_COMPACT)

        else -> PaddingValues(horizontal = CanvasDimens.SECTION_PADDING_H, vertical = CanvasDimens.SECTION_PADDING_V)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .accentRail(color = accent, shape = RectangleShape)
            .padding(paddingValues = padding),
    ) {
        content()
    }
}

/** `.section + .section { border-top: 1px }` */
@Suppress("FunctionNaming")
@Composable
private fun SectionLine() {
    Divider(color = BorderColor, thickness = ControlDimens.BORDER)
}

/** C-12 WHEN section: tag, title, count and the add links — or, while rows are picked, "Group N rows" — then rows. */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
internal fun WhenSection(
    state: BuilderEditorState,
    picked: MutableList<String>,
    selectedNodeId: String?,
    selectedSteps: List<SelectionStep>?,
    onSelectNode: (String, List<SelectionStep>) -> Unit,
    onEdited: () -> Unit,
    onTogglePick: (String) -> Unit,
    onMessage: (String) -> Unit,
    inlineEditor: (@Composable () -> Unit)?,
    /** The Board's grip and drop targets in place of the pick boxes; see [OutlineRows]. */
    slots: RowSlots? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.ROW_GAP),
    ) {
        StatusBadge(label = "WHEN", tone = BadgeTone.INFO)
        Text(text = "Conditions", style = WorkbenchType.h3, color = TextPrimary)
        Text(text = "${state.countLeafConditions()}", style = WorkbenchType.small, color = TextSecondary)
        Spacer(modifier = Modifier.weight(weight = 1f))
        if (picked.isEmpty()) {
            WhenAddLinks(state = state, onEdited = onEdited)
        } else {
            TinyButton(
                text = if (picked.size == 1) "Group 1 row" else "Group ${picked.size} rows",
                onClick = {
                    val refusal = state.groupRows(ids = picked.toSet())
                    if (refusal == null) onEdited() else onMessage(refusal)
                },
            )
            SecondaryButton(text = "Clear", flat = true, onClick = { picked.clear() })
        }
    }

    OutlineRows(
        nodes = state.conditionNodes,
        state = state,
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

    if (state.conditionNodes.isEmpty()) {
        Text(
            text = "No conditions yet. Add one with + Condition.",
            style = WorkbenchType.small,
            color = TextSecondary,
        )
    }
}

/** "+ Condition" and "+ Computed": the two ways to add to a `when` block. */
@Suppress("FunctionNaming")
@Composable
private fun WhenAddLinks(state: BuilderEditorState, onEdited: () -> Unit) {
    TinyButton(
        text = "+ Condition",
        onClick = {
            state.addCondition()
            onEdited()
        },
    )
    TinyButton(
        text = "+ Computed",
        onClick = {
            state.addComparison(
                left = BuilderOperand.Aggregate(function = "count", path = emptyList()),
                operator = OperatorOptions.COMPARISON_NUMERIC.first(),
                right = BuilderOperand.Literal(text = "0", kind = LiteralKind.NUMBER),
            )
            onEdited()
        },
    )
}
