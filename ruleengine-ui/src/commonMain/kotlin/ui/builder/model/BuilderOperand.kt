package ui.builder.model

import ui.builder.OperandText

/**
 * One side of a comparison in Builder mode — the visual counterpart of the engine's
 * `ValueExpressionAst`.
 *
 * Operand trees are treated as immutable values: an edit replaces the whole operand rather than
 * mutating a node in place. That keeps Compose state to a single `mutableStateOf` per side instead of
 * one observable per nested field.
 *
 * Everything here is string-based because `commonMain` cannot see the JVM-only engine AST; the
 * conversion lives in `RuleAstToBuilderMapper` (AST → operand) and [BuilderToRuleDsl] (operand → text).
 */
sealed interface BuilderOperand {

    /**
     * A field path, e.g. `amount`, `customer.country`, or `orders[status == "paid"].total`.
     *
     * Uses the same [BuilderPathStep] list as [Aggregate] so plain and filtered paths render through
     * one code path at any depth. Use [field] for the common single-segment case.
     */
    data class FieldRef(
        val path: List<BuilderPathStep>,
        /** Written with the `optional` marker as a `sumByKey` source; kept so the text survives an edit. */
        val optional: Boolean = false,
    ) : BuilderOperand

    /**
     * A literal value. [kind] decides how the DSL renders it — the kind it was read with, or one the
     * Builder fixed. Null means it was typed into the Builder: it is then written by [valueType], the
     * declared type of the field on the other side (see `OperandText.typedKind`), kept current as that
     * side changes; with no type it is quoted unless it reads as a number, a boolean or a variable read.
     */
    data class Literal(
        val text: String,
        val kind: LiteralKind? = null,
        val valueType: String? = null,
    ) : BuilderOperand

    /**
     * A written-out list, e.g. `["fragile", "liquid"]`.
     *
     * Only ever the right side of a membership test — `in`, `containsAny`, `containsAll` — since
     * every ordering or equality against a whole list evaluates to false. Each item is written the way
     * a single [Literal] is: by its [itemKinds] entry, or by [itemType] when it has none.
     *
     * [readItems] are the items as read from the rule text, with their kinds; empty for a list typed into
     * the Builder. They ride along unchanged when an editor copies the list with new [items], which is
     * what lets an untouched item keep its kind without the editor knowing about kinds.
     */
    data class ListLiteral(
        val items: List<String>,
        val readItems: List<Literal> = emptyList(),
        /** The schema type a typed item is written by, as [Literal.valueType]; null when unknown. */
        val itemType: String? = null,
    ) : BuilderOperand

    /**
     * An aggregate function over a path, e.g. `sum(orders[status == "paid"].items.price)`.
     *
     * [path] holds one entry per path segment, so depth is unbounded — a two-segment and a
     * six-segment path use the same shape, as in [FieldRef].
     */
    data class Aggregate(
        val function: String,
        val path: List<BuilderPathStep>,
    ) : BuilderOperand

    /**
     * An arithmetic chain, e.g. `sum(...) * 0.03`.
     *
     * Kept as a flat term list rather than a tree: the first term's [BuilderTerm.operator] is empty
     * and every later term carries the operator that joins it to the running result. Nested
     * parenthesised sub-expressions are represented by a [Calc] term with [parenthesized] set.
     */
    data class Calc(
        val terms: List<BuilderTerm>,
        val parenthesized: Boolean = false,
    ) : BuilderOperand

    /**
     * Any other function call, e.g. `daysBetween(registeredAt, reviewDate)` or
     * `sumByKey("month", sales.amount, refunds.amount)`.
     *
     * Separate from [Aggregate] rather than replacing it: an aggregate is one function over one
     * path, which is what the aggregate picker and its breadcrumb are built around, and keeping it
     * means every rule written before this form renders byte-identically.
     *
     * [args] are operands in their own right, so an argument may itself be a path, a literal, an
     * aggregate, a calculation or another call — `abs(sum(a) - sum(b))` is a call around a
     * calculation around two aggregates.
     */
    data class Call(
        val function: String,
        val args: List<BuilderOperand>,
    ) : BuilderOperand

    /**
     * A part the Builder cannot edit, kept as its exact DSL text, e.g. a `joinByKey(...)` path or a filter
     * with `and` inside it.
     *
     * Read-only: the generator writes [dsl] back unchanged and the selection never steps into it, so the
     * rest of the rule stays editable without the Builder rewriting what it does not understand.
     * [reason] names the construct for the inspector.
     */
    data class Raw(val dsl: String, val reason: String) : BuilderOperand
}

/**
 * The path of an operand that has one, or null.
 *
 * [BuilderOperand.FieldRef] and [BuilderOperand.Aggregate] are the two kinds built around a path, and
 * both use the same [BuilderPathStep] list. Reading them through one accessor is what lets the
 * selection walk address a path segment without caring which of the two it sits under.
 */
val BuilderOperand.pathOrNull: List<BuilderPathStep>?
    get() {
        return when (this) {
            is BuilderOperand.FieldRef -> path
            is BuilderOperand.Aggregate -> path
            else -> null
        }
    }

/**
 * The first path found anywhere in an operand tree, or null.
 *
 * Deeper than [pathOrNull], which looks only at the operand itself. This is what makes switching a
 * side's kind reversible: `abs(sum(invoices.amount) - sum(payments.amount))` switched to Field must
 * come back as `invoices.amount`, not as whatever the schema happens to declare first. Without it one
 * mis-click silently replaced the author's field.
 *
 * Depth-first and left-to-right, so it returns the path the author would read first.
 */
val BuilderOperand.firstPath: List<BuilderPathStep>?
    get() {
        pathOrNull?.let { path -> return path }
        return when (this) {
            is BuilderOperand.Call -> args.firstNotNullOfOrNull { arg -> arg.firstPath }
            is BuilderOperand.Calc -> terms.firstNotNullOfOrNull { term -> term.operand.firstPath }
            else -> null
        }
    }

/** True when a [BuilderOperand.Raw] sits anywhere inside this operand, filters included. */
val BuilderOperand.containsRaw: Boolean
    get() {
        return when (this) {
            is BuilderOperand.Raw -> true
            is BuilderOperand.Call -> args.any { arg -> arg.containsRaw }
            is BuilderOperand.Calc -> terms.any { term -> term.operand.containsRaw }
            is BuilderOperand.FieldRef, is BuilderOperand.Aggregate -> pathOrNull.orEmpty().any { step ->
                step.filters.any { filter ->
                    filter.comparisons().values.any { comparison ->
                        comparison.left.containsRaw || comparison.right.containsRaw
                    }
                }
            }
            is BuilderOperand.Literal, is BuilderOperand.ListLiteral -> false
        }
    }

/** The kind of each of [BuilderOperand.ListLiteral.items], as [kindsAsRead] finds it. */
val BuilderOperand.ListLiteral.itemKinds: List<LiteralKind?>
    get() {
        return kindsAsRead(items = items, read = readItems)
    }

/** The kind this literal is written with: its own, or the one its [BuilderOperand.Literal.valueType] gives it. */
val BuilderOperand.Literal.writtenKind: LiteralKind?
    get() {
        return kind ?: OperandText.typedKind(text = text, type = valueType)
    }

/**
 * [this] with [type] as the type its typed values are written by — the declared type of the field on
 * the other side of a comparison or filter. Read values keep their kind; other operands are unchanged.
 */
fun BuilderOperand.typedAgainst(type: String?): BuilderOperand {
    return when (this) {
        is BuilderOperand.Literal -> copy(valueType = type)
        is BuilderOperand.ListLiteral -> copy(itemType = type)
        else -> this
    }
}

/**
 * The kind each of [items] was read with, or null for an item typed or edited in the Builder.
 *
 * Matched by text, not by position, so removing or adding an item keeps the kinds of the others: the
 * n-th occurrence of a text takes the kind of the n-th read item with that text.
 *
 * shortcut: one text read with two kinds (`["100", 100]`) can swap kinds when an earlier duplicate is
 * removed; track per-item identity in the list editors if such lists ever matter.
 */
fun kindsAsRead(items: List<String>, read: List<BuilderOperand.Literal>): List<LiteralKind?> {
    val unmatched = read.toMutableList()
    return items.map { item ->
        val index = unmatched.indexOfFirst { literal -> literal.text == item }
        if (index < 0) null else unmatched.removeAt(index).kind
    }
}

/** Replaces the path of an operand that has one; returns the operand unchanged when it has none. */
fun BuilderOperand.withPath(path: List<BuilderPathStep>): BuilderOperand {
    return when (this) {
        is BuilderOperand.FieldRef -> copy(path = path)
        is BuilderOperand.Aggregate -> copy(path = path)
        else -> this
    }
}

/** Builds a single-segment, unfiltered field reference. */
fun fieldOperand(name: String): BuilderOperand.FieldRef =
    BuilderOperand.FieldRef(path = listOf(BuilderPathStep(name = name)))

/** Builds a path operand from dotted names, e.g. `orders.items.price`. */
fun pathOperand(dotted: String): BuilderOperand.FieldRef =
    BuilderOperand.FieldRef(path = dotted.split(".").map { BuilderPathStep(name = it) })
