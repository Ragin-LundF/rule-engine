package ui.workbench.history

import ui.builder.model.selection.SelectionStep
import ui.workbench.model.InspectorItem
import ui.workbench.model.history.AreaView
import ui.workbench.model.history.HistoryStep
import ui.workbench.model.history.WorkbenchLocation
import ui.workbench.model.mode.RuleMode
import ui.workbench.model.mode.SchemaMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocationHistoryTest {
    private val ruleA = WorkbenchLocation(
        entryId = "main",
        ruleFile = "rules/alpha.rules",
        view = AreaView.Rules(mode = RuleMode.BUILDER),
        ruleId = "alpha",
        inspectorItem = InspectorItem.Condition(conditionId = "c1", steps = listOf(SelectionStep.Left)),
        canvasScroll = 240,
    )
    private val ruleB = WorkbenchLocation(
        entryId = "main",
        ruleFile = "rules/beta.rules",
        view = AreaView.Rules(mode = RuleMode.CODE),
        ruleId = "beta",
    )
    private val schemaField = WorkbenchLocation(
        entryId = "main",
        ruleFile = "rules/beta.rules",
        view = AreaView.Schema(mode = SchemaMode.VISUAL),
        ruleId = "beta",
        inspectorItem = InspectorItem.Field(id = "total"),
    )

    private val nothingStale: (WorkbenchLocation) -> Boolean = { false }

    @Test
    fun `back twice after two jumps restores each location exactly as recorded`() {
        val history = LocationHistory()
        history.record(left = ruleA)
        history.record(left = ruleB)

        assertEquals(
            expected = HistoryStep(target = ruleB, skipped = 0),
            actual = history.back(current = schemaField, isStale = nothingStale),
        )
        assertEquals(
            expected = HistoryStep(target = ruleA, skipped = 0),
            actual = history.back(current = ruleB, isStale = nothingStale),
        )
        assertFalse(actual = history.canBack)
    }

    /** A Back the author cancelled at the unsaved-work question leaves both directions as they were. */
    @Test
    fun `undoing a step puts its target back and takes the current location off forward`() {
        val history = LocationHistory()
        history.record(left = ruleA)
        history.record(left = ruleB)
        history.back(current = schemaField, isStale = nothingStale)

        history.undoLastStep()

        assertFalse(actual = history.canForward)
        assertEquals(expected = ruleB, actual = history.back(current = schemaField, isStale = nothingStale).target)
    }

    @Test
    fun `forward replays the locations back walked through`() {
        val history = LocationHistory()
        history.record(left = ruleA)
        history.record(left = ruleB)
        history.back(current = schemaField, isStale = nothingStale)
        history.back(current = ruleB, isStale = nothingStale)

        assertEquals(
            expected = ruleB,
            actual = history.forward(current = ruleA, isStale = nothingStale).target,
        )
        assertEquals(
            expected = schemaField,
            actual = history.forward(current = ruleB, isStale = nothingStale).target,
        )
        assertFalse(actual = history.canForward)
        assertEquals(expected = ruleB, actual = history.back(current = schemaField, isStale = nothingStale).target)
    }

    @Test
    fun `a new jump after going back drops the forward history`() {
        val history = LocationHistory()
        history.record(left = ruleA)
        history.back(current = ruleB, isStale = nothingStale)
        assertTrue(actual = history.canForward)

        history.record(left = ruleA)

        assertFalse(actual = history.canForward)
        assertEquals(
            expected = HistoryStep(target = null, skipped = 0),
            actual = history.forward(current = schemaField, isStale = nothingStale),
        )
    }

    @Test
    fun `recording the same location twice keeps one entry`() {
        val history = LocationHistory()
        history.record(left = ruleA)
        history.record(left = ruleA)

        history.back(current = ruleB, isStale = nothingStale)

        assertFalse(actual = history.canBack)
    }

    @Test
    fun `a record that only scrolled replaces the last one`() {
        val history = LocationHistory()
        history.record(left = ruleB)
        val scrolled = ruleA.copy(canvasScroll = 600)
        history.record(left = ruleA)
        history.record(left = scrolled)

        assertEquals(expected = scrolled, actual = history.back(current = schemaField, isStale = nothingStale).target)
        assertEquals(expected = ruleB, actual = history.back(current = scrolled, isStale = nothingStale).target)
    }

    @Test
    fun `another selection in the same rule is a location of its own`() {
        val history = LocationHistory()
        val otherCondition = ruleA.copy(
            inspectorItem = InspectorItem.Condition(conditionId = "c2", steps = listOf(SelectionStep.Right)),
        )
        history.record(left = ruleA)
        history.record(left = otherCondition)

        assertEquals(
            expected = otherCondition,
            actual = history.back(current = schemaField, isStale = nothingStale).target,
        )
        assertEquals(expected = ruleA, actual = history.back(current = otherCondition, isStale = nothingStale).target)
    }

    @Test
    fun `the same rule in another mode is a location of its own`() {
        val history = LocationHistory()
        val ruleAInCode = ruleA.copy(view = AreaView.Rules(mode = RuleMode.CODE))
        history.record(left = ruleA)
        history.record(left = ruleAInCode)

        assertEquals(expected = ruleAInCode, actual = history.back(current = ruleB, isStale = nothingStale).target)
        assertEquals(expected = ruleA, actual = history.back(current = ruleAInCode, isStale = nothingStale).target)
    }

    @Test
    fun `back skips stale locations, drops them and reports how many`() {
        val history = LocationHistory()
        history.record(left = ruleA)
        history.record(left = ruleB)
        history.record(left = schemaField)

        val step = history.back(current = ruleA) { location -> location.ruleId == "beta" }

        assertEquals(expected = HistoryStep(target = ruleA, skipped = 2), actual = step)
        assertFalse(actual = history.canBack)
        assertEquals(expected = ruleA, actual = history.forward(current = ruleA, isStale = nothingStale).target)
        assertFalse(actual = history.canForward)
    }

    @Test
    fun `forward skips stale locations too`() {
        val history = LocationHistory()
        history.record(left = ruleA)
        history.record(left = ruleB)
        history.back(current = schemaField, isStale = nothingStale)
        history.back(current = ruleB, isStale = nothingStale)

        val step = history.forward(current = ruleA) { location -> location == ruleB }

        assertEquals(expected = HistoryStep(target = schemaField, skipped = 1), actual = step)
    }

    @Test
    fun `when every location is stale nothing moves and the history is emptied in that direction`() {
        val history = LocationHistory()
        history.record(left = ruleA)
        history.record(left = ruleB)

        val step = history.back(current = schemaField) { true }

        assertEquals(expected = HistoryStep(target = null, skipped = 2), actual = step)
        assertFalse(actual = history.canBack)
        assertFalse(actual = history.canForward)
    }

    @Test
    fun `the history keeps only the newest locations up to its bound`() {
        val history = LocationHistory()
        val visited = (1..LocationHistory.MAX_LOCATIONS + 5).map { index -> ruleB.copy(ruleId = "rule-$index") }
        visited.forEach { location -> history.record(left = location) }

        val restored = generateSequence { history.back(current = ruleA, isStale = nothingStale).target }.toList()

        assertEquals(expected = visited.takeLast(n = LocationHistory.MAX_LOCATIONS).reversed(), actual = restored)
    }
}
