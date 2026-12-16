package ui.tester

import ruleengine.core.domain.dto.RuleBranch
import ui.tester.model.RuleMatchStatus
import ui.tester.model.RuleResult
import ui.tester.model.TraceRow
import ui.tester.model.filter.ResultFilter
import kotlin.test.Test
import kotlin.test.assertEquals

class ResultFilterTest {

    private val results = listOf(
        result(matched = true),
        result(matched = false, branch = RuleBranch.ELSE),
        result(matched = false, branch = RuleBranch.NOT_EXISTS),
        result(matched = false, rows = listOf(TraceRow(label = "a", result = true))),
        result(matched = false),
        result(matched = false, notEvaluated = true),
    )

    @Test
    fun `every status is shown by exactly one filter besides All`() {
        results.forEach { result ->
            val filters = ResultFilter.entries.filter { filter -> filter != ResultFilter.ALL && filter.admits(result) }
            assertEquals(expected = 1, actual = filters.size, message = "${result.status} -> $filters")
        }
        assertEquals(expected = RuleMatchStatus.entries.size, actual = results.map { it.status }.toSet().size)
    }

    @Test
    fun `All admits every result and the other counts add up to it`() {
        val perFilter = ResultFilter.entries.associateWith { filter -> results.count { filter.admits(it) } }

        assertEquals(expected = results.size, actual = perFilter.getValue(ResultFilter.ALL))
        assertEquals(
            expected = results.size,
            actual = perFilter.filterKeys { it != ResultFilter.ALL }.values.sum(),
        )
    }

    private fun result(
        matched: Boolean,
        branch: RuleBranch? = null,
        rows: List<TraceRow> = emptyList(),
        notEvaluated: Boolean = false,
    ): RuleResult {
        return RuleResult(
            ruleId = "r",
            matched = matched,
            actions = emptyList(),
            traceRows = rows,
            branch = branch,
            notEvaluated = notEvaluated,
        )
    }
}
