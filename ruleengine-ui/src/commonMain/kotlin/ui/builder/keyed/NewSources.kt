package ui.builder.keyed

import ui.builder.OperandRules
import ui.builder.model.BuilderFilter
import ui.builder.model.BuilderOperand
import ui.builder.model.BuilderPathStep
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.fieldAtPath
import ui.builder.model.filters
import ui.builder.model.keyed.KeyedSumView
import ui.builder.model.keyed.SourceCandidate
import ui.builder.model.names
import ui.builder.model.orEmpty
import ui.builder.model.withFilters

/**
 * What the add-source dialog offers and writes for a keyed sum.
 *
 * A new source is the sum's first source with its own step renamed: it reads the same leaf by the same key, at
 * the same depth, and starts from the settings the sources share (a proven-shared filter and missing policy),
 * which the dialog shows and lets the author change before adding.
 */
internal object NewSources {

    /** Names that usually hold a total of other fields: adding one beside its parts counts them twice. */
    private val totalNames = Regex(pattern = "^(?:[Tt]otal|[Aa]ll)(?:[A-Z0-9_]|$)")

    /**
     * The schema siblings of the sources' own step that read a leaf of the same type by the same key, minus the
     * collections the sum already includes. Empty when the sources have no own step to vary.
     */
    fun candidates(view: KeyedSumView, fields: BuilderCatalog): List<SourceCandidate> {
        val template = template(view = view) ?: return emptyList()
        val depth = view.prefix.size
        val leafType = fields.fieldAtPath(segments = template.names)?.type ?: return emptyList()
        val taken = view.sources.mapNotNull { source -> source.field.path.getOrNull(index = depth)?.name }.toSet()
        val parent = template.take(n = depth).names
        return OperandRules.segmentOptions(fields = fields, path = template, depth = depth)
            .map { info -> info.id }
            .filter { name -> name !in taken }
            .filter { name ->
                val names = renamed(path = template, depth = depth, name = name).names
                val readable = SourceSettings.readsLikeSource(
                    fields = fields,
                    path = template,
                    depth = depth,
                    name = name,
                    key = view.key,
                )
                readable && fields.fieldAtPath(segments = names)?.type == leafType
            }
            .map { name ->
                SourceCandidate(
                    name = name,
                    path = (parent + name).joinToString(separator = "."),
                    mayDoubleCount = totalNames.containsMatchIn(input = name),
                )
            }
    }

    /** The filter a new source starts with: the one the sources share on the filtered step, else none. */
    fun defaultFilters(view: KeyedSumView): List<BuilderFilter> {
        val template = template(view = view) ?: return emptyList()
        val index = SourceSettings.filteredStepIndex(view = view, size = template.size) ?: return emptyList()
        return template[index].filters
    }

    /** Whether a new source starts by treating a missing collection as empty, as the sources share it. */
    fun defaultMissingAsEmpty(view: KeyedSumView): Boolean {
        val template = template(view = view) ?: return false
        val index = SourceSettings.missingPolicyIndex(view = view, size = template.size)
        return view.optional || index != null && template[index].orEmpty
    }

    /** True when the dialog can offer the missing policy: the sources have a collection that can be missing. */
    fun hasMissingPolicy(view: KeyedSumView): Boolean {
        val size = template(view = view)?.size ?: return false
        return SourceSettings.missingPolicyIndex(view = view, size = size) != null
    }

    /** The source [name] writes, with [filters] on the filtered step and the missing policy [missingAsEmpty]. */
    fun source(
        view: KeyedSumView,
        name: String,
        filters: List<BuilderFilter>,
        missingAsEmpty: Boolean,
    ): BuilderOperand.FieldRef {
        val template = renamed(path = requireNotNull(template(view = view)), depth = view.prefix.size, name = name)
        val filterIndex = SourceSettings.filteredStepIndex(view = view, size = template.size)
        val filtered = template.mapIndexed { index, step ->
            if (index == filterIndex) step.withFilters(filters = filters) else step
        }
        // A sum whose sources write `optional` keeps that spelling; otherwise the policy is `orEmpty` on the step.
        val missingIndex = SourceSettings.missingPolicyIndex(view = view, size = template.size)
        val path = missingIndex?.let { index ->
            SourceSettings.withOrEmpty(path = filtered, index = index, on = missingAsEmpty && !view.optional)
        } ?: filtered
        return BuilderOperand.FieldRef(path = path, optional = missingAsEmpty && view.optional)
    }

    /**
     * The first source's path with every shared step written the shared way and its own step bare, or null when
     * the sources have no own step at the shared prefix's end.
     */
    private fun template(view: KeyedSumView): List<BuilderPathStep>? {
        val first = view.sources.firstOrNull() ?: return null
        val depth = view.prefix.size
        if (first.own.isEmpty() || depth >= first.field.path.size) return null
        val shared = (view.prefix + view.suffix).associate { part -> part.index to part.step }
        return first.field.path.mapIndexed { index, step ->
            when {
                index == depth -> BuilderPathStep(name = step.name)
                else -> shared[index] ?: step
            }
        }
    }

    private fun renamed(path: List<BuilderPathStep>, depth: Int, name: String): List<BuilderPathStep> {
        return path.mapIndexed { index, step -> if (index == depth) step.copy(name = name) else step }
    }
}
