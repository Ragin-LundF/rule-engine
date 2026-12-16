package ui.builder.model.keyed.join

import ui.builder.model.BuilderFilter

/**
 * One `and`-joined part of the filter on a join's rows, as the steps panel lists it: [text] as the DSL writes it,
 * where it sits — the [filter]-th filter of the join step and, in a filter with `and`/`or`/`not`, its [part]-th
 * part — and, when it is a single comparison, that [comparison], whose operator is the one thing the panel edits
 * (null otherwise).
 */
data class JoinFilterPart(
    val text: String,
    val filter: Int,
    val part: Int?,
    val comparison: BuilderFilter?,
)
