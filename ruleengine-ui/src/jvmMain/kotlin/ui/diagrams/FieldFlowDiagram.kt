package ui.diagrams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ruleengine.core.analysis.FieldUsage
import ruleengine.core.domain.dto.field.FieldSchema
import ruleengine.dsl.ast.rule.RuleAst
import ui.diagrams.model.flow.FieldNode
import ui.diagrams.model.flow.FlowEdgeModel
import ui.diagrams.model.flow.FlowModel
import ui.diagrams.model.flow.FlowNodeKind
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
import ui.theme.dimens.PanelDimens
import ui.util.Plurals

/**
 * What a rule depends on and what it produces, in three columns: schema field, rule, outcome family.
 *
 * The engine keeps no dependency index, so the edges are derived by walking the AST — see
 * [FieldUsage], which resolves aliases and the paths written inside a collection filter the way the
 * compiler does. The curves between the columns are drawn on a canvas behind the nodes, from where the
 * nodes ended up after their text wrapped.
 *
 * Two questions this answers that no other view can. *What breaks if I change this field* — select a
 * field and only the paths through it stay drawn. And *what is this schema declaring for nobody* — a
 * leaf no rule reads is drawn dashed, which is invisible everywhere else because every other view
 * starts from the rules.
 *
 * In a large schema, fields that the very same rules read are drawn as one node until something is
 * selected; readers that differ keep their fields apart, because merging them would hide who reads what.
 */
@Composable
internal fun FieldFlowDiagram(
    rules: List<RuleAst>,
    schema: FieldSchema?,
    scope: String? = null,
    entryWide: Boolean = true,
    chosenRuleId: String? = null,
    onOpenRule: ((ruleId: String) -> Unit)? = null,
) {
    val model = remember(rules, schema, scope) { buildFlowModel(rules = rules, schema = schema, scope = scope) }
    var selected by remember(model) { mutableStateOf<String?>(value = null) }

    if (model.rules.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().padding(all = EMPTY_PADDING), contentAlignment = Alignment.Center) {
            DiagramPlaceholderContent(
                headline = "No rules to trace to fields",
                hint = "Open a rule file, or pick \"All files\" to see the whole entry",
            )
        }
        return
    }

    val clusters = remember(model) { clustersOf(model = model) }
    val lit = selected?.let { id ->
        FlowPaths.connected(edges = model.edges, startIds = clusters[id]?.map(FlowModel::fieldId)?.toSet() ?: setOf(id))
    }
    val clustered = selected == null && clusters.isNotEmpty() && model.fields.size > CLUSTER_FIELD_THRESHOLD
    val selection = FlowSelection(
        selected = selected,
        alsoSelected = openedClusterFields(selected = selected, clusters = clusters),
        lit = lit,
        onSelect = { id -> selected = if (selected == id) null else id },
    )
    val visibleRules = model.rules.filter { rule -> lit == null || FlowModel.ruleId(id = rule.id) in lit }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(space = ROW_GAP)) {
        MapIntro(
            selectedLabel = selected?.let { id -> labelOf(id = id, clusters = clusters) },
            onClear = { selected = null },
            openRuleId = visibleRules.singleOrNull()?.id,
            onOpenRule = onOpenRule,
        )
        if (!entryWide) {
            DiagramNote(
                text = """Scoped to the open file. A field marked "not read here" may still be read """ +
                    """by another file in this entry — pick "All files" in the ☰ menu to find dead fields.""",
                color = LabelOp,
            )
        }
        FlowNetwork(
            edges = if (clustered) clusteredEdges(model = model, clusters = clusters) else model.edges,
            lit = lit,
            columnCount = 3,
        ) { bounds ->
            FlowColumn(title = "SCHEMA FIELD", count = model.fields.size, modifier = Modifier.weight(weight = 1f)) {
                val shownClusters = if (clustered) clusters else emptyMap()
                FieldNodes(
                    model = model, clusters = shownClusters, entryWide = entryWide,
                    bounds = bounds, selection = selection,
                )
            }
            FlowColumn(title = "RULE", count = model.rules.size, modifier = Modifier.weight(weight = 1f)) {
                RuleNodes(model = model, chosenRuleId = chosenRuleId, bounds = bounds, selection = selection)
            }
            FlowColumn(title = "OUTCOME", count = model.families.size, modifier = Modifier.weight(weight = 1f)) {
                OutcomeNodes(model = model, bounds = bounds, selection = selection)
            }
        }
    }
}

@Composable
private fun FieldNodes(
    model: FlowModel,
    clusters: Map<String, List<String>>,
    entryWide: Boolean,
    bounds: FlowBounds,
    selection: FlowSelection,
) {
    val clustered = clusters.values.flatten().toSet()
    val shown = mutableSetOf<String>()
    model.fields.forEach { field ->
        if (field.path !in clustered) {
            FieldNodeCard(field = field, model = model, entryWide = entryWide, bounds = bounds, selection = selection)
            return@forEach
        }
        val id = clusters.entries.first { (_, group) -> field.path in group }.key
        if (shown.add(element = id)) {
            ClusterNodeCard(id = id, group = clusters.getValue(key = id), bounds = bounds, selection = selection)
        }
    }
}

@Composable
private fun FieldNodeCard(
    field: FieldNode,
    model: FlowModel,
    entryWide: Boolean,
    bounds: FlowBounds,
    selection: FlowSelection,
) {
    val id = FlowModel.fieldId(path = field.path)
    val readers = model.rulesByField[field.path].orEmpty().size
    val unread = readers == 0
    // "unused" is a claim about the whole entry. Scoped to one file, all that is known is that this file
    // does not read it.
    val detail = when {
        !unread -> "$readers rule${Plurals.suffix(count = readers)}"
        entryWide -> "Unused"
        else -> "Not read here"
    }
    FlowNodeCard(
        title = field.path,
        titleColor = if (unread) TextDesc else LabelField,
        description = selection.describe(base = "Field ${field.path}, $detail", id = id),
        kind = if (unread) FlowNodeKind.UNUSED else FlowNodeKind.PLAIN,
        selected = selection.isSelected(id = id),
        dimmed = selection.isDimmed(id = id),
        onClick = { selection.onSelect(id) },
        modifier = Modifier.flowNode(bounds = bounds, id = id),
        text = FlowNodeText(notes = listOf(detail to if (unread && entryWide) LabelNot else TextDesc)),
    )
}

@Composable
private fun ClusterNodeCard(id: String, group: List<String>, bounds: FlowBounds, selection: FlowSelection) {
    val title = "${parentOf(group = group)} · ${group.size} fields"
    FlowNodeCard(
        title = title,
        titleColor = LabelField,
        description = selection.describe(base = "$title, read by the same rules, show individual paths", id = id),
        kind = FlowNodeKind.CLUSTER,
        selected = selection.isSelected(id = id),
        dimmed = selection.isDimmed(id = id),
        onClick = { selection.onSelect(id) },
        modifier = Modifier.flowNode(bounds = bounds, id = id),
        text = FlowNodeText(notes = listOf("Show individual paths →" to TextDesc)),
    )
}

@Composable
private fun RuleNodes(model: FlowModel, chosenRuleId: String?, bounds: FlowBounds, selection: FlowSelection) {
    model.rules.forEachIndexed { index, rule ->
        val id = FlowModel.ruleId(id = rule.id)
        val reads = model.fieldsByRule[rule.id].orEmpty().size
        val emits = model.familiesByRule[rule.id].orEmpty().size
        FlowNodeCard(
            title = rule.id,
            titleColor = LabelRule,
            description = selection.describe(base = "Rule ${rule.id}, reads $reads, emits $emits", id = id),
            kind = if (rule.id == chosenRuleId) FlowNodeKind.CURRENT_RULE else FlowNodeKind.PLAIN,
            selected = selection.isSelected(id = id),
            dimmed = selection.isDimmed(id = id),
            onClick = { selection.onSelect(id) },
            modifier = Modifier.flowNode(bounds = bounds, id = id),
            text = FlowNodeText(
                eyebrow = "Rule ${(index + 1).toString().padStart(length = 2, padChar = '0')}",
                notes = listOf(
                    "$reads read${Plurals.suffix(count = reads)} → " +
                        "$emits outcome${Plurals.suffix(count = emits)}" to TextDesc,
                ),
            ),
        )
    }
}

@Composable
private fun OutcomeNodes(model: FlowModel, bounds: FlowBounds, selection: FlowSelection) {
    model.families.forEach { family ->
        val id = FlowModel.familyId(family = family)
        val values = model.valuesByFamily[family].orEmpty().size
        FlowNodeCard(
            title = family,
            titleColor = LabelActionName,
            description = selection.describe(
                base = "Outcome $family, $values value${Plurals.suffix(count = values)}",
                id = id,
            ),
            kind = FlowNodeKind.PLAIN,
            selected = selection.isSelected(id = id),
            dimmed = selection.isDimmed(id = id),
            onClick = { selection.onSelect(id) },
            modifier = Modifier.flowNode(bounds = bounds, id = id),
            text = FlowNodeText(notes = listOf("$values value${Plurals.suffix(count = values)}" to TextDesc)),
        )
    }
}

private const val CLUSTER_FIELD_THRESHOLD = 10
private const val CLUSTER_MIN_SIZE = 3

private fun clustersOf(model: FlowModel): Map<String, List<String>> {
    return model.coincidingGroups(minSize = CLUSTER_MIN_SIZE).associateBy { group -> "cluster:${group.first()}" }
}

/** A selected cluster opens into its fields, so those carry the ring the cluster node had. */
private fun openedClusterFields(selected: String?, clusters: Map<String, List<String>>): Set<String> {
    return selected?.let { id -> clusters[id] }.orEmpty().map(FlowModel::fieldId).toSet()
}

private fun parentOf(group: List<String>): String {
    return group.first().substringBeforeLast(delimiter = '.')
}

private fun labelOf(id: String, clusters: Map<String, List<String>>): String {
    val group = clusters[id] ?: return id.substringAfter(delimiter = ':')
    return "${parentOf(group = group)} · ${group.size} fields"
}

/** The edges with every clustered field replaced by its cluster, so each curve is drawn once. */
private fun clusteredEdges(model: FlowModel, clusters: Map<String, List<String>>): List<FlowEdgeModel> {
    val clusterOf = clusters
        .flatMap { (id, paths) -> paths.map { path -> FlowModel.fieldId(path = path) to id } }
        .toMap()
    return model.edges.map { edge -> edge.copy(from = clusterOf[edge.from] ?: edge.from) }.distinct()
}

internal fun buildFlowModel(rules: List<RuleAst>, schema: FieldSchema?, scope: String? = null): FlowModel {
    val distinctRules = rules.distinctBy { rule -> rule.id }
    val referencedByRule = distinctRules.associate { rule ->
        rule.id to FieldUsage.fieldsOf(rule = rule, schema = schema, scope = scope)
    }
    val schemaPaths = schema?.let { loaded -> SchemaLeaves.pathsOf(schema = loaded) }.orEmpty()

    // Without a schema there are no declared leaves to compare against, so fall back to the paths the
    // rules mention — the view then cannot report unused fields, but it still shows the flow.
    val fieldPaths = schemaPaths.ifEmpty {
        referencedByRule.values.flatten().distinct().sorted()
    }

    val fieldsByRule = referencedByRule.mapValues { (_, referenced) ->
        fieldPaths.filter { path -> path in referenced }
    }
    val rulesByField = mutableMapOf<String, MutableList<String>>()
    fieldsByRule.forEach { (ruleId, paths) ->
        paths.forEach { path -> rulesByField.getOrPut(path) { mutableListOf() } += ruleId }
    }

    // Every branch counts: an `else` outcome is as real as a `then` one, as in the outcome map.
    val familiesByRule = mutableMapOf<String, MutableList<String>>()
    val valuesByFamily = mutableMapOf<String, MutableSet<String>>()
    val families = mutableListOf<String>()
    distinctRules.forEach { rule ->
        outcomeSourcesOf(rule = rule).flatMap { source -> source.actions() }.forEach { action ->
            val family = OutcomeKey.displayFamily(action = action) ?: return@forEach
            val key = OutcomeKey.staticOutputKey(action = action) ?: return@forEach
            if (family !in families) {
                families += family
            }
            val forRule = familiesByRule.getOrPut(rule.id) { mutableListOf() }
            if (family !in forRule) {
                forRule += family
            }
            valuesByFamily.getOrPut(family) { mutableSetOf() } += key
        }
    }

    return FlowModel(
        fields = fieldPaths.map { path -> FieldNode(path = path) },
        rules = distinctRules,
        families = families,
        rulesByField = rulesByField,
        fieldsByRule = fieldsByRule,
        familiesByRule = familiesByRule,
        valuesByFamily = valuesByFamily,
    )
}

private val EMPTY_PADDING = PanelDimens.SPACE_48
private val ROW_GAP = PanelDimens.SPACE_10
