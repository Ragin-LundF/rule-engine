package ui.builder

import ui.builder.OperandText.LABEL_MAX_SEGMENTS
import ui.builder.model.BuilderConditionNode
import ui.builder.model.BuilderFilter
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathDecoration
import ui.builder.model.BuilderPathStep
import ui.builder.model.LiteralKind
import ui.builder.model.asFilter
import ui.builder.model.filters
import ui.builder.model.itemKinds
import ui.builder.model.join
import ui.builder.model.namesAField
import ui.builder.model.orEmpty
import ui.builder.model.selection.SelectionStep
import ui.builder.model.slice
import ui.builder.model.sort

/**
 * Renders [BuilderOperand] trees as text.
 *
 * Two renderings, one traversal each:
 * - [toDsl] produces engine DSL and is what [BuilderToRuleDsl] writes back to the rule file.
 * - [toLabel] produces the compact, human-readable form shown on a collapsed operand chip.
 *
 * Both are folds over the operand, so a deeply nested path costs no extra code.
 */
object OperandText {

    /** Segment separator used in chip labels — visually distinct from the DSL's `.`. */
    private const val LABEL_SEPARATOR = " ▸ "

    /** Path segments shown at each end of an elided label. */
    private const val LABEL_EDGE_SEGMENTS = 1

    /** Longest path rendered in full on a chip before the middle is elided. */
    private const val LABEL_MAX_SEGMENTS = 3

    /** Between a call's arguments in the DSL. */
    private const val ARG_SEPARATOR = ", "
    private const val JOIN_OPEN = "joinByKey("

    // ── DSL ───────────────────────────────────────────────────────────────────

    fun toDsl(operand: BuilderOperand): String = when (operand) {
        is BuilderOperand.FieldRef -> optionalMarker(source = operand) + pathToDsl(path = operand.path)
        is BuilderOperand.Literal -> literalToDsl(text = operand.text, kind = operand.kind, type = operand.valueType)
        is BuilderOperand.ListLiteral ->
            listToDsl(items = operand.items, kinds = operand.itemKinds, type = operand.itemType)

        is BuilderOperand.Aggregate -> "${operand.function}(${pathToDsl(path = operand.path)})"
        is BuilderOperand.Call -> {
            val args = operand.args.joinToString(separator = ARG_SEPARATOR) { arg -> toDsl(operand = arg) }
            "${operand.function}($args)"
        }

        is BuilderOperand.Calc -> {
            val body = operand.terms.joinToString(separator = "") { term ->
                termPrefix(operator = term.operator) + toDsl(operand = term.operand)
            }
            if (operand.parenthesized) "($body)" else body
        }

        is BuilderOperand.Raw -> operand.dsl
    }

    /**
     * A literal as DSL, written the way its [kind] was read.
     *
     * A read text is quoted exactly as it was, so `"100"`, `"true"` and `"$total"` stay text. A value
     * without a kind was typed into the Builder: it is trimmed and quoted when its schema [type] holds
     * text (see [typedKind]), else it goes through [quoteUnlessNumeric], so a typed boolean or variable
     * read stays bare — quoting either would change what the comparison means.
     */
    fun literalToDsl(text: String, kind: LiteralKind?, type: String?): String {
        return when (kind ?: typedKind(text = text, type = type)) {
            LiteralKind.TEXT -> "\"${escapeText(value = if (kind == null) text.trim() else text)}\""
            LiteralKind.NUMBER, LiteralKind.BOOLEAN, LiteralKind.VARIABLE -> text.trim()
            LiteralKind.RAW -> text
            null -> quoteUnlessNumeric(value = text)
        }
    }

    /** A written-out list as DSL, each item written as [literalToDsl] writes a single value. */
    fun listToDsl(items: List<String>, kinds: List<LiteralKind?>, type: String?): String {
        val written = items.mapIndexed { index, item ->
            literalToDsl(text = item, kind = kinds.getOrNull(index), type = type)
        }
        return written.joinToString(separator = ", ", prefix = "[", postfix = "]")
    }

    /**
     * The value side of a plain condition as DSL — both `between` bounds, the list, or the single value —
     * so every place that shows a condition shows what the rule file will hold.
     */
    fun conditionValueToDsl(condition: BuilderConditionNode.Condition): String {
        return when {
            condition.valueKind == LiteralKind.RAW -> condition.value

            // Bounds carry no kind: the engine's `BetweenLiteral` keeps no quote flag.
            OperatorOptions.isBetween(operator = condition.operator) -> listOf(condition.value, condition.valueTo)
                .joinToString(separator = " ") { bound -> literalToDsl(text = bound, kind = null, type = null) }

            OperatorOptions.isList(operator = condition.operator) ->
                listToDsl(items = condition.listItems, kinds = condition.listItemKinds, type = condition.valueType)

            else -> literalToDsl(text = condition.value, kind = condition.valueKind, type = condition.valueType)
        }
    }

    /**
     * A path as DSL, applying each step's decorations in the order they were written.
     *
     * A slice wraps everything accumulated so far rather than appending to it — that is what the
     * `take(orders, 3)` spelling means, and it is why the fold carries a running string instead of
     * joining segments at the end.
     */
    fun pathToDsl(path: List<BuilderPathStep>): String {
        val builder = StringBuilder()
        path.forEach { step ->
            if (builder.isNotEmpty()) builder.append('.')
            builder.append(step.name)
            step.decorations.forEach { decoration ->
                when (decoration) {
                    is BuilderPathDecoration.Filter -> {
                        if (decoration.filter.namesAField) {
                            builder.append('[').append(filterToDsl(filter = decoration.filter)).append(']')
                        }
                    }

                    is BuilderPathDecoration.Slice -> {
                        val call = if (decoration.fromEnd) "takeLast" else "take"
                        val inner = builder.toString()
                        builder.setLength(0)
                        builder.append(call).append('(').append(inner).append(", ").append(decoration.count).append(')')
                    }

                    // Wraps what came before it, exactly as a slice does. Byte-for-byte what
                    // `Parser.parseSort` reads back — the member quoted, the direction not — because
                    // this text is re-parsed on every edit and anything it loses is lost from the file.
                    is BuilderPathDecoration.Sort -> {
                        val inner = builder.toString()
                        val member = decoration.member?.takeIf { name -> name.isNotBlank() }
                        val direction = if (decoration.descending) "desc" else "asc"
                        builder.setLength(0)
                        builder.append("sortBy(").append(inner).append(", ")
                        member?.let { name -> builder.append('"').append(name).append("\", ") }
                        builder.append(direction).append(')')
                    }

                    // Wraps what came before it, as `Parser` reads `orEmpty(fees.rows)` back.
                    is BuilderPathDecoration.OrEmpty -> {
                        val inner = builder.toString()
                        builder.setLength(0)
                        builder.append("orEmpty(").append(inner).append(')')
                    }

                    // Always first on a nameless first step, so it starts the text everything after it continues.
                    is BuilderPathDecoration.Join -> builder.append(joinToDsl(join = decoration))
                }
            }
        }
        return builder.toString()
    }

    /** `joinByKey("key", alias: source, …)` exactly as `Parser.parseJoinByKey` reads it back. */
    fun joinToDsl(join: BuilderPathDecoration.Join): String {
        return (listOf(joinKeyToDsl(join = join)) + join.inputs.map { input -> joinInputToDsl(input = input) })
            .joinToString(separator = ARG_SEPARATOR, prefix = JOIN_OPEN, postfix = ")")
    }

    private fun joinKeyToDsl(join: BuilderPathDecoration.Join): String {
        return "\"${escapeText(value = join.key)}\""
    }

    private fun joinInputToDsl(input: BuilderPathDecoration.Join.Input): String {
        return "${optionalMarker(source = input.source)}${input.alias}: ${pathToDsl(path = input.source.path)}"
    }

    /**
     * Where input [index] of [join] sits in the text of [operand] reached by [steps]: [operand]'s own text
     * starts with the join, so the range is walked from the join's opening, never searched by the input's text.
     */
    fun joinInputRange(
        operand: BuilderOperand,
        steps: List<SelectionStep>,
        join: BuilderPathDecoration.Join,
        index: Int,
    ): IntRange {
        val inOperand = rangeOf(operand = operand, steps = steps).first
        val joinStart = inOperand + toDsl(operand = reached(operand = operand, steps = steps)).indexOf(JOIN_OPEN)
        val before = join.inputs.take(n = index).sumOf { input ->
            joinInputToDsl(input = input).length + ARG_SEPARATOR.length
        }
        val start = joinStart + JOIN_OPEN.length + joinKeyToDsl(join = join).length + ARG_SEPARATOR.length + before
        return start until start + joinInputToDsl(input = join.inputs[index]).length
    }

    private fun reached(operand: BuilderOperand, steps: List<SelectionStep>): BuilderOperand {
        var current = operand
        for (step in steps) {
            current = childAt(operand = current, step = step)?.first ?: break
        }
        return current
    }

    private fun optionalMarker(source: BuilderOperand.FieldRef): String {
        return if (source.optional) "optional " else ""
    }

    /**
     * One restriction as DSL — the same three parts a comparison row writes, one level down.
     *
     * Each side goes through [toDsl], which is what keeps a membership source bare: a written-out
     * list keeps its brackets, and a field or variable name must not be quoted or it turns into a
     * text literal that can never match.
     */
    fun filterToDsl(filter: BuilderFilter): String {
        if (filter.parts.isNotEmpty()) {
            return partsToDsl(nodes = filter.parts)
        }
        val ignoreCase = if (filter.ignoreCase) " ignoreCase" else ""
        return "${toDsl(operand = filter.left)} ${filter.operator} ${toDsl(operand = filter.right)}$ignoreCase"
    }

    /**
     * A filter's parts on one line — a line break would end the path — joined as written: the parser's own
     * precedence (`and` before `or`) reads it back, and a group keeps its brackets.
     */
    fun partsToDsl(nodes: List<BuilderConditionNode>): String {
        val runs = andRuns(nodes = nodes, joinOf = { node -> node.joinToPrevious })
        if (runs.size > 1 && runs.any { run -> run.size > 1 }) {
            // Mixed joins get the brackets the parser would read into them, so the text says the groups shown.
            return runs.mapIndexed { index, run ->
                val join = if (index == 0) "" else "or "
                val text = run.singleOrNull()?.let { node -> partsToDsl(nodes = listOf(node)) }
                    ?: "(${partsToDsl(nodes = run)})"
                "$join$text"
            }.joinToString(separator = " ")
        }
        return nodes.mapIndexed { index, node ->
            val join = if (index == 0) "" else "${node.joinToPrevious.ifBlank { "and" }} "
            val not = if (node.negated) "not " else ""
            val text = when (node) {
                is BuilderConditionNode.Comparison -> filterToDsl(filter = node.asFilter())
                is BuilderConditionNode.Group -> "(${partsToDsl(nodes = node.nodes)})"
                is BuilderConditionNode.Condition ->
                    "${node.field} ${node.operator} ${conditionValueToDsl(condition = node)}" +
                        if (node.ignoreCase) " ignoreCase" else ""
            }
            "$join$not$text"
        }.joinToString(separator = " ")
    }

    // ── token ranges ──────────────────────────────────────────────────────────

    /**
     * Where the part [steps] reach sits in [toDsl]'s text of [operand], as a character range.
     *
     * Walks the layout [toDsl] writes, so a range never comes from searching the text: two identical
     * sources are two different ranges. The walk stops at a step that leads into no operand of its own (a
     * path segment, a filter) and returns the range of the operand holding it.
     */
    fun rangeOf(operand: BuilderOperand, steps: List<SelectionStep>): IntRange {
        var current = operand
        var start = 0
        for (step in steps) {
            val (child, offset) = childAt(operand = current, step = step) ?: break
            current = child
            start += offset
        }
        return start until start + toDsl(operand = current).length
    }

    /** The operand [step] leads to inside [operand], and where its text starts in [operand]'s text. */
    private fun childAt(operand: BuilderOperand, step: SelectionStep): Pair<BuilderOperand, Int>? {
        if (step is SelectionStep.Argument && operand is BuilderOperand.Call) {
            val child = operand.args.getOrNull(index = step.index) ?: return null
            val before = operand.args.take(n = step.index).sumOf { arg ->
                toDsl(operand = arg).length + ARG_SEPARATOR.length
            }
            return child to operand.function.length + 1 + before
        }
        if (step is SelectionStep.Term && operand is BuilderOperand.Calc) {
            val term = operand.terms.getOrNull(index = step.index) ?: return null
            val open = if (operand.parenthesized) 1 else 0
            val before = operand.terms.take(n = step.index).sumOf { earlier ->
                termPrefix(operator = earlier.operator).length + toDsl(operand = earlier.operand).length
            }
            return term.operand to open + before + termPrefix(operator = term.operator).length
        }
        return null
    }

    private fun termPrefix(operator: String): String {
        return if (operator.isBlank()) "" else " $operator "
    }

    // ── chip labels ───────────────────────────────────────────────────────────

    fun toLabel(operand: BuilderOperand): String = when (operand) {
        is BuilderOperand.FieldRef -> pathToLabel(path = operand.path)
        is BuilderOperand.Literal -> if (operand.text.isBlank()) "…" else toDsl(operand = operand)
        is BuilderOperand.ListLiteral -> if (operand.items.isEmpty()) "[…]" else toDsl(operand = operand)

        is BuilderOperand.Aggregate -> "${operand.function}(${pathToLabel(path = operand.path)})"
        is BuilderOperand.Call -> {
            val args = operand.args.joinToString(separator = ", ") { arg -> toLabel(operand = arg) }
            "${operand.function}($args)"
        }

        is BuilderOperand.Calc -> operand.terms.joinToString(separator = " ") { term ->
            val prefix = if (term.operator.isBlank()) "" else "${displayOperator(operator = term.operator)} "
            "$prefix${toLabel(operand = term.operand)}"
        }

        is BuilderOperand.Raw -> operand.dsl
    }

    /**
     * Names of the path segments, with the middle elided once the path grows past
     * [LABEL_MAX_SEGMENTS] so a deep path still fits on one row. Filters, orderings and slices are
     * indicated by a marker rather than spelled out — the full text is always available in the row's
     * DSL echo line.
     */
    private fun pathToLabel(path: List<BuilderPathStep>): String {
        val names = path.map { step ->
            val restricted = step.filters.any { filter -> filter.namesAField }
            val sliced = step.slice != null
            val ordered = step.sort != null
            (step.join?.let { join -> joinLabel(join = join) } ?: step.name) +
                (if (step.orEmpty) "∅" else "") +
                (if (restricted) "*" else "") +
                (if (ordered) "↕" else "") +
                (if (sliced) "⋯" else "")
        }
        val shown = if (names.size <= LABEL_MAX_SEGMENTS) {
            names
        } else {
            names.take(n = LABEL_EDGE_SEGMENTS) + "…" + names.takeLast(n = LABEL_EDGE_SEGMENTS)
        }
        return shown.joinToString(separator = LABEL_SEPARATOR)
    }

    /** A join named by its inputs, `joinByKey(online, counter)`: the inputs' paths are in the join view. */
    fun joinLabel(join: BuilderPathDecoration.Join): String {
        return join.inputs.joinToString(prefix = "joinByKey(", postfix = ")") { input -> input.alias }
    }

    /** Arithmetic symbols read better as × and ÷ in labels than as * and /. */
    private fun displayOperator(operator: String): String = when (operator) {
        "*" -> "×"
        "/" -> "÷"
        else -> operator
    }

    // ── shared quoting ────────────────────────────────────────────────────────

    /**
     * Wraps [value] in double quotes unless it is already quoted, escaping what would otherwise end the
     * literal early.
     *
     * The escaping is not optional. A value containing a `"` — a message quoting a format, a purpose text
     * with an inch mark — used to be emitted verbatim, which closed the string mid-word and made the rest
     * of the rule unparseable. Because the Builder replaces the whole rule text on every edit, that
     * corrupted the file rather than merely displaying wrongly.
     */
    private fun quote(value: String): String {
        if (isQuoted(value = value)) return value
        return "\"${escapeText(value = value)}\""
    }

    /**
     * [value] made safe inside a double-quoted DSL string; the one escaping the Builder writes.
     *
     * Every backslash is doubled, then every quote escaped (backslashes first, or the quote's own escape
     * would be doubled). Lossless, since the lexer reads `\\` as one backslash, and it keeps the spelling
     * the docs use: a pattern read from `"DE(\\d+)"` is written back byte-identical.
     */
    fun escapeText(value: String): String {
        return value
            .replace(oldValue = "\\", newValue = "\\\\")
            .replace(oldValue = "\"", newValue = "\\\"")
    }

    /**
     * The text the lexer reads from the inside of a string literal: `\\` and `\"` lose their backslash, any
     * other backslash is kept. The inverse of [escapeText].
     */
    fun unescapeText(value: String): String {
        val text = StringBuilder()
        var index = 0
        while (index < value.length) {
            val escaped = value[index] == '\\' && index + 1 < value.length && value[index + 1] in "\\\""
            if (escaped) index++
            text.append(value[index])
            index++
        }
        return text.toString()
    }

    /**
     * A number in canonical form, i.e. what the DSL writes back out as a number literal.
     *
     * Deliberately stricter than `toDoubleOrNull`, which accepts `10.`, `1e5` and `Infinity`. The
     * lexer reads `10.` as a number too, so emitting the text of `ip startsWith "10."` unquoted would
     * turn a text literal into a numeric one on the next parse.
     */
    private val CANONICAL_NUMBER = Regex(pattern = """-?\d+(\.\d+)?""")

    /**
     * A variable read, i.e. `$` followed by a name that starts with a letter or underscore.
     *
     * Deliberately excludes `$1`: an all-digit name is an extraction reference, and a value such as
     * `$100` is a currency string the author means literally. Both must stay quoted.
     */
    private val VARIABLE_REFERENCE = Regex(pattern = """\$[A-Za-z_][A-Za-z0-9_-]*""")

    /** Schema field and action argument types whose values are always text in the DSL. */
    private val TEXT_TYPES: Set<String> = setOf("text", "string_set", "date", "date_time", "string")

    /**
     * The kind a value typed into the Builder is written with, given the schema [type] it is compared
     * with or passed as (OQ-7): typed `200` on a text field is the text `"200"`.
     *
     * Null — the writer guesses through [quoteUnlessNumeric] — when the type is unknown or not text. That
     * guess already writes a number or boolean bare and quotes anything else, so a number field needs no
     * kind of its own. A `$name` stays a variable read and a value the author quoted stays as typed.
     */
    fun typedKind(text: String, type: String?): LiteralKind? {
        val trimmed = text.trim()
        val ownSpelling = VARIABLE_REFERENCE.matches(input = trimmed) || isQuoted(value = trimmed)
        return LiteralKind.TEXT.takeIf { type?.lowercase() in TEXT_TYPES && !ownSpelling }
    }

    /** Leaves numeric literals, booleans and variable reads bare; quotes everything else. */
    fun quoteUnlessNumeric(value: String): String {
        val trimmed = value.trim()
        if (isQuoted(value = trimmed)) return trimmed
        if (readsAsNumber(text = trimmed)) return trimmed
        if (trimmed == "true" || trimmed == "false") return trimmed
        if (VARIABLE_REFERENCE.matches(input = trimmed)) return trimmed
        return quote(value = trimmed)
    }

    /** True when [text] is a number the DSL writes bare; the one number test behind guessing and the UI. */
    fun readsAsNumber(text: String): Boolean {
        return CANONICAL_NUMBER.matches(input = text.trim())
    }

    /** True when [value] is wrapped in quotes; a lone `"` is not, or it would be written as an open string. */
    private fun isQuoted(value: String): Boolean {
        return value.length > 1 && value.startsWith(prefix = "\"") && value.endsWith(suffix = "\"")
    }
}
