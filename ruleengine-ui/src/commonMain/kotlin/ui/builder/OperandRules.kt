package ui.builder

import ruleengine.evaluator.compiled.AggregateFunctionName
import ruleengine.evaluator.compiled.DslFunctions
import ruleengine.evaluator.compiled.FunctionResultKind
import ui.builder.model.BuilderFilter
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathStep
import ui.builder.model.BuilderTerm
import ui.builder.model.LiteralKind
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.CatalogFieldInfo
import ui.builder.model.catalog.fieldAtPath
import ui.builder.model.catalog.scalarPaths
import ui.builder.model.firstPath
import ui.builder.model.join
import ui.builder.model.names
import ui.builder.model.writtenKind


/**
 * The rules that decide which operand kinds a comparison row may offer, and which comparison
 * operators go with them.
 *
 * Aggregates and arithmetic are numeric-only in the engine, so they are offered only when the other
 * side of the comparison can be numeric. A side whose type cannot be determined — an undeclared path,
 * or an empty literal — counts as "possibly numeric": the engine's validator has the last word, and
 * hiding the option would block legitimate rules over undeclared collections.
 */
object OperandRules {

    /** The operand kinds a chip can switch between. */
    enum class OperandKind(val badge: String, val label: String) {
        FIELD(badge = "◇", label = "Field"),
        VALUE(badge = "#", label = "Value"),
        AGGREGATE(badge = "Σ", label = "Aggregate"),
        CALCULATION(badge = "±", label = "Calculation"),
        FUNCTION(badge = "ƒ", label = "Function"),

        /** A [BuilderOperand.Raw]: shown, never offered — nothing can be switched *to* code-only text. */
        CODE(badge = "</>", label = "Code only"),
    }

    fun kindOf(operand: BuilderOperand): OperandKind = when (operand) {
        is BuilderOperand.FieldRef -> OperandKind.FIELD
        // A list is a value the author types, not a kind the menu offers: there is no operand to
        // build one *from*, and the membership editor is what produces it.
        is BuilderOperand.Literal, is BuilderOperand.ListLiteral -> OperandKind.VALUE
        is BuilderOperand.Aggregate -> OperandKind.AGGREGATE
        is BuilderOperand.Calc -> OperandKind.CALCULATION
        is BuilderOperand.Call -> OperandKind.FUNCTION
        is BuilderOperand.Raw -> OperandKind.CODE
    }

    /**
     * Kinds selectable for one side, given the operand on the [other] side.
     * Computed kinds appear only when a numeric comparison is possible.
     */
    fun availableKinds(other: BuilderOperand, fields: BuilderCatalog): List<OperandKind> {
        val base = listOf(OperandKind.FIELD, OperandKind.VALUE)
        return if (canBeNumeric(operand = other, fields = fields)) {
            base + OperandKind.AGGREGATE + OperandKind.CALCULATION + OperandKind.FUNCTION
        } else {
            base
        }
    }

    /** True unless the operand is definitely non-numeric. */
    fun canBeNumeric(operand: BuilderOperand, fields: BuilderCatalog): Boolean = when (operand) {
        is BuilderOperand.Aggregate, is BuilderOperand.Calc -> true
        // A whole list is only ever tested for membership, never ordered against a number.
        is BuilderOperand.ListLiteral -> false
        // A boolean predicate is compared against `true`, not against a number, so it is the one
        // call that must not pull the numeric operator set onto the other side.
        is BuilderOperand.Call -> if (isDefault(call = operand)) {
            operand.args.all { arg -> canBeNumeric(operand = arg, fields = fields) }
        } else {
            resultKind(operand = operand) != FunctionResultKind.BOOLEAN
        }
        // A read text stays text, whatever it looks like.
        is BuilderOperand.Literal -> operand.writtenKind != LiteralKind.TEXT && (
            operand.kind == LiteralKind.NUMBER ||
                operand.text.isBlank() ||
                OperandText.readsAsNumber(text = operand.text)
            )
        is BuilderOperand.FieldRef -> {
            val leaf = fieldAt(fields = fields, path = operand.path)
            // An undeclared path cannot be ruled out, so it stays eligible.
            leaf == null || OperatorOptions.isNumericType(fieldType = leaf.type) ||
                OperatorOptions.isStructureType(fieldType = leaf.type)
        }
        // Raw text is not typed here, so it cannot be ruled out either.
        is BuilderOperand.Raw -> true
    }

    /** True when the operand is certainly numeric, which drives the operator list. */
    private fun isDefinitelyNumeric(operand: BuilderOperand, fields: BuilderCatalog): Boolean =
        when (operand) {
            is BuilderOperand.Aggregate, is BuilderOperand.Calc -> true
            is BuilderOperand.Call -> if (isDefault(call = operand)) {
                operand.args.any { arg -> isDefinitelyNumeric(operand = arg, fields = fields) }
            } else {
                resultKind(operand = operand) == FunctionResultKind.NUMERIC
            }
            is BuilderOperand.ListLiteral -> false
            is BuilderOperand.Literal -> operand.writtenKind != LiteralKind.TEXT &&
                (operand.kind == LiteralKind.NUMBER || OperandText.readsAsNumber(text = operand.text))
            is BuilderOperand.FieldRef -> fieldAt(fields = fields, path = operand.path)
                // An untyped variable counts as numeric so the row still offers ordering
                // comparisons; the engine places no type restriction on one either.
                ?.let {
                    OperatorOptions.isNumericType(fieldType = it.type) ||
                        OperatorOptions.isVariableType(fieldType = it.type)
                } ?: false
            is BuilderOperand.Raw -> false
        }

    /**
     * Comparison operators for a row. Ordering operators are offered as soon as one side is numeric;
     * a text-only comparison is restricted to equality, matching the engine's validator.
     */
    fun operatorsFor(
        left: BuilderOperand,
        right: BuilderOperand,
        fields: BuilderCatalog,
    ): List<String> {
        // A list is only ever tested for membership, so it replaces the symbolic set rather than
        // extending it — every ordering or equality against a whole list evaluates to false.
        if (isList(operand = left, fields = fields) || isList(operand = right, fields = fields)) {
            return OperatorOptions.LIST_VARIABLE
        }
        val numeric = isDefinitelyNumeric(operand = left, fields = fields) ||
            isDefinitelyNumeric(operand = right, fields = fields)
        return OperatorOptions.comparisonOperators(numeric = numeric)
    }

    /**
     * `default(value, fallback)` has the kind of its value, and its fallback must match, so it is typed
     * from its arguments rather than from the kind the function registry declares.
     */
    private fun isDefault(call: BuilderOperand.Call): Boolean =
        AggregateFunctionName.fromName(name = call.function) == AggregateFunctionName.DEFAULT

    /** True for a path written with the `optional` keyed-source marker. */
    private fun isOptionalSource(operand: BuilderOperand): Boolean =
        (operand as? BuilderOperand.FieldRef)?.optional == true

    /** What the engine says a call evaluates to, or null for a name it does not know. */
    private fun resultKind(operand: BuilderOperand.Call): FunctionResultKind? =
        DslFunctions.resultKindOf(name = operand.function)

    /** True when the operand is a written-out list, or resolves to a variable an `add` clause builds. */
    private fun isList(operand: BuilderOperand, fields: BuilderCatalog): Boolean {
        if (operand is BuilderOperand.ListLiteral) {
            return true
        }
        val leaf = (operand as? BuilderOperand.FieldRef)
            ?.let { ref -> fieldAt(fields = fields, path = ref.path) }
            ?: return false
        return OperatorOptions.isListVariableType(fieldType = leaf.type)
    }

    /**
     * True when `ignoreCase` is meaningful for this row, i.e. both sides are textual.
     *
     * Folding case leaves a number, a boolean and a whole list untouched, so offering the toggle there
     * would be offering a checkbox that changes nothing — which reads as one that does.
     */
    fun supportsIgnoreCase(
        left: BuilderOperand,
        right: BuilderOperand,
        fields: BuilderCatalog,
    ): Boolean = !isList(operand = left, fields = fields) &&
        !isList(operand = right, fields = fields) &&
        !isDefinitelyNumeric(operand = left, fields = fields) &&
        !isDefinitelyNumeric(operand = right, fields = fields) &&
        !isBoolean(operand = left) &&
        !isBoolean(operand = right)

    /** True when the operand is certainly a boolean: a `true`/`false` literal, or a predicate. */
    private fun isBoolean(operand: BuilderOperand): Boolean = when (operand) {
        is BuilderOperand.Call -> if (isDefault(call = operand)) {
            operand.args.any { arg -> isBoolean(operand = arg) }
        } else {
            resultKind(operand = operand) == FunctionResultKind.BOOLEAN
        }
        is BuilderOperand.Literal -> operand.writtenKind != LiteralKind.TEXT &&
            (operand.text.trim() == "true" || operand.text.trim() == "false")
        else -> false
    }

    /** True when a filter with [operator] may carry `ignoreCase`. */
    fun filterSupportsIgnoreCase(operator: String): Boolean {
        return operator in OperatorOptions.COMPARISON_TEXT
    }

    /**
     * [filter] with [operator], dropping `ignoreCase` where the engine rejects it.
     *
     * Only `==` and `!=` compile a filter as a comparison; every other operator takes the named form,
     * which refuses `ignoreCase`. Keeping the flag across the switch would write a rule that does not
     * compile.
     */
    fun withFilterOperator(filter: BuilderFilter, operator: String): BuilderFilter {
        return filter.copy(
            operator = operator,
            ignoreCase = filter.ignoreCase && filterSupportsIgnoreCase(operator = operator),
        )
    }

    /**
     * A sensible starting operand when the user switches a side to [kind].
     *
     * Aggregates default to `count` over the first declared collection, because that is the one
     * aggregate that is valid for any element type.
     */
    fun defaultOperand(
        kind: OperandKind,
        fields: BuilderCatalog,
        previous: BuilderOperand,
    ): BuilderOperand = when (kind) {
        // Carries the previous operand's path through, so switching a side's kind is reversible:
        // `customer.tier` → Aggregate → Field gives `customer.tier` back rather than a default. This
        // used to return the first schema field regardless, which meant one mis-click silently
        // replaced the author's field — the same quiet loss as the conversion button this supports.
        OperandKind.FIELD -> BuilderOperand.FieldRef(
            path = previous.firstPath
                ?: listOf(BuilderPathStep(name = fields.firstOrNull()?.id ?: "")),
            // An `optional` keyed source keeps its marker, or the next rewrite drops it from the file.
            optional = isOptionalSource(operand = previous),
        )

        // A literal keeps what was typed when there was a literal to keep.
        OperandKind.VALUE -> previous as? BuilderOperand.Literal
            ?: BuilderOperand.Literal(text = "")

        OperandKind.AGGREGATE -> BuilderOperand.Aggregate(
            function = "count",
            path = previous.firstPath ?: listOf(BuilderPathStep(name = firstCollectionName(fields = fields))),
        )

        // `abs` over the previous operand: the one call that is meaningful whatever was there
        // before, and the only one that needs no second argument the author has yet to fill in.
        OperandKind.FUNCTION -> BuilderOperand.Call(
            function = "abs",
            args = listOf(previous.takeUnless { it is BuilderOperand.Call } ?: BuilderOperand.Literal(
                text = "0",
                kind = LiteralKind.NUMBER,
            )),
        )

        OperandKind.CALCULATION -> BuilderOperand.Calc(
            terms = listOf(
                BuilderTerm(operator = "", operand = previous.takeUnless { it is BuilderOperand.Calc }
                    ?: BuilderOperand.Literal(text = "0", kind = LiteralKind.NUMBER)),
                BuilderTerm(operator = "*", operand = BuilderOperand.Literal(text = "1", kind = LiteralKind.NUMBER)),
            ),
        )

        OperandKind.CODE -> previous
    }

    /** The first declared collection, else the first field: what a new aggregate counts. */
    private fun firstCollectionName(fields: BuilderCatalog): String {
        return fields.firstOrNull { OperatorOptions.isStructureType(fieldType = it.type) }?.id
            ?: fields.firstOrNull()?.id
            ?: ""
    }

    /**
     * The definition [path] points at, or null when it is not fully declared. A path starting with a join reads
     * its rows: the key, typed as the first input's collection declares it, and one number per input.
     */
    fun fieldAt(fields: BuilderCatalog, path: List<BuilderPathStep>): CatalogFieldInfo? {
        val join = path.firstOrNull()?.join ?: return fields.fieldAtPath(segments = path.names)
        val keyPath = join.inputs.first().source.path.names.dropLast(n = 1) + join.key
        val rows = CatalogFieldInfo(
            id = "",
            type = "collection",
            nestedFields = listOf(
                CatalogFieldInfo(id = join.key, type = fields.fieldAtPath(segments = keyPath)?.type ?: "text"),
            ) + join.inputs.map { input -> CatalogFieldInfo(id = input.alias, type = "decimal") },
        )
        return listOf(rows).fieldAtPath(segments = path.names)
    }

    /**
     * Fields offered for the segment at [depth] of a path, i.e. the members of the structure the
     * preceding segments point at. The first segment lists the schema's top-level fields.
     */
    fun segmentOptions(
        fields: BuilderCatalog,
        path: List<BuilderPathStep>,
        depth: Int,
    ): List<CatalogFieldInfo> =
        if (depth == 0) fields else fieldAt(fields = fields, path = path.take(n = depth))?.nestedFields.orEmpty()

    /** True when a further segment can be appended, i.e. the current leaf is a declared structure. */
    fun canAppendSegment(fields: BuilderCatalog, path: List<BuilderPathStep>): Boolean {
        val leaf = fieldAt(fields = fields, path = path) ?: return false
        return OperatorOptions.isStructureType(fieldType = leaf.type) && leaf.nestedFields.isNotEmpty()
    }

    /**
     * True when the segment at [depth] holds elements that can be put in order.
     *
     * Read off the segment's own declared type rather than off whether it has members, because a
     * `string_set` has none and is exactly the case the two-argument `sortBy` exists for.
     */
    fun canSort(fields: BuilderCatalog, path: List<BuilderPathStep>, depth: Int): Boolean {
        val segment = fieldAt(fields = fields, path = path.take(n = depth + 1)) ?: return false
        return OperatorOptions.isOrderableType(fieldType = segment.type)
    }

    /**
     * Members available to a filter on the segment at [depth].
     *
     * A member reachable through a nested object is offered by its dotted path, because the engine
     * resolves the filter against the element and walks that path — `parcels[origin.hub == "HAM"]`.
     * Collection members are left out: projecting one yields many values, which a single
     * `field op value` row has nothing to compare against.
     */
    fun filterFieldOptions(
        fields: BuilderCatalog,
        path: List<BuilderPathStep>,
        depth: Int,
    ): List<CatalogFieldInfo> = fieldAt(fields = fields, path = path.take(n = depth + 1))
        ?.nestedFields?.scalarPaths()
        ?: emptyList()

    /**
     * The catalog a filter's *operands* resolve against, as opposed to the flat member list
     * [filterFieldOptions] offers the left side's dropdown.
     *
     * The element's members come first and the document's fields behind them, which is both halves of
     * what the engine does: `ValueExpressionCompiler.elementSchema` overlays the two so a predicate
     * can name a document-level field — `invoices[customerId in priorityCustomerIds]` — and
     * `ElementRuleContext` lets the element win for a name they share. Element-first ordering is what
     * produces that shadowing here, since [fieldAtPath] takes the first match by id.
     *
     * Nested rather than flattened, so a chip can walk into an object member the way it can anywhere
     * else.
     *
     * Carries **no alias index**: an alias declared on a field inside a `collection` can never be used
     * on its own (`FieldPathResolution.CrossesCollection`), so there is no bare alias for a filter's
     * operands to resolve. A member's own alias still matches, at its own level, like anywhere else.
     */
    fun filterCatalog(
        fields: BuilderCatalog,
        path: List<BuilderPathStep>,
        depth: Int,
    ): BuilderCatalog {
        // An undeclared segment has no members to overlay, but the document half is still there and a
        // predicate may name it. Falling back to it keeps a filter on an undeclared collection editable,
        // which is the same permissiveness the engine applies to an undeclared root.
        val members = fieldAt(fields = fields, path = path.take(n = depth + 1))?.nestedFields
            ?: return fields
        // Shadowing compares both spellings: a document field the element also declares is hidden
        // whether the rule names it by id or by alias, which is what `ElementRuleContext` does.
        val shadowed = buildSet {
            for (member in members) {
                add(member.id)
                member.alias?.let(::add)
            }
        }
        return BuilderCatalog.of(
            fields = members + fields.filterNot { field ->
                field.id in shadowed || field.alias?.let { alias -> alias in shadowed } == true
            },
        )
    }
}
