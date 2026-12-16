package ui.builder

import ruleengine.dsl.ast.ValueExpressionRenderer
import ruleengine.dsl.ast.condition.ConditionAst
import ruleengine.dsl.ast.literal.LiteralAst
import ruleengine.dsl.ast.rule.RuleAst
import ruleengine.dsl.ast.value.LiteralValueAst
import ruleengine.dsl.ast.value.ValueExpressionAst
import ruleengine.dsl.diagnostics.ParseException
import ruleengine.dsl.parser.Parser
import ui.builder.FormulaParser.VALUE_LINE
import ui.builder.FormulaParser.wrapValue
import ui.builder.formula.model.FormulaResult
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderRule

/**
 * Reads one condition, or one value (see [readOperand]), typed as text and turns it into the Builder's model.
 *
 * **No new parser.** The expression is wrapped in a synthetic rule and handed to the engine's own
 * `Parser`, then to the mappers that already exist. That is the entire implementation, and it is the
 * point: a second parser for "just conditions" would drift from the real one, and the drift would show
 * up as an expression the bar accepts and the engine rejects — which the Builder would then write to the
 * file.
 *
 * ```
 * "count(invoices) > 2"
 *   → rule "__fx" { when count(invoices) > 2 then __fx "x" }
 *   → Parser(...).parseRules().single()
 *   → RuleAstToBuilderMapper.map(...)          // the same mapper the file load uses
 *   → BuilderConditionNode
 * ```
 *
 * The synthetic rule needs a `then` block because a rule without one does not parse, and its action name
 * is deliberately unlikely: if the wrapper ever leaks into a diagnostic, `__fx` in the text says where
 * it came from.
 */
object FormulaParser {

    /** Reads [text] as a single condition. */
    fun parseCondition(text: String): FormulaResult {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return FormulaResult.Failed(message = "Type a condition, for example `amount > 100`.")
        }

        val ast = try {
            Parser(input = wrap(condition = trimmed)).parseRules().single()
        } catch (exception: ParseException) {
            return FormulaResult.Failed(message = describe(exception = exception, condition = trimmed))
        }

        val rule = RuleAstToBuilderMapper.map(rule = ast)
        if (rule !is BuilderRule.Supported) {
            val reason = (rule as? BuilderRule.Unsupported)?.reason.orEmpty()
            return FormulaResult.Failed(
                message = "That parses, but the Builder cannot show it visually: $reason",
            )
        }

        // More than one node means the text held a join — `a > 1 and b < 2`. Applying it to one row
        // would silently drop half of it, so it is refused with the reason rather than truncated.
        val node = rule.conditionNodes.singleOrNull()
            ?: return FormulaResult.Failed(
                message = "That is more than one condition. Edit one row at a time, or add rows and " +
                    "set the joins between them.",
            )

        return FormulaResult.Parsed(node = node)
    }

    /**
     * Reads [text] as one value expression — the text of a code-only part — and maps it the way the file
     * load maps it, so text the Builder can show becomes a normal operand and the rest stays code-only.
     *
     * The value is the right side of a synthetic `set`, which reports parse errors directly; an `optional`
     * keyed-sum source is read where it is legal, as a `sumByKey` source. Text that closes the value and goes
     * on writing rule (`1 else set y = 2`) still parses, so the result must be exactly the synthetic rule
     * around the value it read; otherwise it is refused, never applied in part. A `#` comment is refused
     * too: the part is written as the parser read it, which would drop the comment without a word.
     */
    fun readOperand(text: String): Result<BuilderOperand> {
        val trimmed = text.trim()
        blankOrCommented(text = trimmed, example = CODE_EXAMPLE)?.let { message -> return refusal(message = message) }
        val source = OPTIONAL_SOURCE.matchesAt(index = 0, input = trimmed)
        val prefix = if (source) "sumByKey(\"$SYNTHETIC_ID\", " else ""
        val value = if (source) "$prefix$trimmed)" else trimmed
        val rule = runCatching { Parser(input = wrapValue(value = value)).parseRules().singleOrNull() }
            .getOrElse { error ->
                return refusal(
                    message = describeValue(error = error, value = trimmed, line = VALUE_LINE, offset = prefix.length),
                )
            }
        val expression = rule?.assignments?.singleOrNull()?.expression
        if (expression == null || !isOnlyValue(rule = rule, expression = expression)) {
            return refusal(message = MORE_THAN_ONE_VALUE)
        }
        val mapped = mapValueExpression(expr = expression)
        val operand = if (source) (mapped as BuilderOperand.Call).args.last() else mapped
        // The part may be a term of a calculation, where `b + c` unbracketed would bind to its neighbours.
        return Result.success(value = (operand as? BuilderOperand.Calc)?.copy(parenthesized = true) ?: operand)
    }

    /**
     * Reads [text] as the value of the plain condition `field operator …` — a list the row cannot hold — in
     * that very position, and returns it as the parser writes it. Refused as [readOperand] refuses.
     */
    fun readConditionValue(field: String, operator: String, text: String): Result<String> {
        val prefix = "    $field $operator "
        return readLiteral(
            text = text,
            wrap = { value ->
                // Joined line by line: a runtime trimIndent would re-indent a value that spans lines.
                listOf(
                    """rule "$SYNTHETIC_ID" {""",
                    "  when",
                    "$prefix$value",
                    "  then",
                    """    $SYNTHETIC_ID "x"""",
                    "}",
                ).joinToString(separator = "\n")
            },
            line = CONDITION_LINE,
            offset = prefix.length,
            literalOf = { rule -> (rule.condition as? ConditionAst)?.value },
        )
    }

    /** Reads [text] as the single argument of [action] — a list — in that very position, as [readConditionValue]. */
    fun readActionArgument(action: String, text: String): Result<String> {
        val prefix = "    $action "
        return readLiteral(
            text = text,
            wrap = { value ->
                listOf(
                    """rule "$SYNTHETIC_ID" {""",
                    "  when",
                    "    $SYNTHETIC_ID == 1",
                    "  then",
                    "$prefix$value",
                    "}",
                ).joinToString(separator = "\n")
            },
            line = ACTION_LINE,
            offset = prefix.length,
            literalOf = { rule -> rule.actions.singleOrNull()?.arguments?.singleOrNull() },
        )
    }

    private fun readLiteral(
        text: String,
        wrap: (String) -> String,
        line: Int,
        offset: Int,
        literalOf: (RuleAst) -> LiteralAst?,
    ): Result<String> {
        val trimmed = text.trim()
        blankOrCommented(text = trimmed, example = LIST_EXAMPLE)?.let { message -> return refusal(message = message) }
        val rule = runCatching { Parser(input = wrap(trimmed)).parseRules().singleOrNull() }
            .getOrElse { error ->
                return refusal(message = describeValue(error = error, value = trimmed, line = line, offset = offset))
            }
        val rendered = rule?.let(literalOf)?.let { literal ->
            ValueExpressionRenderer.render(expr = LiteralValueAst(literal = literal))
        }
        val reread = rendered?.let { value -> runCatching { Parser(input = wrap(value)).parseRules().singleOrNull() } }
        if (rendered == null || reread?.getOrNull() != rule) {
            return refusal(message = MORE_THAN_ONE_VALUE)
        }
        return Result.success(value = rendered)
    }

    /** Why [text] cannot be read at all — empty, or holding a comment the written part would drop — or null. */
    private fun blankOrCommented(text: String, example: String): String? {
        return when {
            text.isEmpty() -> "Type the code, for example `$example`."
            hasComment(text = text) -> "A code-only part cannot keep a # comment. Remove it, or add it in Code."
            else -> null
        }
    }

    /** True when [text] holds a `#` outside its string literals. */
    private fun hasComment(text: String): Boolean {
        var inString = false
        var index = 0
        while (index < text.length) {
            val char = text[index]
            when {
                inString && char == '\\' -> index++
                char == '"' -> inString = !inString
                !inString && char == '#' -> return true
            }
            index++
        }
        return false
    }

    private fun isOnlyValue(rule: RuleAst, expression: ValueExpressionAst): Boolean {
        val rendered = ValueExpressionRenderer.render(expr = expression)
        return runCatching { Parser(input = wrapValue(value = rendered)).parseRules().singleOrNull() }
            .getOrNull() == rule
    }

    private fun <T> refusal(message: String): Result<T> {
        return Result.failure(exception = IllegalArgumentException(message))
    }

    /** The value sits alone on [VALUE_LINE], so a parse error's column is a column of the author's text. */
    private fun wrapValue(value: String): String {
        return listOf(
            """rule "$SYNTHETIC_ID" {""",
            "  when",
            "    $SYNTHETIC_ID == 1",
            "  then",
            "    set $SYNTHETIC_ID =",
            value,
            "}",
        ).joinToString(separator = "\n")
    }

    /** The author's text sits on [line] after [offset] characters of wrapper, so a column maps back to it. */
    private fun describeValue(error: Throwable, value: String, line: Int, offset: Int): String {
        val parse = error as? ParseException ?: return "Cannot read that: ${error.message}"
        val column = (parse.column - offset).takeIf { column -> parse.line == line && column in 1..value.length }
        val where = column?.let { at -> " near column $at" }.orEmpty()
        return "Cannot read that$where: ${parse.messageText}"
    }

    private fun wrap(condition: String): String {
        return """
            rule "$SYNTHETIC_ID" {
              when
                $condition
              then
                $SYNTHETIC_ID "x"
            }
        """.trimIndent()
    }

    /**
     * The parser's complaint, with the wrapper's line offset removed.
     *
     * The condition sits on line 3 of the synthetic rule, so a raw "error at line 3" would point at a
     * line the author cannot see. Only the column is reported, and only when it is inside the text they
     * typed.
     */
    private fun describe(exception: ParseException, condition: String): String {
        val column = exception.column.takeIf { value -> value in 1..condition.length }
        val where = column?.let { value -> " near column $value" }.orEmpty()
        return "Cannot read that$where: ${exception.messageText}"
    }

    /** The synthetic rule's id and action name — see the note on the object. */
    private const val SYNTHETIC_ID: String = "__fx"

    /** A valid example of a code-only part, shown when the field is empty. */
    internal const val CODE_EXAMPLE: String = "orders[paid == true and total > 10].total"

    /** `optional` and a space: the start of a keyed-sum source the author marked optional. */
    private val OPTIONAL_SOURCE = Regex(pattern = """optional\s""")

    /** A valid example of a code-only list. */
    private const val LIST_EXAMPLE: String = """[["a"], "b"]"""

    private const val MORE_THAN_ONE_VALUE = "That is more than one value. Edit the rest of the rule in Code."

    /** The line of [wrapValue]'s text that holds the value. */
    private const val VALUE_LINE: Int = 6

    /** The line of the condition, and of the action, in [readConditionValue]'s and [readActionArgument]'s rules. */
    private const val CONDITION_LINE: Int = 3
    private const val ACTION_LINE: Int = 5
}
