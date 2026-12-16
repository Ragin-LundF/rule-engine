package ui.workbench.history

import ui.workbench.model.history.HistoryStep
import ui.workbench.model.history.WorkbenchLocation

/**
 * Back / Forward history of the places the author jumped between.
 *
 * It only stores snapshots: the caller restores a returned [WorkbenchLocation] through the existing
 * writers, so the history never becomes a second source of the current selection.
 */
class LocationHistory {
    private val backStack = ArrayDeque<WorkbenchLocation>()
    private val forwardStack = ArrayDeque<WorkbenchLocation>()

    /** Puts the last [back] or [forward] target back, until anything else changes the stacks. */
    private var undoStep: (() -> Unit)? = null

    val canBack: Boolean
        get() {
            return backStack.isNotEmpty()
        }

    val canForward: Boolean
        get() {
            return forwardStack.isNotEmpty()
        }

    /**
     * Records [left], the location the author is jumping away from, and drops the forward history.
     *
     * A record that differs from the last one only in its scroll offset replaces it instead of stacking
     * up. Another selection is a place of its own: in Schema, Actions and Manifest the selected item is
     * what tells two places apart. Caret moves and typing never reach this method (T4.4 wiring).
     */
    fun record(left: WorkbenchLocation) {
        undoStep = null
        forwardStack.clear()
        if (backStack.lastOrNull()?.place() == left.place()) {
            backStack.removeLast()
        }
        pushBounded(stack = backStack, location = left)
    }

    /**
     * Steps back to the newest location that is not [isStale]. [isStale] must mean "gone for good" (a deleted
     * rule, file or entry): skipped locations are dropped and never come back, so a temporary state such as
     * a parse error must not count as stale.
     */
    fun back(current: WorkbenchLocation, isStale: (WorkbenchLocation) -> Boolean): HistoryStep {
        return move(from = backStack, to = forwardStack, current = current, isStale = isStale)
    }

    /** Like [back], towards the locations [back] walked through. */
    fun forward(current: WorkbenchLocation, isStale: (WorkbenchLocation) -> Boolean): HistoryStep {
        return move(from = forwardStack, to = backStack, current = current, isStale = isStale)
    }

    /**
     * Rewrites every stored location with [transform], for an edit that moved what some of them point at (a
     * keyed-sum source that went in or out before a recorded one). Addresses only: no text is restored.
     */
    fun remap(transform: (WorkbenchLocation) -> WorkbenchLocation) {
        listOf(backStack, forwardStack).forEach { stack ->
            stack.indices.forEach { index -> stack[index] = transform(stack[index]) }
        }
    }

    /** Forgets everything, for a project that replaced the one these locations were in. */
    fun clear() {
        backStack.clear()
        forwardStack.clear()
        undoStep = null
    }

    /**
     * Takes back the last [back] or [forward] that found a target, for a move the author then cancelled
     * (an unsaved-work question answered with Cancel). Skipped stale locations stay dropped.
     */
    fun undoLastStep() {
        undoStep?.invoke()
        undoStep = null
    }

    /** Stale locations are dropped for good: a deleted rule or file will not come back by waiting. */
    private fun move(
        from: ArrayDeque<WorkbenchLocation>,
        to: ArrayDeque<WorkbenchLocation>,
        current: WorkbenchLocation,
        isStale: (WorkbenchLocation) -> Boolean,
    ): HistoryStep {
        undoStep = null
        var skipped = 0
        while (from.isNotEmpty()) {
            val candidate = from.removeLast()
            if (!isStale(candidate)) {
                pushBounded(stack = to, location = current)
                undoStep = {
                    to.removeLast()
                    from.addLast(candidate)
                }
                return HistoryStep(target = candidate, skipped = skipped)
            }
            skipped++
        }
        return HistoryStep(target = null, skipped = skipped)
    }

    private fun pushBounded(stack: ArrayDeque<WorkbenchLocation>, location: WorkbenchLocation) {
        stack.addLast(location)
        if (stack.size > MAX_LOCATIONS) {
            stack.removeFirst()
        }
    }

    private fun WorkbenchLocation.place(): WorkbenchLocation {
        return copy(canvasScroll = 0)
    }

    companion object {
        /** D-2: 100 locations per direction. */
        const val MAX_LOCATIONS: Int = 100
    }
}
