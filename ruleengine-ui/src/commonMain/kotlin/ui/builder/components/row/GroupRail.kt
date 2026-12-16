package ui.builder.components.row

import androidx.compose.foundation.layout.padding
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import ui.PrimaryBlue
import ui.TextSecondary
import ui.builder.model.mutable.MutableConditionNode
import ui.components.ButtonLabel
import ui.components.WorkbenchButton
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.theme.BrandColors
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens

/**
 * C-14: the group's bracket, drawn behind it so it is exactly as tall as what it brackets.
 *
 * A laid-out rail needs `IntrinsicSize.Min`, and an intrinsic pass over a group that holds an open editor
 * measures controls that cannot answer an intrinsic query.
 */
internal fun Modifier.groupRail(colour: Color = BrandColors.GROUP_RAIL): Modifier {
    return padding(
        start = CanvasDimens.GROUP_MARGIN_START,
        top = CanvasDimens.GROUP_MARGIN_V,
        bottom = CanvasDimens.GROUP_MARGIN_V,
    )
        .drawBehind {
            drawRect(color = colour, size = Size(width = CanvasDimens.GROUP_RAIL.toPx(), height = size.height))
        }
        .padding(start = CanvasDimens.GROUP_RAIL + CanvasDimens.GROUP_PADDING_START)
}

/**
 * What the group's header says it means: "Any of these" only when every join is OR, "All of these" when
 * every join is AND, and the joins themselves when they mix. A mixed group names its rows and brackets each
 * AND run, as the parser reads it: `2.1 OR (2.2 AND 2.3)`.
 */
internal fun groupMeaning(group: MutableConditionNode.Group, number: String): String {
    val joins = group.nodes.drop(n = 1).map { node -> node.joinToPrevious.ifBlank { "and" } }
    val meaning = when {
        joins.isNotEmpty() && joins.all { join -> join == "or" } -> "Any of these"
        joins.all { join -> join == "and" } -> "All of these"
        else -> mixedJoins(joins = joins, number = number)
    }
    return if (group.negated) "NOT · $meaning" else meaning
}

/** [number] is the group's own; blank numbers the rows from 1, for a list that is not a group. */
private fun mixedJoins(joins: List<String>, number: String): String {
    val prefix = if (number.isEmpty()) "" else "$number."
    val andRuns = mutableListOf(mutableListOf("${prefix}1"))
    joins.forEachIndexed { index, join ->
        val row = "$prefix${index + 2}"
        if (join == "or") andRuns.add(mutableListOf(row)) else andRuns.last().add(row)
    }
    return andRuns.joinToString(separator = " OR ") { run ->
        if (run.size == 1) run.single() else run.joinToString(separator = " AND ", prefix = "(", postfix = ")")
    }
}

/** The header's link (meaning + chevron) and its `small` "Group N". */
@Suppress("FunctionNaming")
@Composable
internal fun GroupRailLabel(
    group: MutableConditionNode.Group,
    number: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    WorkbenchButton(
        onClick = onClick,
        modifier = Modifier.semantics { this.selected = selected },
        restColor = PrimaryBlue,
        bordered = false,
        on = selected,
        paddingH = ControlDimens.LINK_PADDING_H,
        paddingV = ControlDimens.LINK_PADDING_V,
    ) { color ->
        ButtonLabel(text = groupMeaning(group = group, number = number), color = color)
        WorkbenchIcon(icon = WorkbenchIcons.Down, contentDescription = null, tint = color)
    }
    Text(text = "Group $number", style = WorkbenchType.small, color = TextSecondary, softWrap = false)
}

/** Sets every join inside [group] to [join] at once ("all AND" / "all OR"). */
internal fun setAllJoins(group: MutableConditionNode.Group, join: String, onEdited: () -> Unit) {
    group.nodes.drop(n = 1).forEach { child -> child.joinToPrevious = join }
    onEdited()
}
