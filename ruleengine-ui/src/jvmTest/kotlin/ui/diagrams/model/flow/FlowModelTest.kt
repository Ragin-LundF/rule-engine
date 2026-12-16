package ui.diagrams.model.flow

import ruleengine.dsl.parser.Parser
import ruleengine.schema.FieldSchemaLoader
import ui.diagrams.buildFlowModel
import ui.diagrams.render.flow.FlowPaths
import kotlin.test.Test
import kotlin.test.assertEquals

class FlowModelTest {

    private val schema = FieldSchemaLoader.loadFromString(
        content = """
            schema: flow
            fields:
              amount:
                type: decimal
                operators: [gte]
              dormant:
                type: decimal
                operators: [gte]
              report:
                type: object
                fields:
                  a:
                    type: decimal
                    operators: [gte]
                  b:
                    type: decimal
                    operators: [gte]
                  c:
                    type: decimal
                    operators: [gte]
                  d:
                    type: decimal
                    operators: [gte]
        """.trimIndent(),
        nameHint = "flow",
    )

    private val model = buildFlowModel(
        rules = Parser(
            input = """
                rule "wide" {
                  description "d"
                  when
                    report.a >= 1 and report.b >= 1 and report.c >= 1 and amount >= 1
                  then
                    decision "approve"
                  else
                    decision "refer"
                }
                rule "narrow" {
                  description "d"
                  when
                    report.d >= 1 and amount >= 1
                  then
                    decision "approve"
                }
            """.trimIndent(),
        ).parseRules(),
        schema = schema,
    )

    @Test
    fun `a declared field no rule reads keeps its node with no readers`() {
        assertEquals(expected = null, actual = model.rulesByField["dormant"])
        assertEquals(expected = false, actual = model.edges.any { edge -> edge.from == "field:dormant" })
        assertEquals(expected = true, actual = model.fields.any { field -> field.path == "dormant" })
    }

    @Test
    fun `an else outcome is an edge of its rule too`() {
        assertEquals(expected = listOf("decision"), actual = model.familiesByRule.getValue("narrow"))
        assertEquals(expected = listOf("decision"), actual = model.familiesByRule.getValue("wide"))
        assertEquals(
            expected = setOf("decision:approve", "decision:refer"),
            actual = model.valuesByFamily.getValue("decision"),
        )
    }

    @Test
    fun `fields the very same rules read form one group, a different reader keeps its field apart`() {
        assertEquals(
            expected = listOf(listOf("report.a", "report.b", "report.c")),
            actual = model.coincidingGroups(minSize = 3),
        )
    }

    @Test
    fun `a selected field lights its readers and their outcomes but not the fields they also read`() {
        val lit = FlowPaths.connected(edges = model.edges, startIds = setOf(FlowModel.fieldId(path = "report.d")))

        assertEquals(
            expected = setOf("field:report.d", "rule:narrow", "outcome:decision"),
            actual = lit,
        )
    }

    @Test
    fun `a selected outcome lights every rule that emits it and what those rules read`() {
        val lit = FlowPaths.connected(edges = model.edges, startIds = setOf(FlowModel.familyId(family = "decision")))

        assertEquals(expected = true, actual = "field:amount" in lit && "field:report.a" in lit && "rule:wide" in lit)
        assertEquals(expected = false, actual = "field:dormant" in lit)
    }

    @Test
    fun `a rule id declared twice is counted once`() {
        val twice = buildFlowModel(rules = model.rules + model.rules, schema = schema)

        assertEquals(expected = 2, actual = twice.rules.size)
    }

    @Test
    fun `a scoped entry reads a member field under its collection and a filter-scope read counts too`() {
        val scoped = FieldSchemaLoader.loadFromString(
            content = """
                schema: scoped
                fields:
                  loans:
                    type: collection
                    fields:
                      amount:
                        type: decimal
                        operators: [gte]
                      tier:
                        type: string
                        operators: [eq]
                  parcels:
                    type: collection
                    fields:
                      weight:
                        type: decimal
                        operators: [gte]
            """.trimIndent(),
            nameHint = "scoped",
        )
        val rules = Parser(
            input = """
                rule "member" {
                  description "d"
                  when
                    amount >= 1
                  then
                    decision "approve"
                }
                rule "filtered" {
                  description "d"
                  when
                    count(parcels[weight >= 1]) >= 1
                  then
                    decision "approve"
                }
            """.trimIndent(),
        ).parseRules()

        val inScope = buildFlowModel(rules = rules, schema = scoped, scope = "loans")

        assertEquals(expected = listOf("member"), actual = inScope.rulesByField["loans.amount"])
        assertEquals(expected = null, actual = inScope.rulesByField["loans.tier"])
        assertEquals(expected = listOf("filtered"), actual = inScope.rulesByField["parcels.weight"])
    }
}
