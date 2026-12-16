package ui.builder

import ruleengine.dsl.parser.Parser
import ui.builder.model.BuilderLockKind
import ui.builder.model.BuilderRule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The Builder's selection and per-rule state, previously two `LaunchedEffect` bodies and four click
 * handlers inlined in the editor screen.
 *
 * Mostly characterization tests: they pin what the inlined code already did, including the
 * caret-resetting text writes the screen performs. Rename is the exception: it now keeps the whole rule
 * and rewrites only the rule's own header (G12).
 */
class BuilderRulesControllerTest {

    private var text: String = ""

    private fun controller() = BuilderRulesController(
        ruleText = { text },
        onRuleTextChange = { text = it },
    )

    private fun rule(id: String) = BuilderRule.Supported(
        id = id,
        conditionNodes = emptyList(),
        actions = emptyList(),
    )

    // ── syncSelection ─────────────────────────────────────────────────────────

    @Test
    fun `with nothing selected the first available rule wins`() {
        val c = controller()

        c.syncSelection(rules = listOf(rule(id = "a"), rule(id = "b")), preferredId = null)

        assertEquals(expected = "a", actual = c.selectedId.value)
    }

    @Test
    fun `the preferred rule wins over the first when nothing is selected yet`() {
        val c = controller()

        c.syncSelection(rules = listOf(rule(id = "a"), rule(id = "b")), preferredId = "b")

        assertEquals(expected = "b", actual = c.selectedId.value)
    }

    @Test
    fun `an existing selection outranks the preferred rule`() {
        val c = controller()
        c.select(ruleId = "b")

        c.syncSelection(rules = listOf(rule(id = "a"), rule(id = "b")), preferredId = "a")

        assertEquals(expected = "b", actual = c.selectedId.value)
    }

    /**
     * A parse that fails mid-keystroke yields no rules at all. Clearing the selection there would
     * blank the Builder on every syntax error, so the last selection is held instead.
     */
    @Test
    fun `a failed parse keeps the current selection rather than clearing it`() {
        val c = controller()
        c.select(ruleId = "a")

        c.syncSelection(rules = emptyList(), preferredId = null)

        assertEquals(expected = "a", actual = c.selectedId.value)
    }

    /**
     * The point of `pendingId`: a rule that was just added does not exist in the parse yet, so
     * without the hold the sync would fall through to "first available" and the selection would snap
     * off the new rule the moment it was created.
     */
    @Test
    fun `a pending rule is held until the parse catches up, then adopted`() {
        val c = controller()
        c.select(ruleId = "a")
        c.selectWhenParsed(ruleId = "new")

        c.syncSelection(rules = listOf(rule(id = "a")), preferredId = "a")
        assertEquals(expected = "new", actual = c.selectedId.value, message = "must not snap back to a")
        assertEquals(expected = "new", actual = c.pendingId.value, message = "still waiting")

        c.syncSelection(rules = listOf(rule(id = "a"), rule(id = "new")), preferredId = "a")
        assertEquals(expected = "new", actual = c.selectedId.value)
        assertEquals(expected = "", actual = c.pendingId.value, message = "consumed once it resolves")
    }

    @Test
    fun `a blank rule id is not a selectable rule`() {
        val c = controller()

        c.syncSelection(rules = listOf(BuilderRule.None, rule(id = "a")), preferredId = null)

        assertEquals(expected = "a", actual = c.selectedId.value)
    }

    // ── rebuildStateMap ───────────────────────────────────────────────────────

    @Test
    fun `a new rule gets a state`() {
        val c = controller()

        c.rebuildStateMap(rules = listOf(rule(id = "a")))

        assertEquals(expected = setOf("a"), actual = c.stateMap.value.keys)
    }

    @Test
    fun `an unchanged rule keeps the very same state instance`() {
        text = """
            rule "a" {
              when
              then
            }
        """.trimIndent()
        val c = controller()
        c.rebuildStateMap(rules = listOf(rule(id = "a")))
        val first = c.stateMap.value.getValue("a")

        c.rebuildStateMap(rules = listOf(rule(id = "a")))

        assertSame(
            expected = first,
            actual = c.stateMap.value.getValue("a"),
            message = "rebuilding would discard in-progress edits",
        )
    }

    /**
     * How a Code-mode edit reaches the Builder: the cached state would generate DSL the buffer no
     * longer contains, so it is rebuilt from the fresh parse.
     */
    @Test
    fun `a state whose dsl is no longer in the buffer is rebuilt`() {
        text = """
            rule "a" {
              when
              then
            }
        """.trimIndent()
        val c = controller()
        c.rebuildStateMap(rules = listOf(rule(id = "a")))
        val first = c.stateMap.value.getValue("a")

        text = """
            rule "a" {
              when
                amount > 5
              then
            }
        """.trimIndent()
        c.rebuildStateMap(rules = listOf(rule(id = "a")))

        assertFalse(
            actual = first === c.stateMap.value.getValue("a"),
            message = "an external edit must invalidate the cached state",
        )
    }

    @Test
    fun `a rule that becomes unsupported is rebuilt as locked`() {
        val c = controller()
        c.rebuildStateMap(rules = listOf(rule(id = "a")))
        assertFalse(actual = c.stateMap.value.getValue("a").isLocked)

        val locked = BuilderRule.Unsupported(
            id = "a",
            reason = "syntax",
            reads = emptyList(),
            writes = emptyList(),
            ownResolvedReads = emptyList(),
        )
        c.rebuildStateMap(rules = listOf(locked))

        assertTrue(actual = c.stateMap.value.getValue("a").isLocked)
    }

    /**
     * A just-added rule has a state but is not in the parse yet. Dropping it here would make the new
     * rule vanish from the Builder for as long as the debounce takes.
     */
    @Test
    fun `a state with no matching parsed rule is carried over`() {
        val c = controller()
        c.add()
        val addedId = c.selectedId.value

        c.rebuildStateMap(rules = listOf(rule(id = "other")))

        assertTrue(actual = addedId in c.stateMap.value, message = "the new rule must survive the reparse")
        assertTrue(actual = "other" in c.stateMap.value)
    }

    // ── activeState ───────────────────────────────────────────────────────────

    @Test
    fun `a missing selection yields a fresh empty state each read`() {
        val c = controller()

        val first = c.activeState()
        val second = c.activeState()

        assertEquals(expected = "", actual = first.ruleId)
        assertFalse(
            actual = first === second,
            message = "memoising the fallback would let edits accumulate in a shared object",
        )
    }

    @Test
    fun `the selected rule's state is returned`() {
        val c = controller()
        c.rebuildStateMap(rules = listOf(rule(id = "a")))
        c.select(ruleId = "a")

        assertEquals(expected = "a", actual = c.activeState().ruleId)
    }

    // ── add ───────────────────────────────────────────────────────────────────

    @Test
    fun `adding to an empty buffer writes the skeleton with no leading newline`() {
        text = ""
        val c = controller()

        c.add()

        assertEquals(expected = """
            rule "rule-1" {
              when
              then
            }
        """.trimIndent(), actual = text)
    }

    @Test
    fun `adding to a non-empty buffer appends after a blank line`() {
        text = """
            rule "a" {
              when
              then
            }
        """.trimIndent()
        val c = controller()
        c.rebuildStateMap(rules = listOf(rule(id = "a")))

        c.add()

        assertEquals(
            expected = """
                rule "a" {
                  when
                  then
                }
                rule "rule-2" {
                  when
                  then
                }
            """.trimIndent(),
            actual = text,
        )
    }

    @Test
    fun `an added rule is selected and parked as pending`() {
        val c = controller()

        c.add()

        assertEquals(expected = "rule-1", actual = c.selectedId.value)
        assertEquals(expected = "rule-1", actual = c.pendingId.value)
        assertTrue(actual = "rule-1" in c.stateMap.value)
    }

    // ── rename ────────────────────────────────────────────────────────────────

    @Test
    fun `renaming moves the state, the selection, and rewrites the header`() {
        text = """
            rule "a" {
              when
              then
            }
        """.trimIndent()
        val c = controller()
        c.rebuildStateMap(rules = listOf(rule(id = "a")))

        c.rename(oldId = "a", newId = "b")

        assertEquals(expected = setOf("b"), actual = c.stateMap.value.keys)
        assertEquals(expected = "b", actual = c.selectedId.value)
        assertEquals(expected = "b", actual = c.pendingId.value)
        assertEquals(expected = """
            rule "b" {
              when
              then
            }
        """.trimIndent(), actual = text)
    }

    @Test
    fun `renaming keeps the whole rule, so the generated dsl differs only in the id`() {
        val dsl = """
            rule "a" {
              description "Large orders get a label."
              when
                gross > 1000
              then
                set limit = 900
                add "large" to topics
                label "large"
                stop
              else
                label "small"
                stop
              not_exists
                mark "no-gross"
                stop
            }
        """.trimIndent()
        text = dsl
        val c = controller()
        c.rebuildStateMap(rules = listOf(RuleAstToBuilderMapper.map(rule = Parser(input = dsl).parseRules().single())))
        val before = BuilderToRuleDsl.generate(state = c.stateMap.value.getValue("a"))?.trim()
        assertEquals(expected = dsl, actual = before, message = "the rule must round-trip before the rename")

        c.rename(oldId = "a", newId = "b")

        val renamedDsl = dsl.replace(oldValue = "rule \"a\"", newValue = "rule \"b\"")
        val after = BuilderToRuleDsl.generate(state = c.stateMap.value.getValue("b"))?.trim()
        assertEquals(expected = renamedDsl, actual = after)
        assertEquals(expected = renamedDsl, actual = text)
    }

    @Test
    fun `renaming a locked rule keeps it locked and changes only the header text`() {
        text = """
            rule "a" {
              when
                gross > 1
              then
                label "x"
            }
        """.trimIndent()
        val c = controller()
        val locked = BuilderRule.Unsupported(
            id = "a",
            reason = "syntax",
            reads = emptyList(),
            writes = emptyList(),
            ownResolvedReads = emptyList(),
        )
        c.rebuildStateMap(rules = listOf(locked))

        c.rename(oldId = "a", newId = "b")

        val renamed = c.stateMap.value.getValue("b")
        assertTrue(actual = renamed.isLocked)
        assertEquals(expected = "b", actual = renamed.ruleId)
        assertEquals(expected = "syntax", actual = renamed.lockReason)
        assertEquals(expected = BuilderLockKind.UNSUPPORTED_SYNTAX, actual = renamed.lockKind)
        assertEquals(expected = """
            rule "b" {
              when
                gross > 1
              then
                label "x"
            }
        """.trimIndent(), actual = text)
    }

    /**
     * Both guards exist because the caller is a text field: every intermediate keystroke of a rename
     * arrives here, and one of them is always the blank string.
     */
    @Test
    fun `a blank or already-taken name is ignored`() {
        text = """
            rule "a" {}
            rule "b" {}
        """.trimIndent()
        val c = controller()
        c.rebuildStateMap(rules = listOf(rule(id = "a"), rule(id = "b")))

        c.rename(oldId = "a", newId = "")
        c.rename(oldId = "a", newId = "b")

        assertEquals(expected = setOf("a", "b"), actual = c.stateMap.value.keys)
        assertEquals(expected = """
            rule "a" {}
            rule "b" {}
        """.trimIndent(), actual = text)
    }

    @Test
    fun `renaming a rule with no state does nothing`() {
        text = "rule \"a\" {}"
        val c = controller()

        c.rename(oldId = "a", newId = "b")

        assertEquals(expected = "rule \"a\" {}", actual = text)
    }

    @Test
    fun `rename rewrites only the rule's own header, never a mention in a comment or string`() {
        text = """
            # supersedes rule "a"
            rule "a" {
              description "was rule \"a\""
              when
              then
            }
        """.trimIndent()
        val c = controller()
        c.rebuildStateMap(rules = listOf(rule(id = "a")))

        c.rename(oldId = "a", newId = "b")

        assertEquals(
            expected = """
                # supersedes rule "a"
                rule "b" {
                  description "was rule \"a\""
                  when
                  then
                }
            """.trimIndent(),
            actual = text,
        )
    }

    @Test
    fun `rename finds a header whose keyword and id are separated by any whitespace`() {
        text = "rule \t\n" + """
              "a" {
              when
              then
            }
        """.trimIndent()
        val c = controller()
        c.rebuildStateMap(rules = listOf(rule(id = "a")))

        c.rename(oldId = "a", newId = "b")

        val expected = "rule \t\n" + """
              "b" {
              when
              then
            }
        """.trimIndent()
        assertEquals(expected = expected, actual = text)
        assertEquals(expected = setOf("b"), actual = c.stateMap.value.keys)
    }

    /** Moving the state without the text would make the next Builder edit append a second rule. */
    @Test
    fun `rename does nothing when the buffer has no header for the rule`() {
        text = "# rule \"a\" was deleted"
        val c = controller()
        c.rebuildStateMap(rules = listOf(rule(id = "a")))
        c.select(ruleId = "a")

        c.rename(oldId = "a", newId = "b")

        assertEquals(expected = setOf("a"), actual = c.stateMap.value.keys)
        assertEquals(expected = "a", actual = c.selectedId.value)
        assertEquals(expected = "", actual = c.pendingId.value)
        assertEquals(expected = "# rule \"a\" was deleted", actual = text)
    }

    /** The dialog writes id and description together: a refused id must not leave the description written. */
    @Test
    fun `a refused rename says why and writes nothing, not even the description`() {
        val dsl = """
            rule "a" {
              when
                gross > 1
              then
                label "x"
            }
            rule "b" {
              when
                gross < 1
              then
                label "y"
            }
        """.trimIndent()
        text = dsl
        val c = controller()
        c.rebuildStateMap(rules = listOf(RuleAstToBuilderMapper.map(rule = Parser(input = dsl).parseRules().first())))

        val taken = c.rename(oldId = "a", newId = "b", description = "never written")
        val blank = c.rename(oldId = "a", newId = " ", description = "never written")
        val missing = c.rename(oldId = "gone", newId = "c", description = "never written")

        assertEquals(expected = "Another rule already uses the ID \"b\".", actual = taken)
        assertEquals(expected = "Enter a rule ID.", actual = blank)
        assertEquals(
            expected = "The rule \"gone\" is not in the text any more. Check it in Code mode.",
            actual = missing,
        )
        assertEquals(expected = dsl, actual = text)
        assertEquals(expected = "", actual = c.stateMap.value.getValue("a").description)
    }

    @Test
    fun `rename with a description rewrites both in one text change, and an unchanged id only the description`() {
        val dsl = """
            rule "a" {
              when
                gross > 1
              then
                label "x"
            }
        """.trimIndent()
        text = dsl
        val writes = mutableListOf<String>()
        val c = BuilderRulesController(ruleText = { text }, onRuleTextChange = { new -> text = new.also(writes::add) })
        c.rebuildStateMap(rules = listOf(RuleAstToBuilderMapper.map(rule = Parser(input = dsl).parseRules().single())))

        assertEquals(expected = null, actual = c.rename(oldId = "a", newId = "a", description = "first words"))
        assertEquals(expected = null, actual = c.rename(oldId = "a", newId = "b", description = "second words"))

        assertEquals(expected = 2, actual = writes.size)
        val rule = Parser(input = text).parseRules().single()
        assertEquals(expected = "b", actual = rule.id)
        assertEquals(expected = "second words", actual = rule.description)
    }

    /** DSL -> Builder -> DSL is lossless for an id the lexer reads through an escape (F4). */
    @Test
    fun `a rule whose id holds a quote or a backslash is edited in place, never appended`() {
        listOf("say \"hi\"", "back\\slash").forEach { id ->
            val header = "rule \"${OperandText.escapeText(value = id)}\" {"
            val dsl = """
                $header
                  when
                    gross > 1
                  then
                    label "x"
                }
            """.trimIndent()
            text = dsl
            val c = controller()
            val parsed = Parser(input = dsl).parseRules().single()
            assertEquals(expected = id, actual = parsed.id)
            c.rebuildStateMap(rules = listOf(RuleAstToBuilderMapper.map(rule = parsed)))

            assertEquals(expected = null, actual = c.rename(oldId = id, newId = id, description = "edited"))

            val rules = Parser(input = text).parseRules()
            assertEquals(expected = listOf(id), actual = rules.map { rule -> rule.id }, message = "id <$id>")
            assertEquals(expected = "edited", actual = rules.single().description)
        }
    }

    /** States of rules deleted in Code mode are carried over, so the map is no guide to what is taken. */
    @Test
    fun `a name freed in the buffer can be taken even while a stale state still holds it`() {
        text = """
            rule "a" {}
            rule "b" {}
        """.trimIndent()
        val c = controller()
        c.rebuildStateMap(rules = listOf(rule(id = "a"), rule(id = "b")))
        text = "rule \"a\" {}"
        c.rebuildStateMap(rules = listOf(rule(id = "a")))

        c.rename(oldId = "a", newId = "b")

        assertEquals(expected = "rule \"b\" {}", actual = text)
        assertEquals(expected = setOf("b"), actual = c.stateMap.value.keys)
    }

    // ── applyDsl ──────────────────────────────────────────────────────────────

    @Test
    fun `applying dsl replaces only the named rule's block`() {
        text = """
            rule "a" {
              when
              then
            }

            rule "b" {
              when
              then
            }
        """.trimIndent()
        val c = controller()

        c.applyDsl(ruleId = "a", newDsl = """
            rule "a" {
              when
                x > 1
              then
            }
        """.trimIndent())

        assertTrue(actual = "x > 1" in text)
        assertTrue(actual = """
            rule "b" {
              when
              then
            }
        """.trimIndent() in text, message = "sibling rules stay intact")
    }

    @Test
    fun `a write from a state whose block changed since the last parse is refused and the text stays`() {
        text = """
            rule "a" {
              when
                x > 1
              then
            }
        """.trimIndent()
        val c = controller()
        c.rebuildStateMap(rules = listOf(RuleAstToBuilderMapper.map(rule = Parser(input = text).parseRules().single())))
        text = """
            rule "a" {
              when
                x > 2
              then
            } broken
        """.trimIndent()

        val refusal = c.applyDsl(ruleId = "a", newDsl = """
            rule "a" {
              when
                x > 1
              then
                stop
            }
        """.trimIndent())

        assertEquals(expected = STALE_EDIT_REFUSAL, actual = refusal)
        assertEquals(expected = """
            rule "a" {
              when
                x > 2
              then
            } broken
        """.trimIndent(), actual = text)
    }
}
