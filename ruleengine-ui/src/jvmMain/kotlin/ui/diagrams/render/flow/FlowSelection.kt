package ui.diagrams.render.flow

/**
 * What a flow diagram has selected: the node [selected], and [lit], every node on a path through it (null while
 * nothing is selected, which lights everything).
 */
internal class FlowSelection(
    val selected: String?,
    val lit: Set<String>?,
    private val alsoSelected: Set<String> = emptySet(),
    val onSelect: (id: String) -> Unit,
) {
    fun isSelected(id: String): Boolean {
        return id == selected || id in alsoSelected
    }

    fun isDimmed(id: String): Boolean {
        return lit != null && id !in lit
    }

    /** [base] plus the state, as the content description carries it; the desktop bridge reads no state description. */
    fun describe(base: String, id: String): String {
        return when {
            isSelected(id = id) -> "$base, selected"
            isDimmed(id = id) -> "$base, not on the selected paths"
            lit != null -> "$base, on the selected paths"
            else -> base
        }
    }
}
