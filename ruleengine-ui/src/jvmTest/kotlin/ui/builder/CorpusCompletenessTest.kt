package ui.builder

import ruleengine.core.domain.OperatorNames
import ruleengine.dsl.ast.condition.AndAst
import ruleengine.dsl.ast.condition.ComparisonExpressionAst
import ruleengine.dsl.ast.condition.ComparisonOperatorAst
import ruleengine.dsl.ast.condition.ConditionAst
import ruleengine.dsl.ast.condition.ExpressionAst
import ruleengine.dsl.ast.condition.NotAst
import ruleengine.dsl.ast.condition.OrAst
import ruleengine.dsl.ast.literal.BetweenLiteral
import ruleengine.dsl.ast.literal.BooleanLiteral
import ruleengine.dsl.ast.literal.ExtractionRefLiteral
import ruleengine.dsl.ast.literal.ListLiteral
import ruleengine.dsl.ast.literal.LiteralAst
import ruleengine.dsl.ast.literal.NumberLiteral
import ruleengine.dsl.ast.literal.StringLiteral
import ruleengine.dsl.ast.literal.VariableRefLiteral
import ruleengine.dsl.ast.path.FieldSegmentAst
import ruleengine.dsl.ast.path.FilterSegmentAst
import ruleengine.dsl.ast.path.JoinSegmentAst
import ruleengine.dsl.ast.path.JoinSourceAst
import ruleengine.dsl.ast.path.OrEmptySegmentAst
import ruleengine.dsl.ast.path.PathSegmentAst
import ruleengine.dsl.ast.path.SliceSegmentAst
import ruleengine.dsl.ast.path.SortSegmentAst
import ruleengine.dsl.ast.rule.AssignmentKindAst
import ruleengine.dsl.ast.rule.ExtractionAst
import ruleengine.dsl.ast.rule.RuleAst
import ruleengine.dsl.ast.value.ArithmeticOperatorAst
import ruleengine.dsl.ast.value.ArithmeticValueAst
import ruleengine.dsl.ast.value.FieldAccessAst
import ruleengine.dsl.ast.value.FunctionCallValueAst
import ruleengine.dsl.ast.value.LiteralValueAst
import ruleengine.dsl.ast.value.ValueExpressionAst
import ruleengine.dsl.ast.value.VariableRefAst
import ruleengine.dsl.parser.Parser
import ruleengine.evaluator.compiled.DslFunctions
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Guards the completeness of the corpus that [CorpusRoundTripTest] runs: every DSL function, every
 * operator, every node type of the condition, value, path, literal and extraction trees (plus
 * [JoinSourceAst]) and every rule-level construct (branches, `stop`, assignment kinds, `ignoreCase`, sort
 * direction, description) must occur in at least one corpus rule, so
 * a construct cannot lose its round-trip coverage by a corpus rule being removed or a new construct
 * being added without one.
 *
 * The expected node types come from the sealed hierarchies themselves, so a new node type is demanded
 * automatically. The walker below matches exhaustively, so a new node type also fails to compile here
 * until the walker visits it.
 */
class CorpusCompletenessTest {

    private val corpusDir: Path = Path.of("src/jvmTest/resources/corpus")
    private val corpusRules: List<RuleAst> = corpusRules()
    private val corpusNodes: List<Any> = corpusRules.flatMap { rule -> nodesOf(rule = rule) }

    /** Constructs that are a flag or a non-empty list rather than a node type; see [constructsOf]. */
    private val flagConstructs: List<String> = listOf(
        "description",
        "then actions",
        "then assignments",
        "then stop",
        "else actions",
        "else assignments",
        "else stop",
        "not_exists actions",
        "not_exists assignments",
        "not_exists stop",
        "ignoreCase on a plain condition",
        "ignoreCase on a comparison",
        "ascending sort",
        "descending sort",
    )

    /**
     * The operators a plain `field op literal` condition ([ConditionAst]) keeps as written. `==` and `!=`
     * never take that path. The word forms `gt`, `gte`, `lt`, `lte` are left out: the Builder rewrites
     * them to symbols, which changes the AST, and whether that is accepted is open question OQ-6 (gaps
     * G14). Legacy alias spellings outside [OperatorNames.ALL] (`eq`, `matches`, …) are not demanded.
     */
    private val plainConditionOperators: List<String> =
        OperatorNames.ALL - listOf(OperatorNames.GT, OperatorNames.GTE, OperatorNames.LT, OperatorNames.LTE) +
            listOf(OperatorNames.SYMBOL_GT, OperatorNames.SYMBOL_GTE, OperatorNames.SYMBOL_LT, OperatorNames.SYMBOL_LTE)

    @Test
    fun `the corpus calls every dsl function`() {
        val calledNames = corpusNodes.mapNotNull { node -> functionNameOf(node = node) }.toSet()

        val missing = DslFunctions.allNames() - calledNames

        assertTrue(actual = missing.isEmpty(), message = "No corpus rule calls: $missing")
    }

    @Test
    fun `the corpus uses every operator`() {
        val usedOperators = corpusNodes.mapNotNull { node -> operatorOf(node = node) }.toSet()
        val expectedOperators: List<Any> =
            ComparisonOperatorAst.entries + ArithmeticOperatorAst.entries + plainConditionOperators

        val missing = expectedOperators.filterNot { operator -> operator in usedOperators }.map { operator ->
            describe(construct = operator)
        }

        assertTrue(actual = missing.isEmpty(), message = "No corpus rule uses the operator: $missing")
    }

    @Test
    fun `the corpus holds every node type of the condition, value, path, literal and extraction trees`() {
        val sealedSubtypes = listOf(
            ExpressionAst::class.java,
            ValueExpressionAst::class.java,
            PathSegmentAst::class.java,
            LiteralAst::class.java,
            ExtractionAst::class.java,
        ).flatMap { sealedType -> sealedType.permittedSubclasses.toList() }
        val expectedTypes = sealedSubtypes + JoinSourceAst::class.java
        val corpusTypes = corpusNodes.map { node -> node.javaClass }.toSet()

        val missing = expectedTypes.filterNot { type -> type in corpusTypes }.map { type -> type.simpleName }

        assertTrue(actual = missing.isEmpty(), message = "No corpus rule holds a node of type: $missing")
    }

    @Test
    fun `the corpus holds every rule-level construct`() {
        val usedConstructs = corpusRules.flatMap { rule -> constructsOf(rule = rule) }.toSet() +
            corpusNodes.mapNotNull { node -> constructOf(node = node) }
        val expectedConstructs: List<Any> = flagConstructs + AssignmentKindAst.entries

        val missing = expectedConstructs.filterNot { construct -> construct in usedConstructs }.map { construct ->
            describe(construct = construct)
        }

        assertTrue(actual = missing.isEmpty(), message = "No corpus rule holds: $missing")
    }

    private fun describe(construct: Any): String {
        if (construct is Enum<*>) {
            return "${construct.declaringJavaClass.simpleName}.${construct.name}"
        }
        return "'$construct'"
    }

    private fun constructsOf(rule: RuleAst): List<Any> {
        val present = mapOf(
            "description" to (rule.description != null),
            "then actions" to rule.actions.isNotEmpty(),
            "then assignments" to rule.assignments.isNotEmpty(),
            "then stop" to rule.stopOnThen,
            "else actions" to rule.elseActions.isNotEmpty(),
            "else assignments" to rule.elseAssignments.isNotEmpty(),
            "else stop" to rule.stopOnElse,
            "not_exists actions" to rule.notExistsActions.isNotEmpty(),
            "not_exists assignments" to rule.notExistsAssignments.isNotEmpty(),
            "not_exists stop" to rule.stopOnNotExists,
        ).filterValues { isPresent -> isPresent }.keys
        val assignmentKinds = (rule.assignments + rule.elseAssignments + rule.notExistsAssignments)
            .map { assignment -> assignment.kind }
        return present.toList() + assignmentKinds
    }

    private fun constructOf(node: Any): String? {
        return when (node) {
            is ConditionAst -> "ignoreCase on a plain condition".takeIf { node.ignoreCase }
            is ComparisonExpressionAst -> "ignoreCase on a comparison".takeIf { node.ignoreCase }
            is SortSegmentAst -> if (node.descending) "descending sort" else "ascending sort"
            else -> null
        }
    }

    private fun corpusRules(): List<RuleAst> {
        val ruleFiles = Files.list(corpusDir).use { stream ->
            stream.filter { path -> path.toString().endsWith(".rule") }.toList()
        }
        return ruleFiles.flatMap { file -> Parser(input = Files.readString(file)).parseRules() }
    }

    private fun functionNameOf(node: Any): String? {
        return when (node) {
            is FunctionCallValueAst -> node.name
            is SliceSegmentAst -> {
                val (takeName, takeLastName) = DslFunctions.SLICE_NAMES
                if (node.fromEnd) takeLastName else takeName
            }
            is SortSegmentAst -> DslFunctions.SORT_NAMES.single()
            is JoinSegmentAst -> DslFunctions.JOIN_NAMES.single()
            is OrEmptySegmentAst -> DslFunctions.OR_EMPTY_NAMES.single()
            else -> null
        }
    }

    private fun operatorOf(node: Any): Any? {
        return when (node) {
            is ComparisonExpressionAst -> node.operator
            is ArithmeticValueAst -> node.operator
            is ConditionAst -> node.operator
            else -> null
        }
    }

    private fun nodesOf(rule: RuleAst): List<Any> {
        val nodes = mutableListOf<Any>()
        collectExpression(expression = rule.condition, nodes = nodes)
        val actions = rule.actions + rule.elseActions + rule.notExistsActions
        actions.forEach { action ->
            action.extraction?.let { extraction -> nodes += extraction }
            action.arguments.forEach { argument -> collectLiteral(literal = argument, nodes = nodes) }
        }
        val assignments = rule.assignments + rule.elseAssignments + rule.notExistsAssignments
        assignments.forEach { assignment -> collectValue(value = assignment.expression, nodes = nodes) }
        return nodes
    }

    private fun collectExpression(expression: ExpressionAst, nodes: MutableList<Any>) {
        nodes += expression
        when (expression) {
            is AndAst -> expression.children.forEach { child -> collectExpression(expression = child, nodes = nodes) }
            is OrAst -> expression.children.forEach { child -> collectExpression(expression = child, nodes = nodes) }
            is NotAst -> collectExpression(expression = expression.child, nodes = nodes)
            is ConditionAst -> collectLiteral(literal = expression.value, nodes = nodes)
            is ComparisonExpressionAst -> {
                collectValue(value = expression.left, nodes = nodes)
                collectValue(value = expression.right, nodes = nodes)
            }
        }
    }

    private fun collectValue(value: ValueExpressionAst, nodes: MutableList<Any>) {
        nodes += value
        when (value) {
            is ArithmeticValueAst -> {
                collectValue(value = value.left, nodes = nodes)
                collectValue(value = value.right, nodes = nodes)
            }
            is FunctionCallValueAst -> value.arguments.forEach { argument ->
                collectValue(value = argument, nodes = nodes)
            }
            is FieldAccessAst -> value.path.forEach { segment -> collectSegment(segment = segment, nodes = nodes) }
            is LiteralValueAst -> collectLiteral(literal = value.literal, nodes = nodes)
            is VariableRefAst -> Unit
        }
    }

    private fun collectSegment(segment: PathSegmentAst, nodes: MutableList<Any>) {
        nodes += segment
        when (segment) {
            is FilterSegmentAst -> collectExpression(expression = segment.expression, nodes = nodes)
            is JoinSegmentAst -> segment.sources.forEach { source ->
                nodes += source
                collectValue(value = source.path, nodes = nodes)
            }
            is FieldSegmentAst, is OrEmptySegmentAst, is SliceSegmentAst, is SortSegmentAst -> Unit
        }
    }

    private fun collectLiteral(literal: LiteralAst, nodes: MutableList<Any>) {
        nodes += literal
        when (literal) {
            is ListLiteral -> literal.items.forEach { item -> collectLiteral(literal = item, nodes = nodes) }
            is BetweenLiteral, is BooleanLiteral, is ExtractionRefLiteral, is NumberLiteral, is StringLiteral,
            is VariableRefLiteral -> Unit
        }
    }
}
