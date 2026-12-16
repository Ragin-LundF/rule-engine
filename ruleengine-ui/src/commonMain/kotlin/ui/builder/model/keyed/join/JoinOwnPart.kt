package ui.builder.model.keyed.join

/**
 * A part of the filter on a join's rows that not every use writes: the [uses] that write it (positions in the
 * view's occurrences, in order) and, for each of them, where it sits there ([parts], one per use).
 */
data class JoinOwnPart(
    val uses: List<Int>,
    val parts: List<JoinFilterPart>,
)
