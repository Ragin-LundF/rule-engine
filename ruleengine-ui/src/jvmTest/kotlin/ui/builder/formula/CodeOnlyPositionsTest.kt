package ui.builder.formula

import ruleengine.dsl.parser.Parser
import ui.builder.FormulaParser
import ui.builder.RuleAstToBuilderMapper
import ui.builder.model.BuilderConditionNode
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderRule
import ui.builder.model.LiteralKind
import ui.builder.model.filters
import ui.builder.model.pathOrNull
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every code-only part the outline offers as a chip must accept its own unchanged text (T5.9 review F1, F2):
 * read back in its position, it is the same part. Parts come from the corpus plus the positions it lacks.
 */
class CodeOnlyPositionsTest {

    private val corpusDir: Path = Path.of("src/jvmTest/resources/corpus")

    /** Positions the corpus has no code-only part in. */
    private val extraRules = listOf(
        // A keyed-sum source carries `optional`, which only a source may.
        """
        rule "x-optional-source" {
          when
            min(sumByKey("week", buys.cost, optional backs[grade in [["a"], "b"]].cost)) > 0
          then
            flag "hit"
        }
        """,
        // A code-only part as the right side of a filter.
        """
        rule "x-filter-side" {
          when
            count(buys[cost > sum(backs[grade in [["a"], "b"]].cost)]) > 0
          then
            flag "hit"
        }
        """,
        // List action arguments, in both branches (the validator refuses them, so the corpus has none).
        """
        rule "x-list-arguments" {
          when
            grade == [["a"], "b"]
          then
            mark ["a", 1, true]
          else
            mark [["b"]]
        }
        """,
        // A join whose inputs are filtered, and code only as a `set` value.
        """
        rule "x-join-inputs" {
          when
            count(joinByKey("week", buy: buys[cost > 0].cost, back: backs.cost)[buy > back and buy > 1]) > 0
          then
            set tally = sum(buys[grade in [["a"], "b"]].cost)
        }
        """,
    )

    private val rules: List<BuilderRule.Supported> by lazy {
        val corpus = Files.list(corpusDir).use { stream ->
            stream.filter { path -> path.toString().endsWith(".rule") }.map { path -> path.readText() }.toList()
        }
        (corpus + extraRules.map { rule -> rule.trimIndent() })
            .flatMap { text -> Parser(input = text).parseRules() }
            .map { ast -> RuleAstToBuilderMapper.map(rule = ast) }
            .filterIsInstance<BuilderRule.Supported>()
    }

    @Test
    fun `every code-only part reads back as itself`() {
        val parts = rules.flatMap { rule -> codeOnlyParts(rule = rule) }
        assertTrue(actual = parts.any { raw -> raw.dsl.startsWith(prefix = "optional ") }, message = "$parts")

        val failures = parts.mapNotNull { raw ->
            FormulaParser.readOperand(text = raw.dsl).fold(
                onSuccess = { read -> if (read == raw) null else "${raw.dsl} read as $read" },
                onFailure = { error -> "${raw.dsl}: ${error.message}" },
            )
        }

        assertEquals(expected = emptyList(), actual = failures)
    }

    @Test
    fun `every code-only list reads back as itself in its position`() {
        val conditions = rules.flatMap { rule -> rule.conditionNodes.flatMap { node -> conditionsOf(node = node) } }
            .filter { condition -> condition.valueKind == LiteralKind.RAW }
        val arguments = rules.flatMap { rule -> rule.actions + rule.elseActions + rule.notExistsActions }
            .filter { action -> action.argumentKinds.firstOrNull() == LiteralKind.RAW }
        assertTrue(actual = conditions.size >= 2 && arguments.size >= 2, message = "$conditions $arguments")

        val failures = conditions.mapNotNull { condition ->
            val read = FormulaParser.readConditionValue(
                field = condition.field,
                operator = condition.operator,
                text = condition.value,
            )
            mismatch(text = condition.value, read = read)
        } + arguments.mapNotNull { action ->
            val text = action.arguments.first()
            mismatch(text = text, read = FormulaParser.readActionArgument(action = action.name, text = text))
        }

        assertEquals(expected = emptyList(), actual = failures)
    }

    private fun mismatch(text: String, read: Result<String>): String? {
        return read.fold(
            onSuccess = { value -> if (value == text) null else "$text read as $value" },
            onFailure = { error -> "$text: ${error.message}" },
        )
    }

    private fun conditionsOf(node: BuilderConditionNode): List<BuilderConditionNode.Condition> {
        return when (node) {
            is BuilderConditionNode.Condition -> listOf(node)
            is BuilderConditionNode.Group -> node.nodes.flatMap { child -> conditionsOf(node = child) }
            is BuilderConditionNode.Comparison -> emptyList()
        }
    }

    private fun codeOnlyParts(rule: BuilderRule.Supported): List<BuilderOperand.Raw> {
        val operands = rule.conditionNodes.flatMap { node -> operandsOf(node = node) } +
            (rule.variables + rule.elseVariables + rule.notExistsVariables).map { variable -> variable.expression }
        return operands.flatMap { operand -> rawsIn(operand = operand) }
    }

    private fun operandsOf(node: BuilderConditionNode): List<BuilderOperand> {
        return when (node) {
            is BuilderConditionNode.Comparison -> listOf(node.left, node.right)
            is BuilderConditionNode.Group -> node.nodes.flatMap { child -> operandsOf(node = child) }
            is BuilderConditionNode.Condition -> emptyList()
        }
    }

    private fun rawsIn(operand: BuilderOperand): List<BuilderOperand.Raw> {
        val inPath = operand.pathOrNull.orEmpty()
            .flatMap { step -> step.filters }
            .flatMap { filter -> rawsIn(operand = filter.left) + rawsIn(operand = filter.right) }
        return inPath + when (operand) {
            is BuilderOperand.Raw -> listOf(operand)
            is BuilderOperand.Call -> operand.args.flatMap { arg -> rawsIn(operand = arg) }
            is BuilderOperand.Calc -> operand.terms.flatMap { term -> rawsIn(operand = term.operand) }
            else -> emptyList()
        }
    }
}
