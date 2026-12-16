package ui.diagrams.render

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import ui.AccentGreen
import ui.AccentOrange
import ui.TextPrimary
import ui.TextSecondary
import ui.components.Cap
import ui.components.StatusBadge
import ui.components.header.model.BadgeTone
import ui.components.text.SeparatorWrappedText
import ui.diagrams.BorderAnd
import ui.diagrams.BorderCondition
import ui.diagrams.BorderNot
import ui.diagrams.BorderOr
import ui.diagrams.BorderRule
import ui.diagrams.LabelActions
import ui.diagrams.LabelAnd
import ui.diagrams.LabelField
import ui.diagrams.LabelNot
import ui.diagrams.LabelOp
import ui.diagrams.LabelOr
import ui.diagrams.LabelRule
import ui.diagrams.LineColor
import ui.diagrams.NodeBgAnd
import ui.diagrams.NodeBgCondition
import ui.diagrams.NodeBgNot
import ui.diagrams.NodeBgOr
import ui.diagrams.NodeBgRule
import ui.diagrams.OperatorBg
import ui.diagrams.model.tree.LogicKind
import ui.diagrams.model.tree.RouteModel
import ui.diagrams.model.tree.TreeLeafModel
import ui.diagrams.model.tree.TreeNodeModel
import ui.tester.label
import ui.tester.model.RuleMatchStatus
import ui.tester.model.label
import ui.tester.model.tone
import ui.tester.tone
import ui.tester.wasNote
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.DiagramDimens
import ui.workbench.rules.model.TableBranch

/**
 * C-29 head: cap "Rule NN" with the run's status tag in a trace, the id, the description. [chosen] is the rule
 * selected in the editor: a blue border and a bar on its start side, so it stands out among the trees.
 */
@Composable
internal fun TreeHead(
    number: String,
    ruleId: String,
    description: String?,
    status: RuleMatchStatus? = null,
    chosen: Boolean = false,
    onOpen: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(size = DiagramDimens.TREE_HEAD_RADIUS)
    val state = if (chosen) ", selected" else ""
    val accessibleName = if (onOpen != null) "Open rule $ruleId$state" else "Rule $number $ruleId$state"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape = shape)
            .background(color = NodeBgRule)
            .drawBehind {
                if (chosen) {
                    val bar = Size(width = DiagramDimens.TREE_CHOSEN_BAR.toPx(), height = size.height)
                    drawRect(color = LabelRule, size = bar)
                }
            }
            .diagramLink(shape = shape, description = accessibleName, onClick = onOpen)
            .border(
                width = ControlDimens.BORDER,
                color = if (chosen) LabelRule else BorderRule,
                shape = shape,
            )
            .padding(horizontal = DiagramDimens.TREE_HEAD_PADDING_H, vertical = DiagramDimens.TREE_HEAD_PADDING_V),
        verticalArrangement = Arrangement.spacedBy(space = DiagramDimens.TREE_HEAD_GAP),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Cap(text = "Rule $number")
            status?.let { StatusBadge(label = it.label(), tone = it.tone()) }
        }
        Text(text = ruleId, style = WorkbenchType.treeTitle, color = LabelRule)
        if (!description.isNullOrBlank()) {
            Text(text = description, style = WorkbenchType.small, color = TextSecondary)
        }
    }
}

/** The box a trace shows in place of the tree of a rule that was never reached. */
@Composable
internal fun SkippedBox() {
    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    Text(
        text = "Skipped after stop",
        style = WorkbenchType.small,
        color = TextSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape = shape)
            .background(color = NodeBgCondition)
            .border(width = ControlDimens.BORDER, color = BorderCondition, shape = shape)
            .padding(all = ControlDimens.PAD),
    )
}

/** `.logicBox`: titled "[NOT · ]AND|OR" with a rule line, around its [content]. */
@Composable
internal fun LogicBox(node: TreeNodeModel.Logic, compact: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(size = DiagramDimens.LOGIC_BOX_RADIUS)
    val colour = logicColour(kind = node.kind)
    val padding = if (compact) {
        Modifier.padding(all = DiagramDimens.COMPACT_LOGIC_BOX_PADDING)
    } else {
        Modifier.padding(
            start = DiagramDimens.LOGIC_BOX_PADDING_H,
            end = DiagramDimens.LOGIC_BOX_PADDING_H,
            top = DiagramDimens.LOGIC_BOX_PADDING_TOP,
            bottom = DiagramDimens.LOGIC_BOX_PADDING_BOTTOM,
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = logicDescription(node = node) }
            .clip(shape = shape)
            .background(color = logicBackground(kind = node.kind))
            .border(width = ControlDimens.BORDER, color = logicBorder(kind = node.kind), shape = shape)
            .then(other = padding),
        verticalArrangement = Arrangement.spacedBy(space = DiagramDimens.LOGIC_BOX_GAP),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(space = DiagramDimens.LOGIC_TITLE_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val title = if (node.negated) "NOT · ${node.kind.name}" else node.kind.name
            Text(text = title, style = WorkbenchType.logicTitle, color = colour)
            Box(
                modifier = Modifier
                    .weight(weight = 1f)
                    .height(height = ControlDimens.BORDER)
                    .background(color = colour.copy(alpha = DiagramDimens.LOGIC_TITLE_RULE_ALPHA)),
            )
        }
        content()
        node.note?.let { note -> Text(text = note, style = WorkbenchType.small, color = TextSecondary) }
    }
}

/**
 * `.leaf`: left operand, operator chip, right operand, then the NOT tag and meta line of a long expression and, in
 * a trace, the verdict tag with "was x". With [onOpen] the whole leaf is a button that opens its editor.
 */
@Composable
internal fun TreeLeaf(leaf: TreeLeafModel, compact: Boolean, onOpen: (() -> Unit)?) {
    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    val gap = if (compact) DiagramDimens.COMPACT_LEAF_GAP else DiagramDimens.LEAF_GAP
    val padding = if (compact) {
        Modifier.padding(all = DiagramDimens.COMPACT_LEAF_PADDING)
    } else {
        Modifier.padding(horizontal = DiagramDimens.LEAF_PADDING_H, vertical = DiagramDimens.LEAF_PADDING_V)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = DiagramDimens.LEAF_MIN_HEIGHT)
            .clip(shape = shape)
            .background(color = NodeBgCondition)
            .diagramLink(
                shape = shape,
                description = leafDescription(leaf = leaf, editable = onOpen != null),
                onClick = onOpen,
            )
            .border(width = ControlDimens.BORDER, color = BorderCondition, shape = shape)
            .then(other = padding),
        verticalArrangement = Arrangement.spacedBy(space = DiagramDimens.TREE_META_MARGIN_TOP),
    ) {
        LeafOperands(leaf = leaf, gap = gap)
        LeafTags(leaf = leaf)
    }
}

@Composable
private fun LeafOperands(leaf: TreeLeafModel, gap: Dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(space = gap), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(weight = 1f)) {
            SeparatorWrappedText(text = leaf.left, style = WorkbenchType.leaf, color = LabelField)
            leaf.meta?.let { meta -> Text(text = meta, style = WorkbenchType.treeMeta, color = TextSecondary) }
        }
        if (leaf.operator.isNotBlank()) {
            Text(
                text = leaf.operator,
                style = WorkbenchType.leafOperator,
                color = LabelOp,
                modifier = Modifier
                    .background(color = OperatorBg, shape = RoundedCornerShape(size = DiagramDimens.OPERATOR_RADIUS))
                    .padding(
                        horizontal = DiagramDimens.OPERATOR_PADDING_H,
                        vertical = DiagramDimens.OPERATOR_PADDING_V,
                    ),
            )
        }
        if (leaf.right.isNotBlank()) {
            SeparatorWrappedText(
                text = leaf.right,
                style = WorkbenchType.leaf,
                color = TextPrimary,
                modifier = Modifier.weight(weight = 1f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LeafTags(leaf: TreeLeafModel) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
        verticalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (leaf.negated) {
            StatusBadge(label = "NOT", tone = BadgeTone.WARNING)
        }
        leaf.verdict?.let { verdict ->
            StatusBadge(label = verdict.label(), tone = verdict.tone())
            wasNote(verdict = verdict, actual = leaf.actual)
                ?.let { note -> Text(text = note, style = WorkbenchType.small, color = TextSecondary) }
        }
    }
}

/** `.branchNode`: a declared branch with its statements, a tone on its top border. */
@Composable
internal fun BranchNode(route: RouteModel) {
    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    val outcome = route.outcome
    val tone = branchColour(branch = outcome.branch)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape = shape)
            .background(color = NodeBgCondition)
            .drawBehind {
                drawRect(
                    color = tone,
                    topLeft = Offset.Zero,
                    size = Size(width = size.width, height = DiagramDimens.BRANCH_TOP_BORDER.toPx()),
                )
            }
            .border(width = ControlDimens.BORDER, color = BorderCondition, shape = shape)
            .padding(horizontal = DiagramDimens.BRANCH_PADDING_H, vertical = DiagramDimens.BRANCH_PADDING_V)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(space = DiagramDimens.BRANCH_GAP),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusBadge(label = outcome.branch.label.uppercase(), tone = outcome.branch.tone)
            Text(text = outcome.branch.meaning(), style = WorkbenchType.small, color = TextSecondary)
            when (route.taken) {
                true -> StatusBadge(label = "Taken", tone = BadgeTone.SUCCESS)
                false -> StatusBadge(label = "Not taken", tone = BadgeTone.NEUTRAL)
                null -> Unit
            }
        }
        outcome.lines.forEach { line ->
            SeparatorWrappedText(text = line, style = WorkbenchType.mono, color = LabelActions)
        }
    }
}

private fun TableBranch.meaning(): String {
    return when (this) {
        TableBranch.THEN -> "When true"
        TableBranch.ELSE -> "When false"
        TableBranch.NOT_EXISTS -> "When data is missing"
    }
}

private fun branchColour(branch: TableBranch): Color {
    return when (branch) {
        TableBranch.THEN -> AccentGreen
        TableBranch.ELSE -> LineColor
        TableBranch.NOT_EXISTS -> AccentOrange
    }
}

private fun leafDescription(leaf: TreeLeafModel, editable: Boolean): String {
    val verdict = leaf.verdict?.let { ", ${it.label()}" }.orEmpty()
    val was = leaf.verdict?.let { wasNote(verdict = it, actual = leaf.actual) }?.let { ", $it" }.orEmpty()
    val not = if (leaf.negated) "not " else ""
    val action = if (editable) "Edit condition " else "Condition "
    return "$action$not${leaf.text}$verdict$was"
}

private fun logicDescription(node: TreeNodeModel.Logic): String {
    return if (node.negated) "NOT ${node.kind.name} group" else "${node.kind.name} group"
}

private fun logicColour(kind: LogicKind): Color {
    return when (kind) {
        LogicKind.AND -> LabelAnd
        LogicKind.OR -> LabelOr
        LogicKind.NOT -> LabelNot
    }
}

private fun logicBackground(kind: LogicKind): Color {
    return when (kind) {
        LogicKind.AND -> NodeBgAnd
        LogicKind.OR -> NodeBgOr
        LogicKind.NOT -> NodeBgNot
    }
}

private fun logicBorder(kind: LogicKind): Color {
    return when (kind) {
        LogicKind.AND -> BorderAnd
        LogicKind.OR -> BorderOr
        LogicKind.NOT -> BorderNot
    }
}
