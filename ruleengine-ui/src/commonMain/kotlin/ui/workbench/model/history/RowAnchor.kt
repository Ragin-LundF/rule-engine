package ui.workbench.model.history

/**
 * Where a selected row of a rule was, for finding it again after a re-parse gave it another id.
 *
 * @property path the row's position: indices from the top-level condition into its groups, or for an
 *   `action` / `set` row its list (0 = actions, 1 = `set` and `add`) and index in that list.
 * @property fingerprint the row as it is written, so a row that shifted into the position is not taken for it.
 */
data class RowAnchor(
    val path: List<Int>,
    val fingerprint: String,
)
