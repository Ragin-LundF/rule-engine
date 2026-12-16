package ui.tester

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import ui.editor.rules.RuleEditorState
import ui.editor.rules.model.StatusKind
import ui.tester.model.SimulationOutcome
import ui.tester.model.SimulationResult
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Test-run orchestration, previously two local functions inside the editor screen.
 *
 * The controller takes its simulation service and JSON picker as constructor parameters precisely so
 * this can drive it without a composition or a file dialog.
 */
class RuleTestControllerTest {

    private class RecordingService(
        private val outcome: SimulationOutcome = SimulationOutcome.Completed(ruleResults = emptyList()),
    ) : RuleSimulationService {
        var lastRuleId: String? = null
        var lastRuleText: String? = null

        override fun simulate(
            schemaText: String,
            actionsText: String,
            ruleText: String,
            ruleId: String,
            inputJson: String,
            scope: String,
            missingCollectionsAsEmpty: Boolean,
        ): SimulationResult {
            lastRuleId = ruleId
            lastRuleText = ruleText
            return SimulationResult(outcome = outcome)
        }
    }

    private fun controller(
        service: RuleSimulationService,
        state: RuleEditorState = RuleEditorState(scope = CoroutineScope(EmptyCoroutineContext)),
        pickJson: suspend () -> String? = { null },
    ) = Pair(state, RuleTestController(state = state, scope = this.scope, service = service, pickJson = pickJson))

    private lateinit var scope: CoroutineScope

    private fun test(block: suspend () -> Unit) = runBlocking {
        scope = this
        block()
    }

    /**
     * Waits for the coroutines `run`/`loadInputJson` launched.
     *
     * They are fire-and-forget by design — the caller is a click handler — so a test has to join
     * them explicitly or it asserts on state the run has not reached yet.
     */
    private suspend fun settle() {
        scope.coroutineContext.job.children.toList().joinAll()
    }

    @Test
    fun `a finished run clears isRunning and records the outcome`() = test {
        val (_, controller) = controller(service = RecordingService())

        controller.run(ruleText = "rule \"r\" { }")

        settle()

        assertFalse(actual = controller.input.value.isRunning)
        assertTrue(actual = controller.input.value.outcome is SimulationOutcome.Completed)
    }

    @Test
    fun `a run reports its verdict on the status line`() = test {
        val (state, controller) = controller(service = RecordingService())

        controller.run(ruleText = "rule \"r\" { }")

        settle()

        assertEquals(expected = StatusKind.IDLE, actual = state.statusKind.value, message = "nothing matched")
        assertEquals(expected = "0 of 0 rules matched — 0 action(s)", actual = state.status.value)
    }

    /**
     * All-files mode disables the rule selector without clearing it, so a rule picked earlier would
     * otherwise keep filtering a run the panel describes as "All rules".
     */
    @Test
    fun `all-files mode blanks the rule filter even when one is still selected`() = test {
        val service = RecordingService()
        val (state, controller) = controller(service = service)
        controller.input.value = controller.input.value.copy(selectedRuleId = "vip")

        state.showAllRules.value = false
        controller.run(ruleText = "x")
        settle()
        assertEquals(expected = "vip", actual = service.lastRuleId)

        state.showAllRules.value = true
        controller.run(ruleText = "x")
        settle()
        assertEquals(expected = "", actual = service.lastRuleId)
    }

    @Test
    fun `a thrown simulation is reported rather than stranding the run`() = test {
        val throwing = object : RuleSimulationService {
            override fun simulate(
                schemaText: String,
                actionsText: String,
                ruleText: String,
                ruleId: String,
                inputJson: String,
                scope: String,
                missingCollectionsAsEmpty: Boolean,
            ): SimulationResult = throw IllegalStateException("boom")
        }
        val (state, controller) = controller(service = throwing)

        controller.run(ruleText = "x")

        settle()

        assertFalse(actual = controller.input.value.isRunning, message = "the button must not stay on Running…")
        assertTrue(actual = controller.input.value.outcome is SimulationOutcome.ValidationFailed)
        assertEquals(expected = StatusKind.ERROR, actual = state.statusKind.value)
    }

    // ── loading input JSON ────────────────────────────────────────────────────

    @Test
    fun `a chosen file becomes the input json`() = test {
        val (state, controller) = controller(service = RecordingService(), pickJson = { """{"a":1}""" })

        controller.loadInputJson()

        settle()

        assertEquals(expected = """{"a":1}""", actual = controller.input.value.inputJson)
        assertEquals(expected = StatusKind.SUCCESS, actual = state.statusKind.value)
    }

    @Test
    fun `a cancelled dialog leaves the input alone and says so`() = test {
        val (state, controller) = controller(service = RecordingService(), pickJson = { null })
        controller.input.value = controller.input.value.copy(inputJson = "kept")

        controller.loadInputJson()

        settle()

        assertEquals(expected = "kept", actual = controller.input.value.inputJson)
        assertEquals(expected = "Input JSON load cancelled", actual = state.status.value)
    }

    @Test
    fun `only a run that asks for it keeps its refusal for a dialog`() = test {
        val refused = SimulationOutcome.InvalidJson(reason = "Unexpected end of input")
        val (_, controller) = controller(service = RecordingService(outcome = refused))

        controller.run(ruleText = "rule \"r\" { }")
        settle()
        assertNull(actual = controller.refusal.value, message = "Test mode reports inline, never in a dialog")

        controller.run(ruleText = "rule \"r\" { }", explainRefusal = true)
        settle()
        assertEquals(expected = refused, actual = controller.refusal.value)

        controller.dismissRefusal()
        assertNull(actual = controller.refusal.value)
    }

    @Test
    fun `another record or another test target drops the last outcome`() = test {
        val (_, controller) = controller(service = RecordingService())
        controller.run(ruleText = RULE)
        settle()

        controller.update(next = controller.input.value.copy(selectedRuleId = "r"))
        assertEquals(expected = SimulationOutcome.Idle, actual = controller.input.value.outcome)

        controller.run(ruleText = RULE)
        settle()
        assertTrue(actual = controller.input.value.outcome is SimulationOutcome.Completed)
        controller.inputChanged(json = "{\"a\": 1}")
        assertEquals(expected = SimulationOutcome.Idle, actual = controller.input.value.outcome)
        assertEquals(expected = "{\"a\": 1}", actual = controller.input.value.inputJson)
    }

    @Test
    fun `a loaded record drops the last outcome`() = test {
        val (_, controller) = controller(service = RecordingService(), pickJson = { "{\"b\": 2}" })
        controller.run(ruleText = RULE)
        settle()

        controller.loadInputJson()
        settle()

        assertEquals(expected = SimulationOutcome.Idle, actual = controller.input.value.outcome)
    }

    @Test
    fun `a run overtaken by an edit of the entry drops its result`() = test {
        lateinit var controller: RuleTestController
        val editingService = object : RuleSimulationService {
            override fun simulate(
                schemaText: String,
                actionsText: String,
                ruleText: String,
                ruleId: String,
                inputJson: String,
                scope: String,
                missingCollectionsAsEmpty: Boolean,
            ): SimulationResult {
                controller.entryChanged()
                return SimulationResult(outcome = SimulationOutcome.InvalidJson(reason = "late"))
            }
        }
        controller = controller(service = editingService).second

        controller.run(ruleText = RULE, explainRefusal = true)
        settle()

        assertFalse(actual = controller.input.value.isRunning)
        assertEquals(expected = SimulationOutcome.Idle, actual = controller.input.value.outcome)
        assertNull(actual = controller.refusal.value, message = "a stale run must not open a dialog either")
    }

    private companion object {
        const val RULE = "rule \"r\" { }"
    }
}
