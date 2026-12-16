package ui.schema.model

/**
 * The Schema canvas's folds: the dotted paths of the folded structures, and the selection last unfolded for.
 *
 * [revealedFor] is what lets a fold over the selected field last: the canvas reveals a selection only once, so
 * opening the area again does not undo a fold the user made after selecting.
 */
data class SchemaFoldModel(
    val collapsedPaths: Set<String> = emptySet(),
    val revealedFor: String? = null,
)

/** Flips the fold of the structure at [path]. */
fun SchemaFoldModel.toggled(path: String): SchemaFoldModel {
    val flipped = if (path in collapsedPaths) collapsedPaths - path else collapsedPaths + path
    return copy(collapsedPaths = flipped)
}

/** Unfolds every structure that hides [selected], once per selection; the same model when already done. */
fun SchemaFoldModel.revealing(selected: String?): SchemaFoldModel {
    if (selected == revealedFor) {
        return this
    }
    val hiding = collapsedPaths.filter { path -> selected?.startsWith(prefix = "$path.") == true }.toSet()
    return SchemaFoldModel(collapsedPaths = collapsedPaths - hiding, revealedFor = selected)
}
