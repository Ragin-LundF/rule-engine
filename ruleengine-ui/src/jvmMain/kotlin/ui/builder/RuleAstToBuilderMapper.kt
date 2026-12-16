package ui.builder

import ruleengine.compiler.operators.OperatorUtils
import ruleengine.core.analysis.VariableUsage
import ruleengine.core.domain.OperatorNames
import ruleengine.dsl.ast.ValueExpressionRenderer
import ruleengine.dsl.ast.condition.AndAst
import ruleengine.dsl.ast.condition.ComparisonExpressionAst
import ruleengine.dsl.ast.condition.ConditionAst
import ruleengine.dsl.ast.condition.ExpressionAst
import ruleengine.dsl.ast.condition.NotAst
import ruleengine.dsl.ast.condition.OrAst
import ruleengine.dsl.ast.literal.ListLiteral
import ruleengine.dsl.ast.literal.LiteralAst
import ruleengine.dsl.ast.rule.ActionAst
import ruleengine.dsl.ast.rule.ExtractionAst
import ruleengine.dsl.ast.rule.RuleAst
import ruleengine.dsl.ast.rule.VariableAssignmentAst
import ruleengine.dsl.ast.value.LiteralValueAst
import ui.builder.RuleAstToBuilderMapper.mapRowLeaf
import ui.builder.model.BuilderAction
import ui.builder.model.BuilderConditionNode
import ui.builder.model.BuilderExtraction
import ui.builder.model.BuilderRule
import ui.builder.model.BuilderVariable
import ui.builder.model.LiteralKind
import ui.builder.model.LiteralValue

/**
 * Maps a parsed [RuleAst] to a [BuilderRule] suitable for the visual Builder editor.
 *
 * Supported constructs:
 * - [ConditionAst] — plain `field operator literal` rows, including `between`, lists and `ignoreCase`
 * - [ComparisonExpressionAst] — symbolic comparisons whose sides may be aggregates, arithmetic,
 *   field paths (including filtered ones, at any depth) or literals
 * - [NotAst] — rendered as a negation flag on the node it wraps
 * - Flat or nested combinations of [AndAst] and [OrAst]
 * - [ActionAst] in every branch, with an optional extraction
 *
 * Tree structure is preserved via [BuilderConditionNode.Group] nodes so that parenthesized grouping
 * is maintained through the round-trip.
 *
 * A value, filter, assignment value, condition list or action argument the Builder cannot edit is kept
 * as its exact DSL text (a [ui.builder.model.BuilderOperand.Raw], or a [LiteralKind.RAW] value), so the
 * rest of the rule stays editable. Every rule that parses therefore maps to [BuilderRule.Supported];
 * [BuilderRule.Unsupported] is left for a future condition or clause kind this mapper does not know.
 */
object RuleAstToBuilderMapper {

    fun map(rule: RuleAst): BuilderRule {
        return BuilderRule.Supported(
            id = rule.id,
            description = rule.description.orEmpty(),
            conditionNodes = collectNodes(expr = rule.condition, joinToPrevious = ""),
            actions = rule.actions.map { mapAction(action = it) },
            variables = mapVariables(assignments = rule.assignments),
            elseActions = rule.elseActions.map { mapAction(action = it) },
            elseVariables = mapVariables(assignments = rule.elseAssignments),
            stopOnThen = rule.stopOnThen,
            stopOnElse = rule.stopOnElse,
            notExistsActions = rule.notExistsActions.map { mapAction(action = it) },
            notExistsVariables = mapVariables(assignments = rule.notExistsAssignments),
            stopOnNotExists = rule.stopOnNotExists,
            reads = VariableUsage.readsOf(rule = rule).toList(),
            writes = VariableUsage.writesOf(rule = rule).toList(),
            ownResolvedReads = VariableUsage.ownResolvedReadsOf(rule = rule).toList(),
        )
    }

    /**
     * [VariableAssignmentAst.kind] has to be carried through, not defaulted: an `add` mapped as a
     * `set` would be written back as `set topics = "billing"`, turning an accumulator into a scalar
     * and breaking every guard in the rule set — silent data loss rather than a missing feature.
     */
    private fun mapVariables(assignments: List<VariableAssignmentAst>): List<BuilderVariable> {
        return assignments.map { assignment ->
            BuilderVariable(
                id = nextId(prefix = "var"),
                name = assignment.name,
                expression = mapValueExpression(expr = assignment.expression),
                kind = assignment.kind,
            )
        }
    }

    // ── recursive node collection ─────────────────────────────────────────────

    /**
     * Recursively collects [BuilderConditionNode] entries, preserving group structure.
     *
     * [leaf] maps a single comparison with its join. Rows use [mapRowLeaf]; a filter with `and`/`or`/`not`
     * passes its own, so its parts get the same joins, negation and groups as the rows.
     */
    internal fun collectNodes(
        expr: ExpressionAst,
        joinToPrevious: String,
        leaf: (ExpressionAst, String) -> BuilderConditionNode = ::mapRowLeaf,
    ): List<BuilderConditionNode> {
        return when (expr) {
            is NotAst -> mapNot(expr = expr, joinToPrevious = joinToPrevious, leaf = leaf)

            is AndAst -> collectGroupedChildren(
                children = expr.children,
                groupJoin = "and",
                parentJoin = joinToPrevious,
                leaf = leaf,
            )

            is OrAst -> collectGroupedChildren(
                children = expr.children,
                groupJoin = "or",
                parentJoin = joinToPrevious,
                leaf = leaf,
            )

            is ConditionAst, is ComparisonExpressionAst -> listOf(leaf(expr, joinToPrevious))
        }
    }

    private fun mapRowLeaf(expr: ExpressionAst, joinToPrevious: String): BuilderConditionNode {
        return when (expr) {
            is ConditionAst -> mapConditionAst(condition = expr, joinToPrevious = joinToPrevious)
            is ComparisonExpressionAst -> mapComparisonAst(comparison = expr, joinToPrevious = joinToPrevious)
            else -> error("Not a leaf: $expr")
        }
    }

    /**
     * Maps `not <expr>`: a single-node child carries the negation directly, while a multi-node child
     * is wrapped in a negated group so the parentheses survive the round-trip.
     */
    private fun mapNot(
        expr: NotAst,
        joinToPrevious: String,
        leaf: (ExpressionAst, String) -> BuilderConditionNode,
    ): List<BuilderConditionNode> {
        val childNodes = collectNodes(expr = expr.child, joinToPrevious = joinToPrevious, leaf = leaf)
        val single = childNodes.singleOrNull()
        // `not not x`: a second flag would cancel the first, so the inner `not` keeps its own brackets — and
        // `not (not x)` is the same AST. (`not` on an unknown is not the unknown, so the two never cancel.)
        if (single != null && !single.negated) {
            return listOf(negate(node = single))
        }
        return listOf(
            BuilderConditionNode.Group(
                nodeId = nextId(prefix = "grp"),
                nodes = childNodes.mapIndexed { index, node ->
                    if (index == 0) withJoin(node = node, join = "") else node
                },
                negated = true,
                joinToPrevious = joinToPrevious,
            )
        )
    }

    private fun negate(node: BuilderConditionNode): BuilderConditionNode {
        return when (node) {
            is BuilderConditionNode.Condition -> node.copy(negated = !node.negated)
            is BuilderConditionNode.Comparison -> node.copy(negated = !node.negated)
            is BuilderConditionNode.Group -> node.copy(negated = !node.negated)
        }
    }

    private fun withJoin(node: BuilderConditionNode, join: String): BuilderConditionNode {
        return when (node) {
            is BuilderConditionNode.Condition -> node.copy(joinToPrevious = join)
            is BuilderConditionNode.Comparison -> node.copy(joinToPrevious = join)
            is BuilderConditionNode.Group -> node.copy(joinToPrevious = join)
        }
    }

    /**
     * Collects children of an And/Or container.
     *
     * Single-condition children are inlined. Multi-node children (from nested
     * containers with a different join type) are wrapped in a [ui.builder.model.BuilderConditionNode.Group] so that
     * parentheses are preserved in the DSL round-trip.
     */
    private fun collectGroupedChildren(
        children: List<ExpressionAst>,
        groupJoin: String,
        parentJoin: String,
        leaf: (ExpressionAst, String) -> BuilderConditionNode,
    ): MutableList<BuilderConditionNode> {
        val result = mutableListOf<BuilderConditionNode>()

        children.forEachIndexed { index, child ->
            val childJoin = if (index == 0) parentJoin else groupJoin
            val nodes = collectNodes(expr = child, joinToPrevious = childJoin, leaf = leaf)

            if (nodes.size == 1) {
                result.add(nodes.single())
            } else {
                // Multiple nodes from a differently-joined sub-expression need a Group
                result.add(
                    BuilderConditionNode.Group(
                        nodeId = nextId(prefix = "grp"),
                        nodes = nodes,
                        joinToPrevious = childJoin,
                    )
                )
            }
        }

        return result
    }

    // ── condition / comparison mapping ────────────────────────────────────────

    private fun mapConditionAst(
        condition: ConditionAst,
        joinToPrevious: String,
    ): BuilderConditionNode.Condition {
        val normalized = normalizeOperator(operator = condition.operator)
        // A list the row cannot hold — a nested one, or one after an operator that takes a single value —
        // keeps its text: the row would otherwise write it as `""`. Its operator keeps its spelling too,
        // since `==` before a list is not the same AST as `equals`.
        val held = literalToValue(lit = condition.value)
            ?.takeUnless { condition.value is ListLiteral && !OperatorOptions.isList(operator = normalized) }
        val literalValue = held ?: rawValue(lit = condition.value)
        return BuilderConditionNode.Condition(
            nodeId = nextId(prefix = "nid"),
            field = condition.field,
            operator = if (held == null) condition.operator else normalized,
            value = literalValue.value,
            valueKind = literalValue.kind,
            valueTo = literalValue.valueTo,
            listItems = literalValue.listItems,
            listItemKinds = literalValue.listItemKinds,
            ignoreCase = condition.ignoreCase,
            joinToPrevious = joinToPrevious,
        )
    }

    private fun mapComparisonAst(
        comparison: ComparisonExpressionAst,
        joinToPrevious: String,
    ): BuilderConditionNode.Comparison {
        return BuilderConditionNode.Comparison(
            nodeId = nextId(prefix = "cmp"),
            left = mapValueExpression(expr = comparison.left),
            operator = ValueExpressionRenderer.symbol(operator = comparison.operator),
            right = mapValueExpression(expr = comparison.right),
            ignoreCase = comparison.ignoreCase,
            joinToPrevious = joinToPrevious,
        )
    }

    // ── value expressions ─────────────────────────────────────────────────────

    private fun mapAction(action: ActionAst): BuilderAction {
        val args = action.arguments.map { argument -> mapActionArgument(lit = argument) }
        return BuilderAction(
            id = nextId(prefix = "act"),
            name = action.name,
            arguments = args.map { arg -> arg.value },
            argumentKinds = args.map { arg -> arg.kind },
            extraction = mapExtraction(extraction = action.extraction),
        )
    }

    /**
     * One action argument as text and kind. An argument row holds a single value, so a list — or
     * anything else it cannot hold — keeps its exact DSL text as [LiteralKind.RAW] instead of
     * becoming a placeholder in the file.
     */
    private fun mapActionArgument(lit: LiteralAst): LiteralValue {
        return literalToValue(lit = lit)?.takeUnless { lit is ListLiteral } ?: rawValue(lit = lit)
    }

    /** [lit] as its exact DSL text, written back verbatim. */
    private fun rawValue(lit: LiteralAst): LiteralValue {
        return LiteralValue(
            value = ValueExpressionRenderer.render(expr = LiteralValueAst(literal = lit)),
            kind = LiteralKind.RAW,
        )
    }

    /**
     * The `extract … regex(…)` prefix, carried across so regenerating the rule does not delete it.
     *
     * Exhaustive over the sealed [ExtractionAst] rather than defaulting to null: a second extraction
     * form added later has to be a compile error here, not an extraction that quietly disappears from
     * the author's file the first time they touch the rule in the Builder.
     */
    private fun mapExtraction(extraction: ExtractionAst?): BuilderExtraction? {
        return when (extraction) {
            null -> null
            is ExtractionAst.RegexExtraction -> BuilderExtraction(
                sourceField = extraction.sourceField,
                pattern = extraction.pattern,
                groupIndex = extraction.groupIndex,
            )
        }
    }

    // ── literals ──────────────────────────────────────────────────────────────

    /**
     * Maps the DSL's word-form operators onto the symbols the Builder dropdowns offer, so a rule
     * written as `amount gt 5` selects the `>` entry instead of showing a value that is not in the list.
     */
    internal fun normalizeOperator(operator: String): String {
        // The engine already knows every spelling of its own operators, so resolve to the canonical
        // name first and only translate what the Builder displays differently.
        val canonical = OperatorUtils.normalizeOperator(op = operator)
        return DISPLAY_SYMBOLS[canonical]
            ?: UNSUPPORTED_SPELLINGS[operator.lowercase()]
            ?: canonical
    }

    /** Ordering comparisons are offered as symbols in the dropdowns, not as their DSL names. */
    private val DISPLAY_SYMBOLS: Map<String, String> = mapOf(
        OperatorNames.GT to OperatorNames.SYMBOL_GT,
        OperatorNames.GTE to OperatorNames.SYMBOL_GTE,
        OperatorNames.LT to OperatorNames.SYMBOL_LT,
        OperatorNames.LTE to OperatorNames.SYMBOL_LTE,
    )

    /**
     * Spellings the engine itself does not accept, mapped so a hand-written rule using one still
     * opens in the Builder rather than locking it. The rule will not compile either way — the
     * Builder just shows what the author meant instead of an operator missing from every dropdown.
     */
    private val UNSUPPORTED_SPELLINGS: Map<String, String> = mapOf(
        "greater_than" to OperatorNames.SYMBOL_GT,
        "greater_or_equal" to OperatorNames.SYMBOL_GTE,
        "less_than" to OperatorNames.SYMBOL_LT,
        "less_or_equal" to OperatorNames.SYMBOL_LTE,
        "ne" to OperatorNames.SYMBOL_NOT_EQUALS,
        "neq" to OperatorNames.SYMBOL_NOT_EQUALS,
        "not_equals" to OperatorNames.SYMBOL_NOT_EQUALS,
    )

    // Using a simple counter instead of java.util.UUID so this code can
    // eventually move to commonMain without a JVM dependency.
    private var idCounter = 0

    private fun nextId(prefix: String): String {
        return "$prefix-${idCounter++}"
    }
}
