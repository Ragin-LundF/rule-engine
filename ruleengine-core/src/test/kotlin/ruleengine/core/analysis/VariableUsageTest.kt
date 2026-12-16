package ruleengine.core.analysis

import ruleengine.dsl.ast.rule.RuleAst
import ruleengine.dsl.parser.Parser
import kotlin.test.Test
import kotlin.test.assertEquals

class VariableUsageTest {

    @Test
    fun `a variable read in the filter of a joinByKey source is reported`() {
        val rule = Parser(
            input = """
                rule "join-reads-variable" {
                  when
                    count(joinByKey("period", credit: credits[amount > ${'$'}min].amount, debit: debits.amount)) > 0
                  then
                    flag "ok"
                }
            """.trimIndent()
        ).parseRules().single()

        assertEquals(expected = setOf("min"), actual = VariableUsage.readsOf(rule = rule))
    }

    @Test
    fun `a read after the rule's own set in the same branch is resolved by the rule itself`() {
        val rule = parse(
            dsl = """
                rule "derive" {
                  when
                    income > 0
                  then
                    set load = sum(debts.amount)
                    set ratio = ${'$'}load / income
                    score ${'$'}load
                }
            """
        )

        assertEquals(expected = setOf("load"), actual = VariableUsage.ownResolvedReadsOf(rule = rule))
        assertEquals(expected = setOf("load"), actual = VariableUsage.readsOf(rule = rule))
    }

    @Test
    fun `a read before the rule's own set still needs an earlier rule`() {
        val rule = parse(
            dsl = """
                rule "bump" {
                  when
                    income > 0
                  then
                    set ratio = ${'$'}load / income
                    set load = 1
                }
            """
        )

        assertEquals(expected = emptySet(), actual = VariableUsage.ownResolvedReadsOf(rule = rule))
    }

    @Test
    fun `a condition read still needs an earlier rule even when the rule sets the name`() {
        val rule = parse(
            dsl = """
                rule "guard" {
                  when
                    ${'$'}load > 0
                  then
                    set load = 1
                    set ratio = ${'$'}load / income
                }
            """
        )

        // The condition runs before any clause, so the later clause read cannot excuse it.
        assertEquals(expected = emptySet(), actual = VariableUsage.ownResolvedReadsOf(rule = rule))
    }

    @Test
    fun `a set in one branch does not resolve a read in another`() {
        val rule = parse(
            dsl = """
                rule "split" {
                  when
                    income > 0
                  then
                    set load = 1
                    set ratio = ${'$'}load / income
                  else
                    set ratio = ${'$'}load
                }
            """
        )

        assertEquals(expected = emptySet(), actual = VariableUsage.ownResolvedReadsOf(rule = rule))
    }

    @Test
    fun `a guard on the rule's own accumulator is resolved by the rule itself`() {
        val rule = parse(
            dsl = """
                rule "claim-alpha" {
                  when
                    not ${'$'}tags contains "alpha"
                  then
                    add "alpha" to tags
                }
            """
        )

        // A missing list reads as empty, so the guard holds for the first rule that adds.
        assertEquals(expected = setOf("tags"), actual = VariableUsage.ownResolvedReadsOf(rule = rule))
    }

    @Test
    fun `a set that reads its own previous value still needs an earlier rule`() {
        val rule = parse(
            dsl = """
                rule "bump" {
                  when
                    income > 0
                  then
                    set load = ${'$'}load + 1
                }
            """
        )

        assertEquals(expected = emptySet(), actual = VariableUsage.ownResolvedReadsOf(rule = rule))
    }

    private fun parse(dsl: String): RuleAst {
        return Parser(input = dsl.trimIndent()).parseRules().single()
    }
}
