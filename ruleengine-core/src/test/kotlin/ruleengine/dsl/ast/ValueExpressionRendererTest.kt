package ruleengine.dsl.ast

import ruleengine.dsl.ast.condition.AndAst
import ruleengine.dsl.ast.condition.ComparisonExpressionAst
import ruleengine.dsl.ast.condition.ComparisonOperatorAst
import ruleengine.dsl.ast.condition.ConditionAst
import ruleengine.dsl.ast.condition.ExpressionAst
import ruleengine.dsl.ast.condition.NotAst
import ruleengine.dsl.ast.literal.BetweenLiteral
import ruleengine.dsl.ast.literal.BooleanLiteral
import ruleengine.dsl.ast.literal.ExtractionRefLiteral
import ruleengine.dsl.ast.literal.ListLiteral
import ruleengine.dsl.ast.literal.LiteralAst
import ruleengine.dsl.ast.literal.NumberLiteral
import ruleengine.dsl.ast.literal.StringLiteral
import ruleengine.dsl.ast.path.FieldSegmentAst
import ruleengine.dsl.ast.path.FilterSegmentAst
import ruleengine.dsl.ast.value.ArithmeticOperatorAst
import ruleengine.dsl.ast.value.ArithmeticValueAst
import ruleengine.dsl.ast.value.FieldAccessAst
import ruleengine.dsl.ast.value.FunctionCallValueAst
import ruleengine.dsl.ast.value.LiteralValueAst
import ruleengine.dsl.lexer.Lexer
import ruleengine.dsl.parser.Parser
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The renderer exists so a compiled comparison can name itself in the trace. Its output is read by
 * rule authors, so these assert the exact text, not just that something came back.
 */
class ValueExpressionRendererTest {

    private fun field(vararg names: String): FieldAccessAst {
        return FieldAccessAst(path = names.map { name -> FieldSegmentAst(name = name) })
    }

    @Test
    fun `renders a dotted field path`() {
        assertEquals(
            expected = "reports.income.daysOfReport",
            actual = ValueExpressionRenderer.render(expr = field("reports", "income", "daysOfReport")),
        )
    }

    @Test
    fun `renders an aggregate call over a path`() {
        val expr = FunctionCallValueAst(
            name = "sum",
            arguments = listOf(field("reports", "chargebacks", "transactionsCount")),
        )
        assertEquals(
            expected = "sum(reports.chargebacks.transactionsCount)",
            actual = ValueExpressionRenderer.render(expr = expr),
        )
    }

    /** A filter binds to the segment before it, so it must not be preceded by a dot. */
    @Test
    fun `renders a filter segment attached to its preceding field`() {
        val expr = FunctionCallValueAst(
            name = "count",
            arguments = listOf(
                FieldAccessAst(
                    path = listOf(
                        FieldSegmentAst(name = "reports"),
                        FieldSegmentAst(name = "accountData"),
                        FilterSegmentAst(
                            expression = ConditionAst(
                                field = "accountType",
                                operator = "==",
                                value = StringLiteral(value = "CHECKING"),
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(
            expected = """count(reports.accountData[accountType == "CHECKING"])""",
            actual = ValueExpressionRenderer.render(expr = expr),
        )
    }

    @Test
    fun `renders nested arithmetic with explicit parentheses`() {
        val expr = ArithmeticValueAst(
            left = ArithmeticValueAst(
                left = field("a"),
                operator = ArithmeticOperatorAst.ADD,
                right = field("b"),
            ),
            operator = ArithmeticOperatorAst.MULTIPLY,
            right = LiteralValueAst(literal = NumberLiteral(value = "2")),
        )
        assertEquals(
            expected = "((a + b) * 2)",
            actual = ValueExpressionRenderer.render(expr = expr),
        )
    }

    @Test
    fun `renders every arithmetic operator`() {
        val operators = mapOf(
            ArithmeticOperatorAst.ADD to "+",
            ArithmeticOperatorAst.SUBTRACT to "-",
            ArithmeticOperatorAst.MULTIPLY to "*",
            ArithmeticOperatorAst.DIVIDE to "/",
        )
        operators.forEach { (operator, expected) ->
            val expr = ArithmeticValueAst(
                left = field("a"),
                operator = operator,
                right = field("b"),
            )
            assertEquals(expected = "(a $expected b)", actual = ValueExpressionRenderer.render(expr = expr))
        }
    }

    @Test
    fun `renders every literal kind`() {
        val literals = mapOf<LiteralAst, String>(
            StringLiteral(value = "rent") to "\"rent\"",
            NumberLiteral(value = "7.5") to "7.5",
            BooleanLiteral(value = true) to "true",
            ListLiteral(items = listOf(StringLiteral(value = "a"), NumberLiteral(value = "1"))) to "[\"a\", 1]",
            // Two space-separated literals, matching `field between 1 9` in the DSL.
            BetweenLiteral(low = "1", high = "9") to "1 9",
            BetweenLiteral(low = "-1.5", high = "2.") to "-1.5 2.",
            ExtractionRefLiteral(groupIndex = 2) to "\$2",
        )
        literals.forEach { (literal, expected) ->
            assertEquals(
                expected = expected,
                actual = ValueExpressionRenderer.render(expr = LiteralValueAst(literal = literal)),
            )
        }
    }

    @Test
    fun `a rendered string literal lexes back to the same value`() {
        val values = listOf("^DE\\d{20}$", "say \"hi\"", "C:\\", "a\\\\d", "\\\"")
        values.forEach { value ->
            assertEquals(expected = value, actual = Lexer(input = renderText(value = value)).tokenize().first().text)
        }
        assertEquals(expected = """"^DE\d{20}$"""", actual = renderText(value = "^DE\\d{20}$"))
    }

    private fun renderText(value: String): String {
        return ValueExpressionRenderer.render(expr = LiteralValueAst(literal = StringLiteral(value = value)))
    }

    @Test
    fun `renders every comparison operator in a filter predicate`() {
        val operators = mapOf(
            ComparisonOperatorAst.EQ to "==",
            ComparisonOperatorAst.NEQ to "!=",
            ComparisonOperatorAst.GT to ">",
            ComparisonOperatorAst.GTE to ">=",
            ComparisonOperatorAst.LT to "<",
            ComparisonOperatorAst.LTE to "<=",
        )
        operators.forEach { (operator, expected) ->
            val comparison = ComparisonExpressionAst(
                left = field("amount"),
                operator = operator,
                right = LiteralValueAst(literal = NumberLiteral(value = "5")),
            )
            assertEquals(
                expected = "amount $expected 5",
                actual = ValueExpressionRenderer.renderExpression(expr = comparison),
            )
        }
    }

    @Test
    fun `renders boolean combinations inside a filter predicate`() {
        val and = AndAst(
            children = listOf(
                ConditionAst(field = "a", operator = "equals", value = NumberLiteral(value = "1")),
                NotAst(
                    child = ConditionAst(field = "b", operator = "equals", value = NumberLiteral(value = "2")),
                ),
            ),
        )
        assertEquals(
            expected = "a equals 1 and not b equals 2",
            actual = ValueExpressionRenderer.renderExpression(expr = and),
        )
    }

    /**
     * The rendered text is what the trace shows and what a reparse reads back, so a join has to come
     * out exactly as parsed — key, aliases, the filter on its rows and a wrapping slice included.
     */
    @Test
    fun `renders a keyed join exactly as written`() {
        val written = """take(joinByKey("period", credit: credits[amount > 0].amount, debit: debits.amount)""" +
            """[period in periods and credit > debit], 3).credit"""
        val rule = """
            rule "r" {
              when
                sum($written) > 0
              then
                flag "ok"
            }
        """.trimIndent()
        val condition = Parser(input = rule).parseRules().single().condition as ComparisonExpressionAst
        val parsed = (condition.left as FunctionCallValueAst).arguments.single()

        val rendered = ValueExpressionRenderer.render(expr = parsed)

        assertEquals(expected = written, actual = rendered)
    }

    /** orEmpty, default, the presence predicates and the `optional` marker read back as written. */
    @Test
    fun `renders the missing-value spellings exactly as written`() {
        listOf(
            """sum(orEmpty(fees.rows)[period in periods].amount)""",
            """sum(orEmpty(fees.rows.amount))""",
            """sumByKey("period", events.confirmed[period in periods].count, """ +
                """optional events.unclassified[period in periods].count)""",
            """count(joinByKey("period", credit: credits.amount, optional debit: debits.amount))""",
            """default(account.limit, 0)""",
            """isPresent(fees)""",
            """isMissing(fees.rows)""",
        ).forEach { written ->
            val rule = """
                rule "r" {
                  when
                    $written == 0
                  then
                    flag "ok"
                }
            """.trimIndent()
            val condition = Parser(input = rule).parseRules().single().condition as ComparisonExpressionAst

            assertEquals(expected = written, actual = ValueExpressionRenderer.render(expr = condition.left))
        }
    }

    /**
     * The Builder keeps a part it cannot edit as this text and writes it back, so reading the text
     * again must give the same tree — for every shape a condition or a value expression can take.
     */
    @Test
    fun `every expression shape reads back to the same tree`() {
        val monthSources = (1..8).joinToString(separator = ", ") { index ->
            "ledger.channel$index.byMonth[monthKey in ledger.closedMonths].net"
        }
        listOf(
            """1 == 1""",
            """note startsWith "OR-" and code regex "^OR-\\d{4}$" and note == "say \"hi\""""",
            """channel in ["web", "app"] or labels containsAny ["vip", "fragile"]""",
            """qty between 2 10 and placedOn between "2026-01-01" "2026-12-31"""",
            """gross < -100.5 and gross > customer.creditLimit and isPriority == true""",
            """gross <= ${'$'}maxTotal and ${'$'}tierName == "gold" and ${'$'}topics contains "refund"""",
            """count(orders) > 2 and avg(orders.gross) >= 25 and median(orders.gross) < subtract(orders.gross)""",
            """(sum(orders.gross) + sum(refunds.net)) / count(orders) > 10""",
            """count(refunds) < count(orders) * ${'$'}quota and gross - net - 1 > 0 and gross - (net - 1) > 0""",
            """abs(sum(refunds.net)) > 100 and daysBetween(placedOn, "2026-04-01") >= default(${'$'}minDays, 0)""",
            """every(orders[paid == true]) and any(orders[status == "open"]) and isEmpty(refunds)""",
            """isPresent(orders) and isMissing(dueOn) and not isAvailable(orEmpty(refunds))""",
            """count(orders[status == "paid"][gross > 100]) >= 2 and sum(orders[qty > 0].items[price > 0].price) > 5""",
            """count(orders[origin.hub == "north"]) > 0 and count(orders[status in ${'$'}topics]) > 0""",
            """count(orders[daysBetween(placedOn, ${'$'}cutoff) >= ${'$'}minDays]) > 0""",
            """sum(take(sortBy(orders, "gross", desc), 3).gross) > 5""",
            """count(takeLast(orders, 10)[paid == false]) > 1 and any(take(orders, 5)[qty >= 1])""",
            """count(sortBy(orders, "placedOn", asc)) > 0 and sortBy(labels, asc) contains "vip"""",
            """sum(orEmpty(refunds)[monthKey in ledger.closedMonths].net) < 50 and count(orEmpty(refunds)) == 0""",
            """max(sumByKey("monthKey", ledger.web.byMonth.net, optional ledger.store.byMonth.net)) > 1000""",
            """min(sumByKey("monthKey", $monthSources)) >= 0""",
            """count(sumByKey("monthKey", orEmpty(ledger.web.byMonth)[monthKey in ledger.closedMonths].net)) >= 3""",
            """count(joinByKey("monthKey", sale: sales.net, optional refund: refunds.net)[sale > refund]) >= 1""",
            """note equals "Rush" ignoreCase or note == ${'$'}shopName ignoreCase""",
            """count(orders[status equals "paid" ignoreCase and note == "x" ignoreCase]) > 0""",
            """(channel == "web" or channel == "app") and (gross > 100 or qty > 3)""",
            """(gross > 100 and qty > 3) or isPriority == true and gross > 50""",
            """not (gross > 100 and qty > 3) and not (channel == "web" or channel == "app")""",
            """not channel equals "kiosk" and not not gross > 100""",
            """(gross > 1 and qty > 1) and note == "x" or (gross > 2 or qty > 2) or note == "y"""",
            """count(orders[(status == "a" or status == "b") and not (paid == true and qty > 1)]) > 0""",
        ).forEach { written ->
            val parsed = parseCondition(condition = written)
            val rendered = ValueExpressionRenderer.renderExpression(expr = parsed)

            assertEquals(expected = parsed, actual = parseCondition(condition = rendered), message = rendered)
        }
    }

    @Test
    fun `writes grouping, ignoreCase and quoted bounds only where the text would read back differently`() {
        listOf(
            """(a == 1 or b == 2) and c == 3""" to """(a == 1 or b == 2) and c == 3""",
            """a == 1 and b == 2 or c == 3""" to """a == 1 and b == 2 or c == 3""",
            """not (a == 1 and b == 2)""" to """not (a == 1 and b == 2)""",
            """a equals "x" ignoreCase""" to """a equals "x" ignoreCase""",
            """d between "2026-01-01" "2026-12-31"""" to """d between "2026-01-01" "2026-12-31"""",
        ).forEach { (written, expected) ->
            assertEquals(
                expected = expected,
                actual = ValueExpressionRenderer.renderExpression(expr = parseCondition(condition = written)),
            )
        }
    }

    private fun parseCondition(condition: String): ExpressionAst {
        val rule = """
            rule "r" {
              when
                $condition
              then
                flag "ok"
            }
        """.trimIndent()
        return Parser(input = rule).parseRules().single().condition
    }
}
