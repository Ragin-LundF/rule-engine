package ui.builder.keyed.join

import androidx.compose.ui.text.AnnotatedString
import ruleengine.dsl.parser.Parser
import ui.builder.BuilderToRuleDsl
import ui.builder.RuleAstToBuilderMapper
import ui.builder.code.CodeSupport
import ui.builder.code.DslNames
import ui.builder.inspector.InspectorAnchor
import ui.builder.keyed.ExpressionShapes
import ui.builder.model.catalog.BuilderCatalog
import ui.builder.model.catalog.CatalogFieldInfo
import ui.builder.model.keyed.join.JoinOwnPart
import ui.builder.model.keyed.join.JoinView
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.pathOperand
import ui.builder.model.selection.SelectionStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Join edits on a row that uses one join twice: an input edit reaches both copies and nothing else, and every
 * name that reads a renamed input follows it — but only inside the join's own path.
 */
class JoinEditsTest {

    private val messages = mutableListOf<String>()
    private val selected = mutableListOf<List<SelectionStep>>()

    @Test
    fun `changing an input's collection rewrites both copies and nothing else`() {
        val rule = Rule(condition = TWO_COPIES)

        rule.edits().replaceSource(view = rule.view(), index = 1, source = pathOperand(dotted = "phone.byMonth.net"))

        assertEquals(
            expected = TWO_COPIES.replace(oldValue = "store.byMonth", newValue = "phone.byMonth"),
            actual = rule.condition(),
        )
    }

    @Test
    fun `renaming an input renames every read of it in both copies, but not a nested collection's member`() {
        val rule = Rule(
            condition = """sum(take(sortBy($JOIN[counter > 0 and count(orders[counter > 1]) > 0], """ +
                """"counter", desc), 3).counter) > count($JOIN[counter < online])""",
        )

        assertTrue(actual = rule.edits().rename(view = rule.view(), index = 1, name = "shop"))

        val shopJoin = JOIN.replace(oldValue = "counter:", newValue = "shop:")
        assertEquals(
            expected = """sum(take(sortBy($shopJoin[shop > 0 and count(orders[counter > 1]) > 0], """ +
                """"shop", desc), 3).shop) > count($shopJoin[shop < online])""",
            actual = rule.condition(),
        )
    }

    @Test
    fun `a rename the validator would reject is refused with its reason and changes nothing`() {
        val rule = Rule(condition = TWO_COPIES)
        val gross = CatalogFieldInfo(id = "gross", type = "decimal")
        val edits = rule.edits(fields = BuilderCatalog.of(fields = listOf(gross)))

        val refused = listOf("online", "month", "gross", "2x").map { name ->
            edits.rename(view = rule.view(), index = 1, name = name)
        }

        assertEquals(expected = listOf(false, false, false, false), actual = refused)
        assertEquals(expected = TWO_COPIES, actual = rule.condition())
        assertEquals(expected = 4, actual = messages.size)
    }

    @Test
    fun `a rename to a keyword of the language is refused, whatever its case`() {
        val rule = Rule(condition = "count($JOIN[counter > 0]) > 0")
        val before = rule.condition()

        val refused = listOf("not", "and", "or", "then", "ignoreCase", "True", "FALSE").map { name ->
            rule.edits().rename(view = rule.view(), index = 1, name = name)
        }

        assertEquals(expected = List(size = 7) { false }, actual = refused)
        assertEquals(expected = before, actual = rule.condition())
        assertEquals(expected = "not is a word of the rule language, so it cannot name an input.", actual = messages[0])
    }

    @Test
    fun `a rename that a code-only part would still read under the old name is refused`() {
        val rule = Rule(condition = """count($JOIN[count(counter[tag in [["a"], "b"]]) > 0]) > 0""")

        assertTrue(actual = !rule.edits().rename(view = rule.view(), index = 1, name = "shop"))

        assertEquals(expected = listOf("counter is read by a code-only part. Rename it in Code."), actual = messages)
    }

    @Test
    fun `a code-only part naming an input only in another collection's filter or a string does not read it`() {
        val raw = """count(orders[counter in [["counter"], "b"]])"""
        val rule = Rule(condition = "count($JOIN[$raw > 0]) > 0")

        assertTrue(actual = rule.edits().rename(view = rule.view(), index = 1, name = "shop"))

        val shopJoin = JOIN.replace(oldValue = "counter:", newValue = "shop:")
        assertEquals(expected = "count($shopJoin[$raw > 0]) > 0", actual = rule.condition())
    }

    @Test
    fun `an input with a hyphenated name read by a code-only part cannot be removed`() {
        val join = """joinByKey("month", online: web.byMonth.net, web-a: store.byMonth.net, phone: phone.byMonth.net)"""
        val rule = Rule(condition = """count($join[count(web-a[tag in [["a"], "b"]]) > 0]) > 0""")

        val refusal = rule.edits().removalRefusal(view = rule.view(), index = 1)

        assertEquals(
            expected = "web-a is read after the join. Remove that use before removing the input.",
            actual = refusal,
        )
    }

    @Test
    fun `the key changes in both copies with every read of it, among the members every input holds`() {
        val rule = Rule(condition = TWO_COPIES)
        val byMonth = { extra: String ->
            CatalogFieldInfo(
                id = "byMonth",
                type = "collection",
                nestedFields = listOf("month", "period", "net", extra).map { CatalogFieldInfo(id = it, type = "text") },
            )
        }
        val fields = BuilderCatalog.of(
            fields = listOf(
                CatalogFieldInfo(id = "web", type = "object", nestedFields = listOf(byMonth("webOnly"))),
                CatalogFieldInfo(id = "store", type = "object", nestedFields = listOf(byMonth("storeOnly"))),
            ),
        )
        val edits = rule.edits(fields = fields)

        assertEquals(
            expected = listOf("month", "period", "net"),
            actual = JoinRewrites.keyOptions(join = rule.view().join, fields = fields),
        )
        edits.setKey(view = rule.view(), key = "period")

        val periodJoin = JOIN.replace(oldValue = "\"month\"", newValue = "\"period\"")
        assertEquals(
            expected = TWO_COPIES.replace(oldValue = JOIN, newValue = periodJoin)
                .replace(oldValue = "month in", newValue = "period in"),
            actual = rule.condition(),
        )
    }

    @Test
    fun `an input is removed from both copies unless the DSL needs it, and the reason is given`() {
        val three = JOIN.replace(oldValue = ")", newValue = ", phone: phone.byMonth.net)")
        val rule = Rule(condition = "count($three[online > counter]) <= count($three) * 0.5")
        val view = rule.view()

        assertEquals(
            expected = listOf(true, true, false),
            actual = (0..2).map { index -> rule.edits().removalRefusal(view = view, index = index) != null },
        )
        rule.edits().remove(view = view, index = 2)

        assertEquals(expected = "count($JOIN[online > counter]) <= count($JOIN) * 0.5", actual = rule.condition())
        val refusal = rule.edits().removalRefusal(view = rule.view(), index = 0)
        assertEquals(expected = JoinRewrites.TOO_FEW, actual = refusal)
    }

    @Test
    fun `a removal moves the selection of a later input down by one`() {
        val three = JOIN.replace(oldValue = ")", newValue = ", phone: phone.byMonth.net, mail: mail.byMonth.net)")
        val rule = Rule(condition = "count($three) > 0")
        val view = rule.view()

        rule.edits(selectedSteps = JoinRewrites.inputSteps(view = view, index = 3)).remove(view = view, index = 2)

        assertEquals(expected = listOf(JoinRewrites.inputSteps(view = view, index = 2)), actual = selected)
    }

    @Test
    fun `an added input reads what the last one reads under a free name, in both copies, and opens`() {
        val rule = Rule(condition = TWO_COPIES)

        rule.edits().add(view = rule.view())

        val added = JOIN.replace(oldValue = ")", newValue = ", input3: store.byMonth.net)")
        assertEquals(
            expected = TWO_COPIES.replace(oldValue = JOIN, newValue = added),
            actual = rule.condition(),
        )
        assertEquals(expected = listOf(JoinRewrites.inputSteps(view = rule.view(), index = 2)), actual = selected)
    }

    @Test
    fun `the first use's own comparison is listed apart and its operator changes only there`() {
        val rule = Rule(condition = TWO_COPIES)
        val view = rule.view()
        val edits = rule.edits()
        val own = ownParts(edits = edits, view = view).single()

        assertEquals(expected = "Left only", actual = JoinRewrites.usesLabel(view = view, uses = own.uses))
        edits.setOperator(view = view, part = own, operator = ">=")

        assertEquals(
            expected = TWO_COPIES.replace(oldValue = "online > counter", newValue = "online >= counter"),
            actual = rule.condition(),
        )
    }

    @Test
    fun `with three uses each part names the uses that write it, and its operator changes in those only`() {
        val closed = "month in closedMonths"
        val rule = Rule(
            condition = "count($JOIN[$closed and online > counter]) + count($JOIN[$closed and online > counter]) " +
                "> count($JOIN[$closed and counter > 0])",
        )
        val view = rule.view()
        val edits = rule.edits()
        val usesParts = edits.operandsOf(view = view).map { operand -> JoinRewrites.filterParts(operand = operand) }

        val (shared, own) = JoinRewrites.splitParts(usesParts = usesParts)

        assertEquals(expected = listOf(closed), actual = shared.map { part -> part.text })
        assertEquals(
            expected = listOf("online > counter" to "Uses 1, 2", "counter > 0" to "Use 3 only"),
            actual = own.map { part ->
                part.parts.first().text to JoinRewrites.usesLabel(view = view, uses = part.uses)
            },
        )
        edits.setOperator(view = view, part = own.first(), operator = ">=")
        assertEquals(
            expected = "count($JOIN[$closed and online >= counter]) + count($JOIN[$closed and online >= counter]) " +
                "> count($JOIN[$closed and counter > 0])",
            actual = rule.condition(),
        )
    }

    private fun ownParts(edits: JoinEdits, view: JoinView): List<JoinOwnPart> {
        val usesParts = edits.operandsOf(view = view).map { operand -> JoinRewrites.filterParts(operand = operand) }
        return JoinRewrites.splitParts(usesParts = usesParts).second
    }

    /** A parsed rule held in an editor state, with the file standing for whatever the state last wrote. */
    private inner class Rule(condition: String) {
        val state = BuilderEditorState.fromBuilderRule(
            rule = RuleAstToBuilderMapper.map(rule = Parser(input = wrap(condition = condition)).parseRules().single()),
        )
        private val row = state.conditionNodes.single() as MutableConditionNode.ComparisonLeaf

        fun view(): JoinView {
            return ExpressionShapes.joins(left = row.inner.left, right = row.inner.right).single()
        }

        fun condition(): String {
            return BuilderToRuleDsl.renderComparisonLine(comparison = row.inner)
        }

        fun edits(
            fields: BuilderCatalog = BuilderCatalog.Empty,
            selectedSteps: List<SelectionStep>? = null,
        ): JoinEdits {
            val support = CodeSupport(
                highlight = { text -> AnnotatedString(text = text) },
                readOperand = { error("not read") },
                readConditionValue = { _, _, _ -> error("not read") },
                readActionArgument = { _, _ -> error("not read") },
                ruleBlock = { BuilderToRuleDsl.generate(state = state) },
                openCode = {},
                schemaFields = { fields },
                isReservedWord = Parser::isReservedWord,
                namesReadBy = DslNames::readAtTopLevel,
            )
            return JoinEdits(
                state = state,
                anchor = InspectorAnchor.Condition(conditionId = row.id),
                support = support,
                selectedSteps = selectedSteps,
                onSelect = { steps -> selected += steps },
                onEdited = {},
                onMessage = { message -> messages += message },
            )
        }
    }

    private fun wrap(condition: String): String {
        return """
            rule "r" {
              when
                $condition
              then
                flag "hit"
            }
        """.trimIndent()
    }

    private companion object {
        const val JOIN = """joinByKey("month", online: web.byMonth.net, counter: store.byMonth.net)"""
        const val TWO_COPIES =
            "count($JOIN[month in closedMonths and online > counter]) <= count($JOIN[month in closedMonths]) * 0.5"
    }
}
