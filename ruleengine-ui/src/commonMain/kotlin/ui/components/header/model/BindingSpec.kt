package ui.components.header.model

/**
 * What an area is bound to: the file it edits, and how to change it.
 *
 * One control in one position for what used to be three different things — the Rules area's unlabelled
 * `☰` file menu, the Schema and Actions areas' full-width linked-file bar, and the Manifest area's
 * nothing at all.
 */
data class BindingSpec(
    /** The bound file's project-relative path, shown compact with the full path as tooltip; null = unbound. */
    val path: String?,
    /** The other files [path] could be confused with: a shared basename gets its parent folder. */
    val siblings: List<String> = emptyList(),
    val badge: BindingBadge? = null,
    val items: List<BindingMenuItem> = emptyList(),
)
