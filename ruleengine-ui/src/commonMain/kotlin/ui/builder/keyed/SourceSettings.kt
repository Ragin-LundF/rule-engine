package ui.builder.keyed

import ui.builder.OperandText
import ui.builder.model.BuilderFilter
import ui.builder.model.BuilderPathDecoration
import ui.builder.model.BuilderPathStep
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.fieldAtPath
import ui.builder.model.filters
import ui.builder.model.keyed.KeyedSumView
import ui.builder.model.names
import ui.builder.model.orEmpty

/**
 * Where a keyed sum's sources put their filter and their missing policy, shared by the source editor and the
 * add-source dialog, so a new source is set up the way an existing one is edited.
 */
internal object SourceSettings {

    const val NO_FILTER = "No filter"

    /** The first step any source of [view] filters, within a path of [size] steps. */
    fun filteredStepIndex(view: KeyedSumView, size: Int): Int? {
        return (0 until size).firstOrNull { index ->
            view.sources.any { source -> source.field.path.getOrNull(index = index)?.filters?.isNotEmpty() == true }
        }
    }

    /**
     * The step `orEmpty` guards: where any source already writes it, else the filtered collection, else the step
     * before the leaf. Null for a one-step source, which has no collection to be missing.
     */
    fun missingPolicyIndex(view: KeyedSumView, size: Int): Int? {
        val written = (0 until size).firstOrNull { index ->
            view.sources.any { source -> source.field.path.getOrNull(index = index)?.orEmpty == true }
        }
        return written ?: filteredStepIndex(view = view, size = size) ?: (size - 2).takeIf { index -> index >= 0 }
    }

    /** The filters the sources write at [index], by their DSL text, plus [NO_FILTER]. */
    fun filterChoices(view: KeyedSumView, index: Int): Map<String, List<BuilderFilter>> {
        val written = view.sources
            .mapNotNull { source -> source.field.path.getOrNull(index = index)?.filters }
            .associateBy { filters -> filtersText(filters = filters) }
        return written + (NO_FILTER to emptyList())
    }

    /**
     * The step's filters joined with `and`, as the engine applies them. A filter whose parts join with `or` is
     * bracketed when others stand beside it: `[a == 1][b == 2 or c == 3]` is not `(a and b) or c`.
     */
    fun filtersText(filters: List<BuilderFilter>): String {
        return filters.joinToString(separator = " and ") { filter ->
            val text = OperandText.filterToDsl(filter = filter)
            val joinsWithOr = filter.parts.drop(n = 1).any { part -> part.joinToPrevious == "or" }
            if (filters.size > 1 && joinsWithOr) "($text)" else text
        }.ifEmpty { NO_FILTER }
    }

    /** `orEmpty` first on the step, as `orEmpty(path)[filter]` reads, or gone. */
    fun withOrEmpty(path: List<BuilderPathStep>, index: Int, on: Boolean): List<BuilderPathStep> {
        return path.mapIndexed { at, step ->
            if (at != index) return@mapIndexed step
            val rest = step.decorations.filter { decoration -> decoration !is BuilderPathDecoration.OrEmpty }
            step.copy(decorations = if (on) listOf(BuilderPathDecoration.OrEmpty) + rest else rest)
        }
    }

    /** True when [name] at [depth] of [path] keeps the source's leaf and the sum's [key] readable. */
    fun readsLikeSource(
        fields: BuilderCatalog,
        path: List<BuilderPathStep>,
        depth: Int,
        name: String,
        key: String,
    ): Boolean {
        val names = path.names.mapIndexed { index, segment -> if (index == depth) name else segment }
        return fields.fieldAtPath(segments = names) != null &&
            fields.fieldAtPath(segments = names.dropLast(n = 1) + key) != null
    }
}
