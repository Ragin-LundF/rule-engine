package ui.builder.model.keyed

/**
 * A schema field the add-source dialog offers for a keyed sum: the [name] that replaces a source's own step and
 * the schema [path] it is found and searched by. [mayDoubleCount] flags a name that reads like a total of others.
 */
data class SourceCandidate(
    val name: String,
    val path: String,
    val mayDoubleCount: Boolean,
)
