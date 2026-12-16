package ui.diagrams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ruleengine.core.domain.dto.RuleBranch
import ruleengine.evaluator.trace.dto.NodeType
import ui.diagrams.model.tree.LogicKind
import ui.diagrams.model.tree.RouteModel
import ui.diagrams.model.tree.TreeLeafModel
import ui.diagrams.model.tree.TreeNodeModel
import ui.diagrams.render.DiagramChip
import ui.diagrams.render.DiagramNote
import ui.diagrams.render.DiagramPlaceholderContent
import ui.diagrams.render.DownLine
import ui.diagrams.render.Fork
import ui.diagrams.render.SkippedBox
import ui.diagrams.render.TreeFrame
import ui.diagrams.render.TreeHead
import ui.diagrams.render.ruleNumber
import ui.tester.model.RuleResult
import ui.tester.model.TraceNode
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.DiagramDimens
import ui.util.Plurals
import ui.workbench.rules.model.TableBranch
import ui.workbench.rules.model.TableOutcomeModel

/**
 * A run's decision trees, drawn with the layout of the rule-tree diagram (C-29): head with the run's status,
 * the conditions with their verdicts and the values that were found, and a route to each branch with the one
 * the run took marked.
 *
 * The results list already shows a flat row per condition, which answers *what held*. It cannot show
 * *where evaluation stopped*, because that is a property of the shape: `AndExpression` sorts its
 * children by [ruleengine.evaluator.compiled.EvaluationCost] and returns on the first false without
 * ever calling the trace collector for the rest.
 *
 * So a node that was not evaluated is **absent** here, not greyed — there is nothing recorded to grey.
 * A false `AND` is therefore annotated with where it stopped, which is the honest version of the
 * three-state colouring: it says evaluation ended here without claiming to know what the untaken
 * branch would have decided. For the same reason the drawn order of an `AND`'s children is evaluation
 * order, not source order.
 *
 * @param declared the branches each rule declares, one entry per result (see `declaredFor`). A rule without
 *   an entry shows only the branch the run took, because a result alone cannot say what else the rule declares.
 * @param onOpenRule opens the rule of a head in the editor.
 */
@Composable
internal fun TraceDiagram(
    results: List<RuleResult>,
    declared: List<List<TableOutcomeModel>?> = emptyList(),
    onOpenRule: ((String) -> Unit)? = null,
) {
    val shown = results.withIndex().filter { (_, result) -> result.traceTree != null || result.notEvaluated }

    if (shown.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(all = DiagramDimens.STAGE_PADDING),
            contentAlignment = Alignment.Center,
        ) {
            DiagramPlaceholderContent(
                headline = "No run to show",
                hint = "Run the rules against input JSON and the recorded decisions appear here",
            )
        }
        return
    }

    // Matches first: with a rule set of mutually exclusive pairs most rules legitimately do not fire,
    // and scrolling past ten misses to find the one that hit is the wrong default. The number stays the
    // rule's place in the run.
    val ordered = shown.sortedByDescending { (_, result) -> result.matched }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(space = DiagramDimens.TREE_GAP),
    ) {
        TraceSummary(results = shown.map { entry -> entry.value }.filter { result -> !result.notEvaluated })
        ordered.forEach { (index, result) ->
            TracedRule(
                result = result,
                number = index + 1,
                declared = declared.getOrNull(index = index),
                onOpenRule = onOpenRule,
            )
        }
    }
}

@Composable
private fun TraceSummary(results: List<RuleResult>) {
    val matched = results.count { result -> result.matched }
    val trueNodes = results.sumOf { result -> countLeaves(node = result.traceTree, wanted = true) }
    val falseNodes = results.sumOf { result -> countLeaves(node = result.traceTree, wanted = false) }

    Row(horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP)) {
        DiagramChip(text = "$matched matched", textColor = LabelValue, borderColor = BorderOr)
        DiagramChip(text = "${results.size - matched} no match", textColor = LabelNot, borderColor = BorderNot)
        DiagramChip(text = "$trueNodes condition${Plurals.suffix(count = trueNodes)} true")
        DiagramChip(text = "$falseNodes condition${Plurals.suffix(count = falseNodes)} false")
    }
}

@Composable
private fun TracedRule(
    result: RuleResult,
    number: Int,
    declared: List<TableOutcomeModel>?,
    onOpenRule: ((String) -> Unit)?,
) {
    TreeFrame { compact ->
        TreeHead(
            number = ruleNumber(number = number),
            ruleId = result.ruleId,
            description = null,
            status = result.status,
            onOpen = onOpenRule?.let { open -> { open(result.ruleId) } },
        )
        DownLine()
        if (result.notEvaluated) {
            SkippedBox()
            return@TreeFrame
        }
        val nodes = result.traceTree?.children.orEmpty().map { child -> traceNodeOf(node = child) }
        nodes.forEach { node -> ConditionTree(node = node, compact = compact, onOpenLeaf = null) }
        if (nodes.isEmpty()) {
            DiagramNote(text = "Nothing was evaluated for this rule.")
        }
        Fork(routes = routesOf(result = result, declared = declared), compact = compact)
    }
}

private fun routesOf(result: RuleResult, declared: List<TableOutcomeModel>?): List<RouteModel> {
    val taken = result.branch?.toTableBranch()
    if (declared == null) {
        val branch = taken ?: return emptyList()
        val lines = result.assignments + result.actions
        return listOf(RouteModel(outcome = TableOutcomeModel(branch = branch, lines = lines), taken = true))
    }
    return declared.map { outcome -> RouteModel(outcome = outcome, taken = outcome.branch == taken) }
}

private fun RuleBranch.toTableBranch(): TableBranch {
    return when (this) {
        RuleBranch.THEN -> TableBranch.THEN
        RuleBranch.ELSE -> TableBranch.ELSE
        RuleBranch.NOT_EXISTS -> TableBranch.NOT_EXISTS
    }
}

private fun traceNodeOf(node: TraceNode): TreeNodeModel {
    return when (node.type) {
        NodeType.CONDITION -> TreeNodeModel.Leaf(
            leaf = TreeLeafModel(left = node.label, verdict = node.verdict, actual = node.actual),
        )

        NodeType.AND -> logicOf(node = node, kind = LogicKind.AND)
        NodeType.OR -> logicOf(node = node, kind = LogicKind.OR)
        NodeType.NOT -> logicOf(node = node, kind = LogicKind.NOT)

        // A rule or evaluation node never appears below a rule's own root.
        NodeType.RULE, NodeType.EVALUATION -> logicOf(node = node, kind = LogicKind.AND)
    }
}

private fun logicOf(node: TraceNode, kind: LogicKind): TreeNodeModel {
    val note = when {
        node.children.isEmpty() -> "No recorded children"
        kind == LogicKind.AND && !node.result -> STOPPED_NOTE
        else -> null
    }
    return TreeNodeModel.Logic(
        kind = kind,
        negated = false,
        children = node.children.map { child -> traceNodeOf(node = child) },
        note = note,
    )
}

private const val STOPPED_NOTE = "Evaluation stopped here: the conditions after it were not evaluated, so they are " +
    "not recorded. Children are shown in evaluation order, which may differ from the source."

private fun countLeaves(node: TraceNode?, wanted: Boolean): Int {
    if (node == null) {
        return 0
    }
    if (node.type == NodeType.CONDITION) {
        return if (node.result == wanted) 1 else 0
    }
    return node.children.sumOf { child -> countLeaves(node = child, wanted = wanted) }
}
