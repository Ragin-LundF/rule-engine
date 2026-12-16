package ui.diagrams

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import ruleengine.core.domain.dto.RuleBranch
import ruleengine.dsl.ast.ValueExpressionRenderer
import ruleengine.dsl.ast.rule.ActionAst
import ruleengine.dsl.ast.rule.RuleAst
import ui.diagrams.model.OutcomeSource
import ui.diagrams.model.flow.FlowEdgeModel
import ui.diagrams.model.flow.FlowModel
import ui.diagrams.model.flow.FlowNodeKind
import ui.diagrams.render.DiagramConditionLine
import ui.diagrams.render.DiagramIdentifier
import ui.diagrams.render.DiagramNote
import ui.diagrams.render.DiagramPlaceholderContent
import ui.diagrams.render.flow.FlowBounds
import ui.diagrams.render.flow.FlowColumn
import ui.diagrams.render.flow.FlowNetwork
import ui.diagrams.render.flow.FlowNodeCard
import ui.diagrams.render.flow.FlowNodeText
import ui.diagrams.render.flow.FlowPaths
import ui.diagrams.render.flow.FlowSelection
import ui.diagrams.render.flow.MapIntro
import ui.diagrams.render.flow.flowNode
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.PanelDimens

/**
 * Rules grouped by what they produce instead of by the file they live in: every rule on the left, every
 * value it can decide on the right, a curve for each pair.
 *
 * Each outcome node keys on the *whole* first argument. `assessment:transit:green` and
 * `assessment:transit:red` are therefore separate nodes, and those rules never compete for the same
 * value however much a shared prefix suggests they do.
 *
 * That distinction is worth the extra layer, because the question the view answers is "which rules can
 * decide the same thing". A node reached by several rules is where a record can pick up the same output
 * twice, or where two rules disagree about one decision; a node reached by one rule cannot. Reading it
 * off the file layout is impossible, which is why this view exists.
 *
 * **Every branch counts.** An `else` or `not_exists` outcome is as real as a `then` one — the rule
 * produces it, just under a different verdict — so leaving them out made the central claim wrong: a
 * node could say "1 rule decides this" while another rule's `else` decided it too. Each origin is tagged
 * with its branch.
 *
 * A rule appearing twice at one node through two of its own branches is **not** competition: exactly
 * one branch of a rule ever runs. So the counts here are over distinct rules, not over entries — and a
 * rule id that two files both declare is one rule, counted once.
 */
@Composable
internal fun OutcomeMapDiagram(
    rules: List<RuleAst>,
    chosenRuleId: String? = null,
    onOpenRule: ((ruleId: String) -> Unit)? = null,
) {
    val map = remember(rules) { outcomeMapOf(rules = rules) }
    var selected by remember(map) { mutableStateOf<String?>(value = null) }

    if (map.buckets.isEmpty() && map.ungrouped.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(all = PanelDimens.SPACE_48),
            contentAlignment = Alignment.Center,
        ) {
            DiagramPlaceholderContent(
                headline = "No outcomes to group",
                hint = "Rules need at least one action with a literal first argument",
            )
        }
        return
    }

    val lit = selected?.let { id -> FlowPaths.connected(edges = map.edges, startIds = setOf(id)) }
    val selection = FlowSelection(
        selected = selected,
        lit = lit,
        onSelect = { id -> selected = if (selected == id) null else id },
    )
    val visibleRules = map.grouped.filter { rule -> lit == null || FlowModel.ruleId(id = rule.id) in lit }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(space = PanelDimens.SPACE_20),
    ) {
        if (map.buckets.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(space = PanelDimens.SPACE_10)) {
                MapIntro(
                    selectedLabel = selected?.substringAfter(delimiter = ':'),
                    onClear = { selected = null },
                    openRuleId = visibleRules.singleOrNull()?.id,
                    onOpenRule = onOpenRule,
                )
                FlowNetwork(edges = map.edges, lit = lit, columnCount = 2) { bounds ->
                    FlowColumn(title = "RULE", count = map.grouped.size, modifier = Modifier.weight(weight = 1f)) {
                        RuleNodes(map = map, chosenRuleId = chosenRuleId, bounds = bounds, selection = selection)
                    }
                    FlowColumn(
                        title = "OUTCOMES BY VALUE",
                        count = map.buckets.size,
                        modifier = Modifier.weight(weight = 1f),
                    ) {
                        BucketNodes(map = map, bounds = bounds, selection = selection)
                    }
                }
            }
        }
        if (map.ungrouped.isNotEmpty()) {
            UngroupedSection(rules = map.ungrouped)
        }
    }
}

/** What the map draws, computed once per rule set. */
internal class OutcomeMap(
    val all: List<RuleAst>,
    val grouped: List<RuleAst>,
    val ungrouped: List<RuleAst>,
    val buckets: Map<String, List<OutcomeSource>>,
) {
    val edges: List<FlowEdgeModel> = buckets.flatMap { (key, sources) ->
        sources.distinctBy { source -> source.rule.id }.map { source ->
            FlowEdgeModel(from = FlowModel.ruleId(id = source.rule.id), to = FlowModel.familyId(family = key))
        }
    }
}

internal fun outcomeMapOf(rules: List<RuleAst>): OutcomeMap {
    val distinct = rules.distinctBy { rule -> rule.id }
    val buckets = groupByFamily(rules = distinct).values.flatMap { family -> family.entries }
        .associate { (key, sources) -> key to sources }
    val (grouped, ungrouped) = distinct.partition { rule ->
        outcomeSourcesOf(rule = rule).any { source -> source.hasKey() }
    }
    return OutcomeMap(all = distinct, grouped = grouped, ungrouped = ungrouped, buckets = buckets)
}

@Composable
private fun RuleNodes(map: OutcomeMap, chosenRuleId: String?, bounds: FlowBounds, selection: FlowSelection) {
    map.grouped.forEach { rule ->
        val id = FlowModel.ruleId(id = rule.id)
        FlowNodeCard(
            title = rule.id,
            titleColor = LabelRule,
            description = selection.describe(base = "Rule ${rule.id}", id = id),
            kind = if (rule.id == chosenRuleId) FlowNodeKind.CURRENT_RULE else FlowNodeKind.PLAIN,
            selected = selection.isSelected(id = id),
            dimmed = selection.isDimmed(id = id),
            onClick = { selection.onSelect(id) },
            modifier = Modifier.flowNode(bounds = bounds, id = id),
            text = FlowNodeText(
                eyebrow = "Rule ${ruleNumber(map = map, ruleId = rule.id)}",
                notes = listOfNotNull(rule.description?.takeIf { it.isNotBlank() }?.let { it to TextDesc }),
            ),
        )
    }
}

@Composable
private fun BucketNodes(map: OutcomeMap, bounds: FlowBounds, selection: FlowSelection) {
    map.buckets.forEach { (key, sources) ->
        val id = FlowModel.familyId(family = key)
        val ruleCount = sources.distinctRuleCount()
        val competing = ruleCount > 1
        // Every matching rule fires, so a record can pick this value up more than once.
        val verdict = if (competing) "$ruleCount rules can decide this" else "1 rule decides this"
        FlowNodeCard(
            title = key,
            titleColor = LabelActionName,
            description = selection.describe(base = "Outcome $key, $verdict", id = id),
            kind = FlowNodeKind.PLAIN,
            selected = selection.isSelected(id = id),
            dimmed = selection.isDimmed(id = id),
            onClick = { selection.onSelect(id) },
            modifier = Modifier.flowNode(bounds = bounds, id = id),
            text = FlowNodeText(
                notes = listOf(verdict to if (competing) LabelOp else TextDesc),
                tags = sources.map { source ->
                    val number = ruleNumber(map = map, ruleId = source.rule.id)
                    "$number · ${branchName(branch = source.branch)}"
                }.distinct(),
            ),
        )
    }
}

/**
 * Rules whose output cannot be read off the rule text — an extracted or variable argument is only known
 * at evaluation time. They belong in the view rather than being dropped: a reader comparing the buckets
 * against the rule set would otherwise find rules missing with no explanation.
 */
@Composable
private fun UngroupedSection(rules: List<RuleAst>) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(space = PanelDimens.SPACE_8),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(space = PanelDimens.SPACE_10),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DiagramIdentifier(text = "not groupable", color = TextDesc, fontSize = 13, weight = FontWeight.SemiBold)
            DiagramNote(text = "output only known at evaluation time — cannot be grouped")
        }
        rules.forEach { rule ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape = RoundedCornerShape(size = PanelDimens.RADIUS_6))
                    .background(color = NodeBgCondition)
                    .border(
                        width = ControlDimens.BORDER,
                        color = BorderCondition,
                        shape = RoundedCornerShape(size = PanelDimens.RADIUS_6),
                    )
                    .padding(all = PanelDimens.SPACE_10),
                verticalArrangement = Arrangement.spacedBy(space = PanelDimens.SPACE_2),
            ) {
                DiagramIdentifier(text = rule.id, color = LabelRule)
                DiagramConditionLine(text = ValueExpressionRenderer.renderExpression(expr = rule.condition))
            }
        }
    }
}

/** The rule's place in the whole entry, as the other diagram views number it, not among the grouped ones. */
private fun ruleNumber(map: OutcomeMap, ruleId: String): String {
    val position = map.all.indexOfFirst { rule -> rule.id == ruleId } + 1
    return position.toString().padStart(length = 2, padChar = '0')
}

private fun branchName(branch: RuleBranch): String {
    return when (branch) {
        RuleBranch.THEN -> "then"
        RuleBranch.ELSE -> "else"
        RuleBranch.NOT_EXISTS -> "not_exists"
    }
}

/**
 * Family to bucket to the rule-and-branch pairs that produce it, keeping insertion order so the view
 * follows declaration order rather than an alphabetical shuffle.
 *
 * A rule with several actions appears under each of them, because it can decide each of those outputs —
 * and the same holds across its branches, in branch order, so `then` entries read before the `else` and
 * `not_exists` ones they alternate with.
 *
 * `internal` rather than private so a test can assert on the grouping itself. What this function claims
 * — "these N rules can decide this value" — is the whole content of the view, and a test that rebuilds
 * the grouping by hand cannot catch it going wrong.
 */
internal fun groupByFamily(rules: List<RuleAst>): Map<String, Map<String, List<OutcomeSource>>> {
    val families = linkedMapOf<String, LinkedHashMap<String, MutableList<OutcomeSource>>>()
    rules.forEach { rule ->
        outcomeSourcesOf(rule = rule).forEach { source ->
            source.actions().forEach { action ->
                val key = OutcomeKey.staticOutputKey(action = action) ?: return@forEach
                val family = OutcomeKey.displayFamily(action = action) ?: return@forEach
                families.getOrPut(family) { linkedMapOf() }.getOrPut(key) { mutableListOf() } += source
            }
        }
    }
    return families
}

/**
 * Every branch of [rule] that declares actions, in the order the DSL writes them.
 *
 * A branch with no actions contributes nothing and is skipped, so a rule with only a `then` block yields
 * exactly what it did before this view learned about the others.
 */
internal fun outcomeSourcesOf(rule: RuleAst): List<OutcomeSource> {
    return RuleBranch.entries
        .map { branch -> OutcomeSource(rule = rule, branch = branch) }
        .filter { source -> source.actions().isNotEmpty() }
}

internal fun OutcomeSource.actions(): List<ActionAst> {
    return when (branch) {
        RuleBranch.THEN -> rule.actions
        RuleBranch.ELSE -> rule.elseActions
        RuleBranch.NOT_EXISTS -> rule.notExistsActions
    }
}

internal fun OutcomeSource.hasKey(): Boolean {
    return actions().any { action -> OutcomeKey.staticOutputKey(action = action) != null }
}

/** Distinct rules, not entries: two branches of one rule are alternatives, not competitors. */
internal fun List<OutcomeSource>.distinctRuleCount(): Int {
    return distinctBy { source -> source.rule.id }.size
}
