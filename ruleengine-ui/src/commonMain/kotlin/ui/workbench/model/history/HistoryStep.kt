package ui.workbench.model.history

/**
 * The outcome of a Back or Forward move.
 *
 * @property target the location to restore, `null` when no live location was left in that direction.
 * @property skipped how many stale locations were dropped on the way, so the caller can say so.
 */
data class HistoryStep(
    val target: WorkbenchLocation?,
    val skipped: Int,
)
