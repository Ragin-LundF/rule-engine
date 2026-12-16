package ui.workbench.rules

import ruleengine.dsl.parser.Parser
import ui.builder.BuilderToRuleDsl
import ui.builder.OperandText
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.BuilderAction
import ui.builder.model.BuilderRule
import ui.builder.model.BuilderVariable
import ui.builder.model.mutable.MutableBuilderAction
import ui.builder.model.mutable.MutableBuilderVariable
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.mutable.toMutable
import ui.tester.model.RuleResult
import ui.workbench.rules.model.TableBranch
import ui.workbench.rules.model.TableConditionLineModel
import ui.workbench.rules.model.TableOutcomeModel

// How a rule reads as table text: the exact DSL, never an elided label. Pure string shaping, split from
// the composables that place it.

private const val CODE_ONLY = "Code only"
private const val CHECK_ORDER = "Check order"
private const val VISUAL = "Visual"

internal fun BuilderRule.Supported.conditionLines(): List<TableConditionLineModel> {
    val nodes = conditionNodes.map { it.toMutable() }
    val exact = BuilderToRuleDsl.renderConditionLines(nodes = nodes)
    val compact = BuilderToRuleDsl.renderConditionLines(nodes = nodes, leafText = ::labelText)
    return exact.mapIndexed { index, line ->
        TableConditionLineModel(exact = line, compact = compact.getOrNull(index)?.takeIf { it != line })
    }
}

/** A row as the DSL writes it, but with its operands as labels: the shorter form shown before "full expression". */
private fun labelText(node: MutableConditionNode): String {
    if (node !is MutableConditionNode.ComparisonLeaf) {
        return BuilderToRuleDsl.renderRow(node = node).orEmpty()
    }
    val comparison = node.inner
    val left = OperandText.toLabel(operand = comparison.left)
    if (BuilderToRuleDsl.isBarePredicate(comparison = comparison)) {
        return left
    }
    val ignoreCase = if (comparison.ignoreCase) " ignoreCase" else ""
    return "$left ${comparison.operator} ${OperandText.toLabel(operand = comparison.right)}$ignoreCase"
}

/** The branches the rule declares, each with its assignments, then actions, then `stop`, as the DSL orders them. */
internal fun BuilderRule.Supported.outcomes(): List<TableOutcomeModel> {
    return listOf(
        TableOutcomeModel(branch = TableBranch.THEN, lines = branchLines(variables, actions, stopOnThen)),
        TableOutcomeModel(branch = TableBranch.ELSE, lines = branchLines(elseVariables, elseActions, stopOnElse)),
        TableOutcomeModel(
            branch = TableBranch.NOT_EXISTS,
            lines = branchLines(notExistsVariables, notExistsActions, stopOnNotExists),
        ),
    ).filter { it.lines.isNotEmpty() }
}

/**
 * The branches every rule of [ruleText] declares, with its id, in the order of the text (a run lists its rules in
 * that order, and ids may repeat across files); null branches for a rule the Builder cannot read. Empty when the
 * text does not parse: the trace then shows only the branch each rule took.
 */
internal fun declaredOutcomes(ruleText: String): List<Pair<String, List<TableOutcomeModel>?>> {
    val rules = runCatching { Parser(input = ruleText).parseRules() }.getOrDefault(defaultValue = emptyList())
    return rules.map { rule ->
        rule.id to (RuleAstToBuilderMapper.map(rule = rule) as? BuilderRule.Supported)?.outcomes()
    }
}

/**
 * The declared branches of each of [results], matched by id and occurrence: a run filtered to one rule lists
 * only that rule, so its place in the run is not its place in the text.
 */
internal fun declaredFor(
    results: List<RuleResult>,
    declared: List<Pair<String, List<TableOutcomeModel>?>>,
): List<List<TableOutcomeModel>?> {
    val seen = mutableMapOf<String, Int>()
    return results.map { result ->
        val occurrence = seen.getOrDefault(key = result.ruleId, defaultValue = 0)
        seen[result.ruleId] = occurrence + 1
        declared.filter { (id, _) -> id == result.ruleId }.getOrNull(index = occurrence)?.second
    }
}

private fun branchLines(variables: List<BuilderVariable>, actions: List<BuilderAction>, stop: Boolean): List<String> {
    return variables.map { it.toDsl() } + actions.map { it.toDsl() } + if (stop) listOf("stop") else emptyList()
}

private fun BuilderVariable.toDsl(): String {
    return BuilderToRuleDsl.renderVariable(
        variable = MutableBuilderVariable(id = id, name = name, expression = expression, kind = kind),
    )
}

private fun BuilderAction.toDsl(): String {
    val mutable = MutableBuilderAction(
        id = id,
        name = name,
        arguments = arguments,
        argumentKinds = argumentKinds,
        extraction = extraction,
    )
    return BuilderToRuleDsl.renderAction(action = mutable)
}

/**
 * Each rule's tag by position: "Code only" when the Builder cannot write it back, "Check order" when it reads
 * a variable nothing earlier sets and it does not resolve itself (the same answer as the navigator's `⚠`),
 * else "Visual".
 */
internal fun List<BuilderRule>.modeTags(): List<String> {
    val setEarlier = mutableSetOf<String>()
    return map { rule ->
        when (rule) {
            is BuilderRule.Supported -> {
                val unresolved = rule.reads.any { it !in setEarlier && it !in rule.ownResolvedReads }
                setEarlier += rule.writes
                when {
                    rule.hasExtraction() -> CODE_ONLY
                    unresolved -> CHECK_ORDER
                    else -> VISUAL
                }
            }

            is BuilderRule.Unsupported -> {
                setEarlier += rule.writes
                CODE_ONLY
            }

            BuilderRule.None -> VISUAL
        }
    }
}

private fun BuilderRule.Supported.hasExtraction(): Boolean {
    return (actions + elseActions + notExistsActions).any { it.extraction != null }
}

internal fun BuilderRule.tableRuleId(): String {
    return when (this) {
        is BuilderRule.Supported -> id
        is BuilderRule.Unsupported -> id
        BuilderRule.None -> ""
    }
}

/**
 * Null for a rule the Builder could not map: it never read that rule's body, so reporting "no
 * description" would be a claim it cannot make — the clause may well be there in the file.
 */
internal fun BuilderRule.tableDescription(): String? {
    return when (this) {
        is BuilderRule.Supported -> description
        is BuilderRule.Unsupported -> null
        BuilderRule.None -> null
    }
}
