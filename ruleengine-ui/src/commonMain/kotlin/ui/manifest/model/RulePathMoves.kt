package ui.manifest.model

/** [this] with the rule file at [from] moved to [to]. Out-of-range indices leave the entry alone. */
internal fun EditableManifestEntry.withRuleMoved(from: Int, to: Int): EditableManifestEntry {
    if (from !in rulePaths.indices || to !in rulePaths.indices || from == to) return this
    val reordered = rulePaths.toMutableList()
    reordered.add(index = to, element = reordered.removeAt(index = from))
    return copy(rulePaths = reordered)
}
