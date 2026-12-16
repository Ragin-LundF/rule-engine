package ruleengine.core.analysis

import ruleengine.core.domain.FieldPathResolution
import ruleengine.core.domain.FieldPathResolver
import ruleengine.core.domain.dto.field.FieldDefinition
import ruleengine.core.domain.dto.field.FieldId
import ruleengine.core.domain.dto.field.FieldSchema
import ruleengine.dsl.ast.condition.AndAst
import ruleengine.dsl.ast.condition.ComparisonExpressionAst
import ruleengine.dsl.ast.condition.ConditionAst
import ruleengine.dsl.ast.condition.ExpressionAst
import ruleengine.dsl.ast.condition.NotAst
import ruleengine.dsl.ast.condition.OrAst
import ruleengine.dsl.ast.path.FieldSegmentAst
import ruleengine.dsl.ast.path.FilterSegmentAst
import ruleengine.dsl.ast.path.JoinSegmentAst
import ruleengine.dsl.ast.path.OrEmptySegmentAst
import ruleengine.dsl.ast.path.PathSegmentAst
import ruleengine.dsl.ast.path.SliceSegmentAst
import ruleengine.dsl.ast.path.SortSegmentAst
import ruleengine.dsl.ast.rule.RuleAst
import ruleengine.dsl.ast.value.ArithmeticValueAst
import ruleengine.dsl.ast.value.FieldAccessAst
import ruleengine.dsl.ast.value.FunctionCallValueAst
import ruleengine.dsl.ast.value.LiteralValueAst
import ruleengine.dsl.ast.value.ValueExpressionAst
import ruleengine.dsl.ast.value.VariableRefAst

/**
 * Which field paths a rule reads.
 *
 * The engine has no dependency index — nothing precomputes "rule X reads field Y" — so the field
 * flow view derives it by walking the AST.
 *
 * Paths inside a filter are resolved against the collection they filter, which is the only
 * non-obvious part: in `parcels[origin.hub == "HAM"]` the inner condition reads `origin.hub`
 * relative to a parcel, so the dependency is on `parcels.origin.hub`.
 *
 * Every referenced path is returned, including intermediate collection paths such as the bare
 * `parcels` in `count(parcels[damaged == true])`. Callers that only care about leaves intersect the
 * result with the schema's leaf paths.
 *
 * With a schema, names resolve the way the compiler resolves them: aliases become declared names, and
 * a name inside a filter is looked up among the collection's members first, then among the document's
 * fields — `parcels[carrier == "x"]` reads the document's `carrier` when no parcel declares one. A name
 * nothing declares stays as written and counts as the element's. Without a schema every name is
 * undeclared, so paths stay as written and a filter's names belong to its collection.
 */
object FieldUsage {

    private const val PATH_SEPARATOR = '.'
    private val NO_SCHEMA = FieldSchema(name = "", fields = emptyMap())

    /**
     * Every field path read by [rule], from its condition and from the `set` expressions of both
     * branches.
     *
     * Assignments count: `set totalWeightKg = sum(parcels.weightKg)` is a read of `parcels.weightKg`
     * as much as a condition would be, and leaving it out would drop the field from the flow view
     * exactly when a rule set moves an aggregate into a variable. Actions read no fields.
     *
     * With the document [schema], every alias is resolved to the declared path it stands for, so a rule
     * reading `tier` counts as a reader of `customer.loyaltyTier`. [scope] is a scoped entry's
     * collection: its rules run once per member, so a member's field is reported under the collection
     * (`loans.amount` for `amount`), as the document spells it.
     */
    @JvmOverloads
    fun fieldsOf(rule: RuleAst, schema: FieldSchema? = null, scope: String? = null): Set<String> {
        val document = ReadScope.of(schema = schema ?: NO_SCHEMA)
        val start = scope?.let { collection ->
            document.member(
                collectionPath = collection,
                members = document.schema.fields[FieldId(value = collection)]?.fields.orEmpty(),
                inFilter = false,
            )
        } ?: document
        val fields = mutableSetOf<String>()
        collectFromExpression(expr = rule.condition, scope = start, into = fields)
        val assignments = rule.assignments + rule.elseAssignments + rule.notExistsAssignments
        assignments.forEach { assignment ->
            collectFromValue(expr = assignment.expression, scope = start, into = fields)
        }
        return fields
    }

    private fun collectFromExpression(expr: ExpressionAst, scope: ReadScope, into: MutableSet<String>) {
        when (expr) {
            is ConditionAst -> scope.documentPath(segments = conditionSegments(field = expr.field, scope = scope))
                ?.let { path -> into += path }

            is ComparisonExpressionAst -> {
                collectFromValue(expr = expr.left, scope = scope, into = into)
                collectFromValue(expr = expr.right, scope = scope, into = into)
            }

            is NotAst -> collectFromExpression(expr = expr.child, scope = scope, into = into)
            is AndAst -> expr.children.forEach { child ->
                collectFromExpression(expr = child, scope = scope, into = into)
            }

            is OrAst -> expr.children.forEach { child ->
                collectFromExpression(expr = child, scope = scope, into = into)
            }
        }
    }

    private fun collectFromValue(expr: ValueExpressionAst, scope: ReadScope, into: MutableSet<String>) {
        when (expr) {
            is FieldAccessAst -> collectFromPath(expr = expr, scope = scope, into = into)
            is LiteralValueAst -> Unit
            // A variable is produced by another rule, not read from the input — see VariableUsage.
            is VariableRefAst -> Unit
            is FunctionCallValueAst -> expr.arguments.forEach { argument ->
                collectFromValue(expr = argument, scope = scope, into = into)
            }

            is ArithmeticValueAst -> {
                collectFromValue(expr = expr.left, scope = scope, into = into)
                collectFromValue(expr = expr.right, scope = scope, into = into)
            }
        }
    }

    /**
     * A plain condition's field, as the compiler resolves it: outside a filter a flat or dotted
     * declaration first (`FieldPathResolver.resolve`), else the path walk; inside one, as
     * `Compiler.resolveFilterMember` does — a flat member first, then one segment at a time.
     */
    private fun conditionSegments(field: String, scope: ReadScope): List<String> {
        val fields = scope.schema.fields
        if (scope.inFilter) {
            val flat = FieldPathResolver.resolveName(identifier = field, fields = fields)
            if (fields.containsKey(FieldId(value = flat))) {
                return listOf(flat)
            }
            return walkedSegments(names = field.split(PATH_SEPARATOR), fields = fields)
        }
        val resolution = FieldPathResolver.resolve(identifier = field, schema = scope.schema)
        if (resolution !is FieldPathResolution.Resolved) {
            return expandedSegments(names = field.split(PATH_SEPARATOR), schema = scope.schema)
        }
        val id = resolution.id.value
        // A flat declaration is one name with dots in it; it must stay one, or its root looks undeclared.
        return if (fields.containsKey(FieldId(value = id))) listOf(id) else id.split(PATH_SEPARATOR)
    }

    /** A value path's names: the root may be a bare alias standing for several segments. */
    private fun expandedSegments(names: List<String>, schema: FieldSchema): List<String> {
        val root = FieldPathResolver.expandRoot(name = names.first(), schema = schema)
        val rootFields = root.fold(initial = schema.fields) { fields, name -> membersOf(fields = fields, name = name) }
        return root + walkedSegments(names = names.drop(n = 1), fields = rootFields)
    }

    /** Each name resolved among the members of the one before; an undeclared one stays as written. */
    private fun walkedSegments(names: List<String>, fields: Map<FieldId, FieldDefinition>): List<String> {
        var members = fields
        return names.map { name ->
            val resolved = FieldPathResolver.resolveName(identifier = name, fields = members)
            members = membersOf(fields = members, name = resolved)
            resolved
        }
    }

    /**
     * Walks a path left to right the way `ValueExpressionCompiler.compileFieldAccess` does, so a filter
     * sees the collection it binds to and its members. Only the fully walked path is recorded;
     * intermediate prefixes are not, because `parcels.weightKg` is the dependency, not `parcels` as well.
     */
    private fun collectFromPath(expr: FieldAccessAst, scope: ReadScope, into: MutableSet<String>) {
        val join = expr.path.firstOrNull() as? JoinSegmentAst
        if (join != null) {
            collectFromJoin(join = join, rest = expr.path.drop(n = 1), scope = scope, into = into)
            return
        }
        val segments = mutableListOf<String>()
        var fields = scope.schema.fields
        expr.path.forEachIndexed { index, segment ->
            when (segment) {
                is FieldSegmentAst -> {
                    val names = if (index == 0) {
                        FieldPathResolver.expandRoot(name = segment.name, schema = scope.schema)
                    } else {
                        listOf(FieldPathResolver.resolveName(identifier = segment.name, fields = fields))
                    }
                    names.forEach { name ->
                        segments += name
                        fields = membersOf(fields = fields, name = name)
                    }
                }

                is FilterSegmentAst -> scope.documentPath(segments = segments)?.let { collection ->
                    val element = scope.member(collectionPath = collection, members = fields, inFilter = true)
                    collectFromExpression(expr = segment.expression, scope = element, into = into)
                }
                // A slice narrows the collection without naming a field, so the dependency is
                // unchanged: `take(orders, 3).total` still reads `orders.total`.
                is SliceSegmentAst -> Unit
                // A sort does name one, and reads it: `sortBy(orders, "total", desc)` depends on
                // `orders.total` even when nothing else in the rule mentions it. Recorded beside
                // the path rather than descending into it, because the sort stays on the collection.
                is SortSegmentAst -> segment.member?.let { member ->
                    val resolved = FieldPathResolver.resolveName(identifier = member, fields = fields)
                    scope.documentPath(segments = segments + resolved)?.let { path -> into += path }
                }
                // Only ever first, and read by `collectFromJoin` before this loop is reached. An
                // orEmpty changes what a missing value reads as, not which field is read.
                is JoinSegmentAst, is OrEmptySegmentAst -> Unit
            }
        }
        if (segments.isNotEmpty()) {
            scope.documentPath(segments = segments)?.let { path -> into += path }
        }
    }

    /**
     * A join reads each source's value member and, from the same collection, its key. The rows it
     * builds are not input: a member read, a sort or a filter on them names the key or an alias, so
     * only what a filter reads from the document beyond those counts.
     */
    private fun collectFromJoin(
        join: JoinSegmentAst,
        rest: List<PathSegmentAst>,
        scope: ReadScope,
        into: MutableSet<String>
    ) {
        join.sources.forEach { source ->
            collectFromPath(expr = source.path, scope = scope, into = into)
            join.key?.let { key ->
                val keyPath = source.path.path.dropLast(n = 1) + FieldSegmentAst(name = key)
                collectFromPath(expr = FieldAccessAst(path = keyPath), scope = scope, into = into)
            }
        }
        val rows = scope.joinRows(rowMembers = listOfNotNull(join.key) + join.sources.map { source -> source.alias })
        rest.filterIsInstance<FilterSegmentAst>().forEach { filter ->
            collectFromExpression(expr = filter.expression, scope = rows, into = into)
        }
    }

    private fun membersOf(
        fields: Map<FieldId, FieldDefinition>,
        name: String,
    ): Map<FieldId, FieldDefinition> {
        return fields[FieldId(value = name)]?.fields.orEmpty()
    }

    private fun join(prefix: String, segment: String): String {
        if (prefix.isEmpty()) {
            return segment
        }
        return "$prefix.$segment"
    }

    /**
     * Where names are read: [schema] is what they resolve against (the document's fields with every
     * enclosing collection's members laid over them, the innermost winning), [owners] maps a member's
     * name to the document path of its collection — or to null for a join row's own member, which is
     * built, not read — and [elementPath] is the collection an undeclared name is taken from.
     */
    private class ReadScope(
        val schema: FieldSchema,
        val inFilter: Boolean,
        private val owners: Map<String, String?>,
        private val elementPath: String,
    ) {

        fun member(collectionPath: String, members: Map<FieldId, FieldDefinition>, inFilter: Boolean): ReadScope {
            return ReadScope(
                schema = FieldSchema(name = schema.name, fields = schema.fields + members),
                inFilter = inFilter,
                owners = owners + members.keys.associate { id -> id.value to collectionPath },
                elementPath = collectionPath,
            )
        }

        fun joinRows(rowMembers: List<String>): ReadScope {
            return ReadScope(
                schema = schema,
                inFilter = true,
                owners = owners + rowMembers.associateWith { null },
                elementPath = elementPath,
            )
        }

        /** The document path of resolved [segments], or null for a join row's own member. */
        fun documentPath(segments: List<String>): String? {
            val root = segments.first()
            val prefix = when {
                root in owners -> owners[root] ?: return null
                schema.fields.containsKey(FieldId(value = root)) -> ""
                else -> elementPath
            }
            return join(prefix = prefix, segment = segments.joinToString(separator = PATH_SEPARATOR.toString()))
        }

        companion object {
            fun of(schema: FieldSchema): ReadScope {
                return ReadScope(schema = schema, inFilter = false, owners = emptyMap(), elementPath = "")
            }
        }
    }
}
