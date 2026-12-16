package ui.workbench.rules

import ui.tester.model.RuleResult
import kotlin.test.Test
import kotlin.test.assertEquals

class DeclaredOutcomesTest {

    private val text = """
        rule "a" {
          when amount > 1
          then
            flag "first"
        }
        rule "b" {
          when amount > 2
          then
            flag "second"
          else
            flag "other"
        }
    """.trimIndent()

    @Test
    fun `a run filtered to one rule gets that rule's branches, not the first rule's`() {
        val branches = declaredFor(results = listOf(result(id = "b")), declared = declaredOutcomes(ruleText = text))

        assertEquals(expected = 2, actual = branches.single()?.size)
    }

    @Test
    fun `a full run pairs each result with its own rule`() {
        val branches = declaredFor(
            results = listOf(result(id = "a"), result(id = "b")),
            declared = declaredOutcomes(ruleText = text),
        )

        assertEquals(expected = listOf(1, 2), actual = branches.map { it?.size })
    }

    @Test
    fun `a repeated id takes the declaration at the same occurrence`() {
        val twice = text + "\n" + """
            rule "b" {
              when amount > 3
              then
                flag "third"
            }
        """.trimIndent()
        val declared = declaredOutcomes(ruleText = twice)

        val branches = declaredFor(results = listOf(result(id = "b"), result(id = "b")), declared = declared)

        assertEquals(expected = listOf(2, 1), actual = branches.map { it?.size })
    }

    private fun result(id: String): RuleResult {
        return RuleResult(ruleId = id, matched = true, actions = emptyList(), traceRows = emptyList())
    }
}
