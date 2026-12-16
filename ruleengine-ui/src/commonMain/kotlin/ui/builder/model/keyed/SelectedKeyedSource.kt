package ui.builder.model.keyed

/** The keyed-sum source a selection ends at: its [view], the [source] itself and its 1-based [number]. */
data class SelectedKeyedSource(
    val view: KeyedSumView,
    val source: KeyedSource,
    val number: Int,
)
