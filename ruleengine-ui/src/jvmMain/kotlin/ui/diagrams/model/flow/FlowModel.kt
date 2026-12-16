package ui.diagrams.model.flow

import ruleengine.dsl.ast.rule.RuleAst

/**
 * The bipartite edges, precomputed once per rule set.
 *
 * Fields are the schema's leaves, so a declared-but-unread field keeps its row. A path a rule reads
 * that is not a schema leaf — a bare collection such as `parcels` in `count(parcels[...])` — is
 * dropped, because it is a step on the way to a value rather than a value.
 *
 * [rules] holds each rule id once: a rule is counted once however many files or branches mention it.
 */
internal class FlowModel(
    val fields: List<FieldNode>,
    val rules: List<RuleAst>,
    val families: List<String>,
    val rulesByField: Map<String, List<String>>,
    val fieldsByRule: Map<String, List<String>>,
    val familiesByRule: Map<String, List<String>>,
    val valuesByFamily: Map<String, Set<String>>,
) {
    /** Field to rule, then rule to outcome family, in column order. */
    val edges: List<FlowEdgeModel> = buildList {
        rules.forEach { rule ->
            fieldsByRule[rule.id].orEmpty().forEach { path ->
                add(FlowEdgeModel(from = fieldId(path), to = ruleId(rule.id)))
            }
            familiesByRule[rule.id].orEmpty().forEach { family ->
                add(FlowEdgeModel(from = ruleId(rule.id), to = familyId(family)))
            }
        }
    }

    /**
     * Fields to draw as one node: at least [minSize] siblings under one parent path that the very same,
     * non-empty set of rules reads. Readers that differ keep their own node, because merging them would
     * hide which rule depends on which field.
     */
    fun coincidingGroups(minSize: Int): List<List<String>> {
        return fields.map { field -> field.path }
            .filter { path -> rulesByField[path].orEmpty().isNotEmpty() && '.' in path }
            .groupBy { path -> path.substringBeforeLast(delimiter = '.') to rulesByField.getValue(path).toSet() }
            .values
            .filter { group -> group.size >= minSize }
    }

    companion object {
        fun fieldId(path: String): String {
            return "field:$path"
        }

        fun ruleId(id: String): String {
            return "rule:$id"
        }

        fun familyId(family: String): String {
            return "outcome:$family"
        }
    }
}
