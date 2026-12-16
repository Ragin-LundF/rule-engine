package ui.builder

import ruleengine.compiler.Validator
import ruleengine.core.analysis.VariableUsage
import ruleengine.core.domain.dto.RuleBranch
import ruleengine.core.errors.Severity
import ruleengine.dsl.ast.rule.RuleAst
import ruleengine.dsl.parser.Parser
import ruleengine.schema.ActionSchemaLoader
import ruleengine.schema.FieldSchemaLoader
import ui.builder.board.ribbon.RibbonModel
import ui.builder.model.BuilderFilter
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathDecoration
import ui.builder.model.BuilderPathStep
import ui.builder.model.BuilderRule
import ui.builder.model.comparisons
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableBuilderComparison
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.pathOrNull
import ui.workbench.model.catalog.CatalogRule
import ui.workbench.model.catalog.RuleTreeFile
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Runs every rule of the synthetic construct corpus through the Builder: parse → map → generate →
 * parse, and demands the identical [RuleAst]. Each rule's ribbon card must also read and set exactly what
 * core's [VariableUsage] reports.
 *
 * The Builder writes the whole rule block back on every visual edit, so anything the mapper drops or
 * changes is changed on disk. Each file of the corpus validates on its own (variables are set and read
 * within one file), which is why validation runs per file in declaration order.
 *
 * A new DSL construct gets a corpus rule here once it round-trips. The corpus is synthetic: never copy
 * names, message keys or fields from real rule sets into it.
 */
class CorpusRoundTripTest {

    private val corpusDir: Path = Path.of("src/jvmTest/resources/corpus")
    private val schema = FieldSchemaLoader.load(path = corpusDir.resolve("schema.yaml"))
    private val actions = ActionSchemaLoader.load(path = corpusDir.resolve("actions.yaml"))

    @Test
    fun `every corpus rule round-trips through the builder with an identical AST`() {
        val ruleFiles = Files.list(corpusDir).use { stream ->
            stream.filter { path -> path.toString().endsWith(".rule") }.sorted().toList()
        }
        assertTrue(actual = ruleFiles.isNotEmpty(), message = "The corpus holds no .rule files")

        val failures = ruleFiles.flatMap { file -> failuresOf(file = file) }

        assertTrue(actual = failures.isEmpty(), message = failures.joinToString(separator = "\n\n"))
    }

    private fun failuresOf(file: Path): List<String> {
        val originals = Parser(input = Files.readString(file)).parseRules()
        if (originals.isEmpty()) {
            return listOf("${file.fileName}: holds no rules")
        }

        val failures = mutableListOf<String>()
        val regenerated = originals.mapNotNull { original ->
            roundTrip(original = original).onFailure { error ->
                failures += "${file.fileName} / ${original.id}: ${error.message}"
            }.getOrNull()
        }

        val errors = Validator.validate(asts = regenerated, schema = schema, actions = actions)
            .diagnostics.filter { diagnostic -> diagnostic.severity == Severity.ERROR }
        errors.forEach { error -> failures += "${file.fileName}: generated DSL does not validate: ${error.message}" }
        return failures
    }

    private fun roundTrip(original: RuleAst): Result<RuleAst> {
        return runCatching {
            val builderRule = RuleAstToBuilderMapper.map(rule = original)
            if (builderRule is BuilderRule.Unsupported) {
                error("locked: ${builderRule.reason}")
            }
            val state = BuilderEditorState.fromBuilderRule(rule = builderRule)
            val rawJoins = codeOnlyJoins(state = state)
            check(value = rawJoins.isEmpty()) { "joins kept code only: $rawJoins" }
            val generated = checkNotNull(value = BuilderToRuleDsl.generate(state = state)) { "generated no DSL" }
            val reparsed = Parser(input = generated).parseRules().single()
            check(value = reparsed == original) { "AST changed.\nGenerated:\n$generated" }
            checkCardFlow(original = original, builderRule = builderRule)
            reparsed
        }
    }

    /** Every join the Builder keeps as raw text: every join of the corpus must map to its own model. */
    private fun codeOnlyJoins(state: BuilderEditorState): List<String> {
        val rows = allComparisons(nodes = state.conditionNodes).flatMap { row -> listOf(row.left, row.right) }
        val values = RuleBranch.entries.flatMap { branch -> state.variablesOf(branch = branch) }
            .map { variable -> variable.expression }
        // An action's arguments are held as text, so a join there is code only.
        val arguments = RuleBranch.entries.flatMap { branch -> state.actionsOf(branch = branch) }
            .flatMap { action -> action.arguments }
        return ((rows + values).flatMap { operand -> rawTexts(operand = operand) } + arguments)
            .filter { text -> text.contains(other = "joinByKey") }
    }

    private fun allComparisons(nodes: List<MutableConditionNode>): List<MutableBuilderComparison> {
        return nodes.flatMap { node ->
            when (node) {
                is MutableConditionNode.ComparisonLeaf -> listOf(node.inner)
                is MutableConditionNode.Group -> allComparisons(nodes = node.nodes)
                is MutableConditionNode.Leaf -> emptyList()
            }
        }
    }

    private fun rawTexts(operand: BuilderOperand): List<String> {
        return when (operand) {
            is BuilderOperand.Raw -> listOf(operand.dsl)
            is BuilderOperand.Call -> operand.args.flatMap { arg -> rawTexts(operand = arg) }
            is BuilderOperand.Calc -> operand.terms.flatMap { term -> rawTexts(operand = term.operand) }
            is BuilderOperand.FieldRef, is BuilderOperand.Aggregate ->
                filterRawTexts(path = operand.pathOrNull.orEmpty())

            is BuilderOperand.Literal, is BuilderOperand.ListLiteral -> emptyList()
        }
    }

    /** The raw texts in the filters of [path], a join's inputs included. */
    private fun filterRawTexts(path: List<BuilderPathStep>): List<String> {
        return path.flatMap { step ->
            step.decorations.flatMap { decoration ->
                when (decoration) {
                    is BuilderPathDecoration.Filter -> filterRawTexts(filter = decoration.filter)
                    is BuilderPathDecoration.Join ->
                        decoration.inputs.flatMap { input -> rawTexts(operand = input.source) }

                    else -> emptyList()
                }
            }
        }
    }

    private fun filterRawTexts(filter: BuilderFilter): List<String> {
        return filter.comparisons().flatMap { (_, comparison) ->
            rawTexts(operand = comparison.left) + rawTexts(operand = comparison.right)
        }
    }

    private fun checkCardFlow(original: RuleAst, builderRule: BuilderRule) {
        val files = listOf(RuleTreeFile(relativePath = "corpus", rules = listOf(CatalogRule(id = original.id))))
        val card = RibbonModel.groups(files = files, rules = listOf(builderRule)).single().cards.single()
        val expectedReads = VariableUsage.readsOf(rule = original).toList()
        val expectedSets = VariableUsage.writesOf(rule = original).toList()
        check(value = card.reads == expectedReads) { "card reads ${card.reads}, core reads $expectedReads" }
        check(value = card.sets == expectedSets) { "card sets ${card.sets}, core writes $expectedSets" }
    }
}
