package ui.builder.outline

import androidx.compose.runtime.mutableStateListOf
import ruleengine.core.domain.dto.RuleBranch
import ruleengine.dsl.ast.condition.AndAst
import ruleengine.dsl.ast.condition.ExpressionAst
import ruleengine.dsl.ast.condition.NotAst
import ruleengine.dsl.ast.condition.OrAst
import ruleengine.dsl.parser.Parser
import ui.builder.BuilderToRuleDsl
import ui.builder.RowIssues
import ui.builder.RuleAstToBuilderMapper
import ui.builder.code.RowTokenRanges
import ui.builder.model.BuilderLockKind
import ui.builder.model.BuilderRule
import ui.builder.model.mutable.BuilderEditorState
import ui.builder.model.mutable.MutableConditionNode
import ui.builder.model.mutable.groupRows
import ui.builder.model.mutable.ungroup
import ui.findRuleBlockRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * What the outline canvas is *for*, asserted through the model it drives rather than through pixels.
 *
 * The canvas itself is a rendering of [BuilderEditorState] and the text it generates; the behaviour
 * worth protecting is the second of those. So these tests exercise the gestures the canvas offers —
 * group, ungroup, add a branch, select a row — and assert the generated DSL, because that is what is
 * written to the file. A Compose test that asserted the same thing through node text would fail for
 * layout reasons and pass for correctness reasons, which is the wrong way round.
 */
class OutlineCanvasBehaviourTest {

    private fun stateOf(dsl: String): BuilderEditorState {
        val ast = Parser(input = dsl).parseRules().single()
        val rule = RuleAstToBuilderMapper.map(rule = ast)
        assertTrue(
            actual = rule is BuilderRule.Supported,
            message = "fixture is not editable: " + (rule as? BuilderRule.Unsupported)?.reason.orEmpty(),
        )
        return BuilderEditorState.fromBuilderRule(rule = rule)
    }

    private fun generate(state: BuilderEditorState): String {
        return assertNotNull(actual = BuilderToRuleDsl.generate(state = state))
    }

    // ── grouping (task 2.3) ───────────────────────────────────────────────────

    @Test
    fun `grouping two rows brackets them and leaves the third alone`() {
        val state = stateOf(
            dsl = """
                rule "r" {
                  when
                    a == 1
                    or b == 2
                    or c == 3
                  then
                    flag "hit"
                }
            """.trimIndent(),
        )
        val ids = state.conditionNodes.take(n = 2).map { node -> node.id }.toSet()

        state.groupConditions(ids = ids)
        val generated = generate(state = state)

        // The bracket has to reach the text, or precedence on screen and precedence in the file differ
        // — and the file is the one that decides.
        assertTrue(
            actual = generated.contains("(") && generated.contains(")"),
            message = "grouping produced no brackets:\n$generated",
        )
        assertTrue(actual = generated.contains("c == 3"), message = generated)
        // Still parses, which is the only real test of a generated bracket.
        assertEquals(expected = 1, actual = Parser(input = generated).parseRules().size, message = generated)
    }

    @Test
    fun `wrapping a single row in brackets and ungrouping it restores the original text`() {
        val dsl = """
            rule "r" {
              when
                a == 1
                and b == 2
              then
                flag "hit"
            }
        """.trimIndent()
        val state = stateOf(dsl = dsl)
        val before = generate(state = state)
        val id = state.conditionNodes.first().id

        assertTrue(actual = state.wrapInGroup(id = id), message = "wrap refused")
        val groupId = state.conditionNodes.first().id
        state.conditionNodes.ungroup(id = groupId)

        assertEquals(
            expected = before,
            actual = generate(state = state),
            message = "wrap then ungroup must be a no-op on the text",
        )
    }

    /**
     * "Group N rows" never pulls rows past one another: moving `c` up next to `a` across an `or` would change what
     * the rule means. Rows with others between them, or inside a group, are refused with a reason, text unchanged.
     */
    @Test
    fun `grouping rows that are not next to each other on the top level is refused`() {
        val state = stateOf(
            dsl = """
                rule "r" {
                  when
                    a == 1
                    or b == 2
                    or c == 3
                    or (d == 4 and e == 5)
                  then
                    flag "hit"
                }
            """.trimIndent(),
        )
        val before = generate(state = state)
        val (a, _, c) = state.conditionNodes.take(n = 3).map { node -> node.id }
        val inGroup = (state.conditionNodes[3] as MutableConditionNode.Group).nodes.first().id

        val apart = state.groupRows(ids = setOf(a, c))
        val acrossLevels = state.groupRows(ids = setOf(c, inGroup))

        assertNotNull(actual = apart)
        assertNotNull(actual = acrossLevels)
        assertEquals(expected = before, actual = generate(state = state))
    }

    /** Neighbours inside one group are grouped like neighbours on the top level, each keeping its own join. */
    @Test
    fun `neighbouring rows inside a group are grouped within it`() {
        val state = stateOf(
            dsl = """
                rule "r" {
                  when
                    a == 1
                    and (d == 4 or e == 5 or f == 6)
                  then
                    flag "hit"
                }
            """.trimIndent(),
        )
        val outer = state.conditionNodes[1] as MutableConditionNode.Group
        val ids = outer.nodes.drop(n = 1).map { node -> node.id }.toSet()

        assertNull(actual = state.groupRows(ids = ids))

        val generated = generate(state = state)
        val inner = outer.nodes.last()
        assertEquals(expected = 2, actual = outer.nodes.size)
        assertTrue(actual = inner is MutableConditionNode.Group && inner.joinToPrevious == "or", message = generated)
        assertEquals(expected = 1, actual = Parser(input = generated).parseRules().size, message = generated)
    }

    @Test
    fun `one picked row is wrapped in place, even inside a group`() {
        val state = stateOf(
            dsl = """
                rule "r" {
                  when
                    a == 1
                    and (d == 4 or e == 5)
                  then
                    flag "hit"
                }
            """.trimIndent(),
        )
        val nestedId = (state.conditionNodes[1] as MutableConditionNode.Group).nodes[1].id

        assertNull(actual = state.groupRows(ids = setOf(nestedId)))
        val inner = (state.conditionNodes[1] as MutableConditionNode.Group).nodes[1]
        assertTrue(actual = inner is MutableConditionNode.Group, message = "row 2.2 was not wrapped")
    }

    @Test
    fun `a group keeps its join to what came before it`() {
        val state = stateOf(
            dsl = """
                rule "r" {
                  when
                    a == 1
                    or b == 2
                    or c == 3
                  then
                    flag "hit"
                }
            """.trimIndent(),
        )
        val ids = state.conditionNodes.drop(n = 1).map { node -> node.id }.toSet()

        state.groupConditions(ids = ids)
        val generated = generate(state = state)

        // Losing the `or` here would silently turn the rule into `a AND (b OR c)` — a different rule
        // that still parses, which is the worst kind of regression.
        assertTrue(actual = generated.contains("or ("), message = "join lost:\n$generated")
    }

    // ── every branch renders and survives (task 2.2) ──────────────────────────

    @Test
    fun `a rule with all three branches round-trips every one of them`() {
        val state = stateOf(
            dsl = """
                rule "r" {
                  when
                    amount > 100
                  then
                    set tier = "high"
                    flag "big"
                    stop
                  else
                    flag "small"
                  not_exists
                    flag "unknown"
                }
            """.trimIndent(),
        )

        val generated = generate(state = state)

        listOf("then", "else", "not_exists", "stop", "tier", "big", "small", "unknown").forEach { part ->
            assertTrue(actual = generated.contains(part), message = "'$part' missing from:\n$generated")
        }
        assertEquals(expected = 1, actual = Parser(input = generated).parseRules().size, message = generated)
    }

    @Test
    fun `stop stays at the end of its branch when an action is added after it`() {
        val state = stateOf(
            dsl = """
                rule "r" {
                  when
                    amount > 100
                  then
                    flag "big"
                    stop
                }
            """.trimIndent(),
        )

        state.addAction(defaultName = "flag", defaultArgCount = 1, branch = RuleBranch.THEN)
        val generated = generate(state = state)

        // `stop` is a flag on the branch rather than a row precisely so this cannot break: a `stop`
        // in the middle of a branch does not parse.
        val stopLine = generated.lines().indexOfFirst { line -> line.trim() == "stop" }
        val lastAction = generated.lines().indexOfLast { line -> line.trim().startsWith("flag") }
        assertTrue(
            actual = stopLine > lastAction,
            message = "stop is no longer last in its branch:\n$generated",
        )
    }

    // ── the locked rule (task 2.7) ────────────────────────────────────────────

    @Test
    fun `an unsupported rule opens locked with a reason and generates nothing`() {
        val ast = Parser(
            input = """
                rule "r" {
                  when
                    amount > 100
                  then
                    flag "hit"
                }
            """.trimIndent(),
        ).parseRules().single()

        // A rule the mapper refuses is represented as Unsupported, and the state built from it must
        // refuse to generate — otherwise the canvas would overwrite a rule it cannot fully read.
        val locked = BuilderEditorState.fromBuilderRule(
            rule = BuilderRule.Unsupported(
                id = ast.id,
                reason = "uses syntax the Builder cannot render",
                reads = emptyList(),
                writes = emptyList(),
                ownResolvedReads = emptyList(),
            ),
        )

        assertTrue(actual = locked.isLocked)
        assertEquals(expected = BuilderLockKind.UNSUPPORTED_SYNTAX, actual = locked.lockKind)
        assertTrue(actual = locked.lockReason.isNotBlank())
        assertNull(
            actual = BuilderToRuleDsl.generate(state = locked),
            message = "a locked rule must never generate text: it would replace what it cannot read",
        )
    }

    @Test
    fun `no rule selected is locked but is not an error`() {
        val empty = BuilderEditorState.fromBuilderRule(rule = BuilderRule.None)

        assertTrue(actual = empty.isLocked)
        assertEquals(expected = BuilderLockKind.NO_RULE_SELECTED, actual = empty.lockKind)
    }

    // ── the dock's row highlight ───────────────────────────────────────────────

    /**
     * Asserts through the shipped function rather than re-implementing its rule.
     *
     * This test used to spell `line.trim().endsWith(rowText.trim())` itself, which meant it agreed with
     * the dock only for as long as nobody changed either one. `RowTokenRanges.rowRanges` is what the dock calls
     * and what this calls, so the invariant it protects is the real one: every row the generator writes
     * is findable, inside its own rule's block.
     */
    @Test
    fun `every row the generator writes is findable inside its own rule block`() {
        val state = stateOf(
            dsl = """
                rule "r" {
                  when
                    amount > 100
                    and purpose contains "rent" ignoreCase
                  then
                    flag "hit"
                }
            """.trimIndent(),
        )
        val generated = generate(state = state)
        val block = assertNotNull(
            actual = findRuleBlockRange(fullText = generated, ruleId = state.ruleId),
            message = "the generated rule has no locatable block:\n$generated",
        )

        state.conditionNodes.forEach { node ->
            val rowText = assertNotNull(
                actual = BuilderToRuleDsl.renderRow(node = node),
                message = "leaf row rendered as null",
            )
            val ranges = RowTokenRanges.rowRanges(fullText = generated, block = block, rowText = rowText)
            assertTrue(
                actual = ranges.isNotEmpty(),
                message = "'$rowText' is not a line of:\n$generated",
            )
            ranges.forEach { range ->
                val found = generated.substring(range.first, range.last + 1)
                assertEquals(expected = rowText.trim(), actual = found)
                assertTrue(actual = range.first in block && range.last in block, message = "$range outside $block")
            }
        }
    }

    @Test
    fun `a group has no line of its own to highlight`() {
        val state = stateOf(
            dsl = """
                rule "r" {
                  when
                    a == 1
                    and b == 2
                  then
                    flag "hit"
                }
            """.trimIndent(),
        )
        state.groupConditions(ids = state.conditionNodes.map { node -> node.id }.toSet())

        val group = state.conditionNodes.single()
        assertNull(actual = BuilderToRuleDsl.renderRow(node = group))
    }

    // ── inline row issues (task 2.6) ──────────────────────────────────────────

    @Test
    fun `a complete row reports no issue`() {
        val state = stateOf(
            dsl = """
                rule "r" {
                  when
                    amount between 10 20
                    and purpose in ["rent", "food"]
                    and count(invoices) > 2
                  then
                    flag "hit"
                }
            """.trimIndent(),
        )

        state.conditionNodes.forEach { node ->
            assertNull(
                actual = RowIssues.of(node = node),
                message = "complete row reported an issue: ${BuilderToRuleDsl.renderRow(node = node)}",
            )
        }
    }

    @Test
    fun `a freshly added row says what it still needs`() {
        val state = stateOf(
            dsl = """
                rule "r" {
                  when
                    amount > 100
                  then
                    flag "hit"
                }
            """.trimIndent(),
        )

        state.addCondition()
        val added = state.conditionNodes.last()

        // The point of the note: a row added and not filled in generates text that does not parse, and
        // the author finds out here rather than after the file has been rewritten.
        assertNotNull(
            actual = RowIssues.of(node = added),
            message = "an empty row must say what it needs",
        )
    }

    @Test
    fun `an empty group says so`() {
        // Built directly rather than by emptying a real group, because the guard that keeps a rule with
        // at least one condition refuses to remove the last row — so the state cannot reach this shape
        // by removal. It can reach it by grouping and then dragging the children out, which Phase 3
        // adds, and it is reachable today by ungrouping into a group. The note is what stops `()` being
        // generated silently either way.
        val empty = MutableConditionNode.Group(id = "grp-1", nodes = mutableStateListOf())

        assertEquals(expected = "empty group", actual = RowIssues.of(node = empty))
    }

    @Test
    fun `removing the last condition is refused rather than generating an empty when`() {
        val state = stateOf(
            dsl = """
                rule "r" {
                  when
                    amount > 100
                  then
                    flag "hit"
                }
            """.trimIndent(),
        )
        val before = generate(state = state)
        val onlyRow = state.conditionNodes.single().id

        val refusal = state.blockedRemoval(id = onlyRow)

        assertNotNull(actual = refusal, message = "emptying a `when` must be refused with a reason")
        assertEquals(
            expected = before,
            actual = generate(state = state),
            message = "the refusal must leave the text untouched",
        )
    }

    // ── ungroup (F11, F14) ────────────────────────────────────────────────────

    @Test
    fun `an AND group next to an AND loses its brackets, keeping the meaning and the round trip`() {
        assertUngroups(conditions = """
            a == 1
             and (b == 2
             and c == 3)
             or d == 4
        """.trimIndent(), groupOf = "b")
    }

    @Test
    fun `an OR group between ORs loses its brackets, keeping the meaning and the round trip`() {
        assertUngroups(conditions = """
            a == 1
             or (b == 2
             and c == 3
             or d == 4)
             or e == 5
        """.trimIndent(), groupOf = "d")
    }

    @Test
    fun `a group at the start and one at the end lose their brackets between ORs`() {
        assertUngroups(conditions = """
            (a == 1
             or b == 2
             and c == 3)
             or d == 4
        """.trimIndent(), groupOf = "a")
        assertUngroups(conditions = """
            d == 4
             or (a == 1
             and b == 2
             or c == 3)
        """.trimIndent(), groupOf = "c")
    }

    @Test
    fun `an AND group between ORs is refused, its brackets would come back on reading`() {
        val state = stateOf(dsl = rule(conditions = "a == 1\n or (b == 2\n and c == 3)"))
        val before = generate(state = state)

        assertEquals(
            expected = "Not ungrouped: AND already binds these rows; the brackets come back when the rule is read.",
            actual = state.conditionNodes.ungroup(id = groupHolding(state = state, field = "b").id),
        )
        assertEquals(expected = before, actual = generate(state = state))
    }

    @Test
    fun `an OR group next to an AND is refused, at the end and at the start`() {
        listOf("x == 0\n and (a == 1\n or b == 2)", "(a == 1\n or b == 2)\n and x == 0").forEach { conditions ->
            val state = stateOf(dsl = rule(conditions = conditions))
            val before = generate(state = state)

            assertEquals(
                expected = "Not ungrouped: the group joins its rows with OR but sits next to AND, so removing its " +
                    "brackets changes what the rule means.",
                actual = state.conditionNodes.ungroup(id = groupHolding(state = state, field = "a").id),
            )
            assertEquals(expected = before, actual = generate(state = state))
        }
    }

    @Test
    fun `ungrouping a negated group is refused, the NOT would be lost`() {
        val state = stateOf(dsl = rule(conditions = "x == 0\n or not (a == 1\n and b == 2)"))
        val before = generate(state = state)

        val refusal = state.conditionNodes.ungroup(id = groupHolding(state = state, field = "a").id)

        assertTrue(actual = refusal.orEmpty().contains(other = "NOT"), message = refusal)
        assertEquals(expected = before, actual = generate(state = state))
    }

    /**
     * Ungroups the group with a row of its own starting with [groupOf] (the reader brackets AND runs inside it too):
     * the meaning stays, and the written text reads back as itself.
     */
    private fun assertUngroups(conditions: String, groupOf: String) {
        val source = rule(conditions = conditions)
        val state = stateOf(dsl = source)

        assertNull(actual = state.conditionNodes.ungroup(id = groupHolding(state = state, field = groupOf).id))
        val written = generate(state = state)

        assertEquals(expected = meaning(dsl = source), actual = meaning(dsl = written), message = written)
        val reread = generate(state = stateOf(dsl = written))
        assertEquals(expected = meaning(dsl = source), actual = meaning(dsl = reread), message = reread)
        assertEquals(expected = reread, actual = generate(state = stateOf(dsl = reread)), message = "round trip")
    }

    private fun groupHolding(state: BuilderEditorState, field: String): MutableConditionNode.Group {
        fun search(nodes: List<MutableConditionNode>): MutableConditionNode.Group? {
            nodes.filterIsInstance<MutableConditionNode.Group>().forEach { group ->
                search(nodes = group.nodes)?.let { found -> return found }
                val holds = group.nodes.any { node ->
                    BuilderToRuleDsl.renderRow(node = node)?.startsWith(prefix = field) == true
                }
                if (holds) return group
            }
            return null
        }
        return assertNotNull(actual = search(nodes = state.conditionNodes), message = "no group holds $field")
    }

    /** The condition as precedence sees it: AND and OR runs flattened, source positions dropped. */
    private fun meaning(dsl: String): String {
        fun of(expression: ExpressionAst): String = when (expression) {
            is AndAst -> expression.children.flatMap { child -> (child as? AndAst)?.children ?: listOf(child) }
                .joinToString(prefix = "and(", postfix = ")") { child -> of(expression = child) }

            is OrAst -> expression.children.flatMap { child -> (child as? OrAst)?.children ?: listOf(child) }
                .joinToString(prefix = "or(", postfix = ")") { child -> of(expression = child) }

            is NotAst -> "not(${of(expression = expression.child)})"
            else -> expression.toString().replace(regex = POSITION, replacement = "")
        }
        return of(expression = Parser(input = dsl).parseRules().single().condition)
    }

    private fun rule(conditions: String): String {
        return listOf(
            """rule "r" {""",
            "  when",
            "    " + conditions.replace(oldValue = "\n ", newValue = "\n    "),
            "  then",
            """    flag "hit"""",
            "}",
            "",
        ).joinToString(separator = "\n")
    }

    private companion object {
        val POSITION = Regex(pattern = "(line|column)=\\d+")
    }
}
