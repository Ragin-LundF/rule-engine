package ui.builder

import ruleengine.dsl.ast.rule.AssignmentKindAst
import ruleengine.evaluator.compiled.AggregateFunctionName
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathDecoration
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableBuilderAction
import ui.builder.model.mutable.MutableBuilderComparison
import ui.builder.model.mutable.MutableBuilderCondition
import ui.builder.model.mutable.MutableBuilderVariable
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.selection.SelectionStep


/**
 * Generates valid rule DSL text from a [BuilderEditorState].
 *
 * The canonical saved format is always DSL text; this object is the only place
 * that converts Builder state back to text. It must never be called when
 * [BuilderEditorState.isLocked] is true.
 *
 * Output format mirrors the rule DSL spec:
 * ```
 * rule "id" {
 *   description "what the rule is for"
 *   when
 *     field operator value
 *     and field operator value
 *   then
 *     action arg
 *   else
 *     action otherArg
 * }
 * ```
 *
 * The `else` block is written only when the rule has one; it is optional in the DSL and empty is not
 * a legal spelling of "absent".
 */
object BuilderToRuleDsl {

    /**
     * Generates DSL text for the given [state].
     * Returns null if the state is locked or has no conditions.
     */
    fun generate(state: BuilderEditorState): String? {
        if (state.isLocked) return null
        if (state.ruleId.isBlank()) return null

        val sb = StringBuilder()
        sb.appendLine("rule \"${OperandText.escapeText(value = state.ruleId)}\" {")

        // Emitted only when set: the clause is optional, and writing `description ""` for every
        // rule the user never described would add noise to files and defeat the validator warning.
        val description = state.description.trim()
        if (description.isNotEmpty()) {
            sb.appendLine("  description \"${escapeStringLiteral(text = description)}\"")
        }

        sb.appendLine("  when")

        renderNodes(
            nodes = state.conditionNodes,
            sb = sb,
            indent = 4,
        )

        appendBranch(
            sb = sb,
            keyword = "then",
            variables = state.variables,
            actions = state.actions,
            stop = state.stopOnThen,
        )
        // Emitted only when it has content: an empty `else` block does not parse, so a rule the author
        // has not given a false branch must not get the keyword either. Same for `not_exists`, which
        // also has to come after `else` — the parser reads the blocks in that order.
        if (state.hasElseBranch) {
            appendBranch(
                sb = sb,
                keyword = "else",
                variables = state.elseVariables,
                actions = state.elseActions,
                stop = state.stopOnElse,
            )
        }
        if (state.hasNotExistsBranch) {
            appendBranch(
                sb = sb,
                keyword = "not_exists",
                variables = state.notExistsVariables,
                actions = state.notExistsActions,
                stop = state.stopOnNotExists,
            )
        }

        sb.appendLine("}")

        return sb.toString()
    }

    private fun appendBranch(
        sb: StringBuilder,
        keyword: String,
        variables: List<MutableBuilderVariable>,
        actions: List<MutableBuilderAction>,
        stop: Boolean,
    ) {
        sb.appendLine("  $keyword")
        // Assignments first: the engine applies them before it resolves the actions, so an action
        // reading `$name` must be written after the `set` that publishes it.
        variables.forEach { variable ->
            sb.appendLine("    ${renderVariable(variable)}")
        }
        actions.forEach { action ->
            sb.appendLine("    ${renderAction(action)}")
        }
        // Always last, which the parser requires. The Builder holds it as a flag rather than a row, so
        // there is no ordering to get wrong here however the author edited the branch.
        if (stop) {
            sb.appendLine("    stop")
        }
    }

    /**
     * Makes [text] safe to place inside a double-quoted DSL string literal.
     *
     * Escaped by [OperandText.escapeText], or a description containing a quote (or ending in a
     * backslash) would terminate the literal early and corrupt the rule file.
     * Line breaks are collapsed rather than escaped: a literal may span lines, but a multi-line clause
     * makes the surrounding rule unreadable, and a description is one sentence by definition.
     */
    private fun escapeStringLiteral(text: String): String {
        return OperandText.escapeText(
            value = text.replace(regex = Regex(pattern = """\s*\R\s*"""), replacement = " "),
        )
    }

    // ── recursive node rendering ──────────────────────────────────────────────

    /**
     * The exact text [generate] writes for one leaf row, without its indent or join.
     *
     * Exists so the dock can highlight the line belonging to the selected row by matching the text
     * rather than by counting lines. Counting would need the generator to report provenance for every
     * line it writes, and would silently point at the wrong row the first time anything about the
     * layout changed. Matching the generator's own output cannot drift from it, because it *is* it.
     *
     * Returns null for a group: a group is a bracket spanning several lines, not a line.
     */
    internal fun renderRow(node: MutableConditionNode): String? {
        return when (node) {
            is MutableConditionNode.Leaf -> renderConditionLine(cond = node.inner)
            is MutableConditionNode.ComparisonLeaf -> renderComparisonLine(comparison = node.inner)
            is MutableConditionNode.Group -> null
        }
    }

    /**
     * The condition rows as [generate] writes them, one string per line: joins, `not` and the brackets of a
     * group or of mixed `and`/`or` included. [leafText] may stand in for a row's own text, e.g. with its label.
     */
    internal fun renderConditionLines(
        nodes: List<MutableConditionNode>,
        leafText: (MutableConditionNode) -> String = ::renderLeaf,
    ): List<String> {
        val sb = StringBuilder()
        renderNodes(nodes = nodes, sb = sb, indent = 0, leafText = leafText)
        return sb.toString().trimEnd('\n').lines()
    }

    private fun renderLeaf(node: MutableConditionNode): String {
        return renderRow(node = node).orEmpty()
    }

    private fun renderNodes(
        nodes: List<MutableConditionNode>,
        sb: StringBuilder,
        indent: Int,
        leafText: (MutableConditionNode) -> String = ::renderLeaf,
    ) {
        val indentStr = " ".repeat(indent)
        val runs = andRuns(nodes = nodes, joinOf = { node -> node.joinToPrevious })
        if (runs.size > 1 && runs.any { run -> run.size > 1 }) {
            // Mixed joins (left by a join switched in Visual) are written with the brackets the parser would
            // read into them, so the text says the groups Visual shows.
            runs.forEachIndexed { index, run ->
                val joinStr = if (index == 0) "" else " or "
                val single = run.singleOrNull()
                if (single != null) {
                    renderNode(node = single, joinStr = joinStr, sb = sb, indent = indent, leafText = leafText)
                } else {
                    sb.append("$indentStr$joinStr(\n")
                    renderNodes(nodes = run, sb = sb, indent = indent + 4, leafText = leafText)
                    sb.appendLine("$indentStr)")
                }
            }
            return
        }
        nodes.forEachIndexed { index, node ->
            val joinStr = if (index == 0) "" else " ${node.joinToPrevious.ifBlank { "and" }} "
            renderNode(node = node, joinStr = joinStr, sb = sb, indent = indent, leafText = leafText)
        }
    }

    private fun renderNode(
        node: MutableConditionNode,
        joinStr: String,
        sb: StringBuilder,
        indent: Int,
        leafText: (MutableConditionNode) -> String,
    ) {
        val indentStr = " ".repeat(indent)
        val notStr = if (node.negated) "not " else ""
        when (node) {
            is MutableConditionNode.Leaf, is MutableConditionNode.ComparisonLeaf -> {
                sb.append("$indentStr$joinStr$notStr${leafText(node)}\n")
            }
            is MutableConditionNode.Group -> {
                sb.append("$indentStr$joinStr$notStr(\n")
                renderNodes(
                    nodes = node.nodes.toList(),
                    sb = sb,
                    indent = indent + 4,
                    leafText = leafText,
                )
                sb.appendLine("$indentStr)")
            }
        }
    }

    // ── private helpers ──────────────────────────────────────────────────────

    /** One plain condition row as DSL, without `not`; also the condition editor's preview. */
    internal fun renderConditionLine(cond: MutableBuilderCondition): String {
        val value = OperandText.conditionValueToDsl(condition = cond.toImmutable())
        return "${cond.field} ${cond.operator} $value" + ignoreCaseSuffix(ignoreCase = cond.ignoreCase)
    }

    /** One comparison row as DSL, without `not`; a bare predicate stays bare. */
    internal fun renderComparisonLine(comparison: MutableBuilderComparison): String {
        val left = OperandText.toDsl(operand = comparison.left)
        if (isBarePredicate(comparison = comparison)) {
            return left
        }
        val right = OperandText.toDsl(operand = comparison.right)
        return "$left ${comparison.operator} $right" + ignoreCaseSuffix(ignoreCase = comparison.ignoreCase)
    }

    /**
     * Where the part [steps] select sits in [renderComparisonLine]'s text, or null for the row itself (no steps)
     * and for the right side of a bare predicate, which is not written. See [OperandText.rangeOf].
     */
    internal fun rangeInRow(comparison: MutableBuilderComparison, steps: List<SelectionStep>): IntRange? {
        val side = steps.firstOrNull() ?: return null
        val inner = steps.drop(n = 1)
        return when (side) {
            SelectionStep.Left -> OperandText.rangeOf(operand = comparison.left, steps = inner)
            SelectionStep.Right -> {
                if (isBarePredicate(comparison = comparison)) return null
                val start = OperandText.toDsl(operand = comparison.left).length + comparison.operator.length + 2
                val range = OperandText.rangeOf(operand = comparison.right, steps = inner)
                (range.first + start)..(range.last + start)
            }

            else -> null
        }
    }

    /** `every(orders[paid == true]) == true` — the parser's reading of a bare predicate, written back bare. */
    internal fun isBarePredicate(comparison: MutableBuilderComparison): Boolean {
        return isBooleanCall(operand = comparison.left) &&
            comparison.operator == OperatorOptions.SYMBOL_EQUALS &&
            !comparison.ignoreCase &&
            OperandText.toDsl(operand = comparison.right) == "true"
    }

    /**
     * The parser's own rule (`BooleanCalls.isBooleanCall`): a predicate function, or `default(…)` with a boolean
     * literal or a boolean call among its arguments — only those may stand bare where a condition is expected.
     */
    private fun isBooleanCall(operand: BuilderOperand): Boolean {
        val call = operand as? BuilderOperand.Call ?: return false
        if (AggregateFunctionName.fromName(name = call.function) == AggregateFunctionName.DEFAULT) {
            return call.args.any { argument ->
                isBooleanLiteral(operand = argument) || isBooleanCall(operand = argument)
            }
        }
        return call.function in OperatorOptions.PREDICATE_FUNCTIONS
    }

    private fun isBooleanLiteral(operand: BuilderOperand): Boolean {
        val text = (operand as? BuilderOperand.Literal)?.let { literal -> OperandText.toDsl(operand = literal) }
        return text.equals(other = "true", ignoreCase = true) || text.equals(other = "false", ignoreCase = true)
    }

    private fun ignoreCaseSuffix(ignoreCase: Boolean): String {
        return if (ignoreCase) " ignoreCase" else ""
    }

    internal fun renderVariable(variable: MutableBuilderVariable): String {
        val value = OperandText.toDsl(operand = variable.expression)
        return when (variable.kind) {
            AssignmentKindAst.SET -> "set ${variable.name} = $value"
            AssignmentKindAst.ADD -> "add $value to ${variable.name}"
        }
    }

    /** Where input [index] of [join], at [steps] (from the value step) of [variable], sits in [renderVariable]. */
    internal fun joinInputRangeInVariable(
        variable: MutableBuilderVariable,
        steps: List<SelectionStep>,
        join: BuilderPathDecoration.Join,
        index: Int,
    ): IntRange {
        val prefix = when (variable.kind) {
            AssignmentKindAst.SET -> "set ${variable.name} = ".length
            AssignmentKindAst.ADD -> "add ".length
        }
        val range = OperandText.joinInputRange(
            operand = variable.expression,
            steps = steps.drop(n = 1),
            join = join,
            index = index,
        )
        return (range.first + prefix)..(range.last + prefix)
    }

    /** One action as DSL, `extract` clause included; also what the inspector and outline show. */
    internal fun renderAction(action: MutableBuilderAction): String {
        val extraction = action.extraction
        val args = renderArguments(action = action)
        val call = if (args.isBlank()) action.name else "${action.name} $args"
        if (extraction == null) {
            return call
        }
        // The pattern goes through the same escaping a description does, so a pattern holding a quote
        // or a trailing backslash still reads back exactly; a `\d` comes back as `\d`.
        return "extract ${extraction.sourceField} " +
                "regex(\"${escapeStringLiteral(text = extraction.pattern)}\", ${extraction.groupIndex}) " +
                call
    }

    /** The arguments of [action] as DSL, separated by spaces; also what the board shows. */
    internal fun renderArguments(action: MutableBuilderAction): String {
        val extraction = action.extraction
        return action.arguments.mapIndexed { index, argument ->
            val kind = action.argumentKind(index = index)
            if (kind == null && extraction != null && EXTRACTION_REF.matches(input = argument.trim())) {
                argument.trim()
            } else {
                OperandText.literalToDsl(text = argument, kind = kind, type = action.argumentType)
            }
        }.joinToString(separator = " ")
    }

    /**
     * An extraction reference, i.e. `$` followed by digits only.
     *
     * Emitted bare while [OperandText.quoteUnlessNumeric] keeps it quoted, and both are right: outside
     * an `extract` clause `$1` is a value the author means literally — a `$100` price — and inside one
     * it is the capture group, which the parser reads as a reference only when unquoted.
     */
    private val EXTRACTION_REF = Regex(pattern = """\$\d+""")
}
