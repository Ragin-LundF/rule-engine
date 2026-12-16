package ui.diagrams.render

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import ruleengine.dsl.ast.rule.RuleAst
import ui.AccentOrange
import ui.TextSecondary
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.BuilderRule
import ui.components.text.SeparatorWrappedText
import ui.diagrams.ConditionTree
import ui.diagrams.model.tree.RouteModel
import ui.diagrams.model.tree.conditionTreeOf
import ui.findRuleBlockRange
import ui.theme.WorkbenchType
import ui.theme.dimens.DiagramDimens
import ui.workbench.model.history.RowAnchor
import ui.workbench.rules.outcomes

/**
 * One rule as a tree: head, the condition tree and a route to each declared branch (C-29).
 *
 * The scrolling canvas, the capture layer for PNG export and the choice of which diagram to draw all
 * live in `ui.workbench.diagram.DiagramModeHost`, which is shared by every view.
 *
 * @param number the rule's place in the list, shown as "Rule NN".
 * @param chosen whether the editor has this rule selected.
 * @param ruleText the text [rule] was parsed from; a code-only rule shows its block of it.
 * @param onOpenCondition opens the editor of the leaf at the given anchor in the rule with the given id; null
 *   leaves the tree read-only.
 */
@Composable
internal fun SingleRuleDiagram(
    rule: RuleAst,
    number: Int,
    chosen: Boolean,
    onOpenCondition: ((ruleId: String, anchor: RowAnchor) -> Unit)? = null,
    ruleText: String = "",
) {
    val mapped = remember(rule) { RuleAstToBuilderMapper.map(rule = rule) }
    val built = mapped as? BuilderRule.Supported
    TreeFrame { compact ->
        TreeHead(
            number = ruleNumber(number = number),
            ruleId = rule.id,
            description = rule.description,
            chosen = chosen,
        )
        DownLine()
        if (built != null) {
            val tree = remember(built) { conditionTreeOf(nodes = built.conditionNodes) }
            ConditionTree(
                node = tree,
                compact = compact,
                onOpenLeaf = onOpenCondition?.let { open -> { anchor -> open(rule.id, anchor) } },
            )
            Fork(routes = built.outcomes().map { outcome -> RouteModel(outcome = outcome) }, compact = compact)
        }
        if (mapped is BuilderRule.Unsupported) {
            CodeOnlyBody(rule = mapped, ruleText = ruleText)
        }
    }
}

/** What the Builder cannot draw is still shown: why, and the rule's own text, as the table does. */
@Composable
internal fun CodeOnlyBody(rule: BuilderRule.Unsupported, ruleText: String) {
    Text(text = "⚠ ${rule.reason}", style = WorkbenchType.input, color = AccentOrange)
    sourceOf(ruleText = ruleText, ruleId = rule.id)?.let { source ->
        SeparatorWrappedText(text = source, style = WorkbenchType.mono, color = TextSecondary)
    }
}

private fun sourceOf(ruleText: String, ruleId: String): String? {
    return findRuleBlockRange(fullText = ruleText, ruleId = ruleId)?.let { range ->
        ruleText.substring(range.first, range.last + 1)
    }
}

/** The compact layout is chosen by the tree's own width, as the CSS container query does, not the window's. */
@Composable
internal fun TreeFrame(content: @Composable (compact: Boolean) -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val compact = isCompactTree(width = maxWidth)
        Column(modifier = Modifier.fillMaxWidth()) {
            content(compact)
        }
    }
}

/** C-29: under [DiagramDimens.COMPACT_TREE_MAX_WIDTH]; a tree exactly that wide keeps the wide layout. */
internal fun isCompactTree(width: Dp): Boolean {
    return width < DiagramDimens.COMPACT_TREE_MAX_WIDTH
}

/** "Rule 07": the number is padded to two digits. */
internal fun ruleNumber(number: Int): String {
    return number.toString().padStart(length = 2, padChar = '0')
}
