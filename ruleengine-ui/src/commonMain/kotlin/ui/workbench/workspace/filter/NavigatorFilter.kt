package ui.workbench.workspace.filter

import ui.builder.board.ribbon.model.RibbonGroup

/**
 * The navigator's search and the meta line it searches in.
 *
 * Search only narrows the list: cards keep the ordinal of their place in the whole run, so "Rule 07" stays
 * rule 7 while filtered. A query matches a rule's id, description, file path or badge text, case-insensitive —
 * so `$total` finds every rule that reads or sets `$total`.
 */
object NavigatorFilter {

    const val NO_MATCH = "No matching rules. Try a file or variable name."
    const val READS = "↓\u00A0"
    const val SETS = "↑\u00A0"

    /**
     * Each card's meta line by ordinal, in one pass over the run: reads (`⚠` when nothing earlier sets it and
     * the rule does not resolve it itself, the same answer as `VariableFlow.unresolvedReads`), sets, then stop
     * and code-only facts. The arrow and the name are joined by a non-breaking space so a wrap never splits them.
     */
    fun badgesByOrdinal(groups: List<RibbonGroup>): Map<Int, List<String>> {
        val setEarlier = mutableSetOf<String>()
        val badges = LinkedHashMap<Int, List<String>>()
        for (card in groups.flatMap { group -> group.cards }) {
            val reads = card.reads.map { name ->
                val resolved = name in setEarlier || name in card.ownResolvedReads
                if (resolved) "$READS\$$name" else "$READS\$$name ⚠"
            }
            val sets = card.sets.map { name -> "$SETS\$$name" }
            val stop = if (card.halts) listOf("Stops run") else emptyList()
            val codeOnly = if (card.locked) listOf("Code only") else emptyList()
            badges[card.ordinal] = reads + sets + stop + codeOnly
            setEarlier += card.sets
        }
        return badges
    }

    /**
     * The groups with only the cards matching [query], searching [badges] from [badgesByOrdinal] too; groups
     * left empty are dropped. A blank query returns [groups] unchanged, empty files included.
     */
    fun filter(
        groups: List<RibbonGroup>,
        descriptions: Map<String, String>,
        badges: Map<Int, List<String>>,
        query: String,
    ): List<RibbonGroup> {
        val needle = query.trim()
        if (needle.isEmpty()) return groups
        return groups.mapNotNull { group ->
            val cards = group.cards.filter { card ->
                val haystack = listOf(card.ruleId, descriptions[card.ruleId].orEmpty(), group.relativePath) +
                    badges[card.ordinal].orEmpty()
                haystack.any { text -> text.contains(other = needle, ignoreCase = true) }
            }
            group.copy(cards = cards).takeIf { cards.isNotEmpty() }
        }
    }
}
