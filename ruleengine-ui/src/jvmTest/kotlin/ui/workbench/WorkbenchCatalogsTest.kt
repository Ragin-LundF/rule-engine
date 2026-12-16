package ui.workbench

import ruleengine.core.domain.dto.NormalizerId
import ruleengine.core.domain.dto.OperatorId
import ruleengine.core.domain.dto.action.ActionArgType
import ruleengine.core.domain.dto.action.ActionDefinition
import ruleengine.core.domain.dto.action.ActionSchema
import ruleengine.core.domain.dto.field.FieldDefinition
import ruleengine.core.domain.dto.field.FieldId
import ruleengine.core.domain.dto.field.FieldSchema
import ruleengine.core.domain.dto.field.FieldType
import ruleengine.core.errors.Severity
import ruleengine.core.errors.ValidationDiagnostic
import ruleengine.dsl.parser.Parser
import ui.builder.model.catalog.BuilderCatalog
import ui.diagrams.model.RuleSource
import ui.editor.rules.WHOLE_ENTRY_BUFFER
import ui.workbench.model.catalog.CatalogRuleStatus
import ui.workbench.model.workspace.EarlierVariable
import ui.workbench.rules.ruleTreeFilesFrom
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * The lists the workbench derives before rendering.
 *
 * These were `remember` block bodies inside the editor screen and had no coverage. The two
 * deliberate divergences — the two action shapes, and the rule roster's status rule — are pinned
 * here so neither gets "tidied" into the other.
 */
class WorkbenchCatalogsTest {

    private val schema = FieldSchema(
        name = "s",
        fields = mapOf(
            FieldId(value = "amount") to FieldDefinition(
                id = FieldId(value = "amount"),
                type = FieldType.DECIMAL,
                alias = "amt",
                normalizers = listOf(NormalizerId(value = "trim")),
                operators = setOf(OperatorId(value = "equals")),
            ),
        ),
    )

    private val actions = ActionSchema(
        actions = mapOf(
            "flag" to ActionDefinition(
                name = "flag",
                argTypes = listOf(ActionArgType.STRING, ActionArgType.INTEGER),
            ),
        ),
    )

    private fun rules(text: String) = Parser(input = text).parseRules()

    // ── fields ────────────────────────────────────────────────────────────────

    @Test
    fun `a null schema yields no fields rather than throwing`() {
        assertEquals(expected = emptyList(), actual = catalogFieldsFrom(schema = null))
        // The catalog, not just an empty list: a plain list would compare equal here and hide the
        // difference, and what the caller needs back is something that still carries an alias index.
        assertEquals(expected = BuilderCatalog.Empty, actual = builderCatalogFieldsFrom(schema = null))
    }

    @Test
    fun `the inspector's field carries its normalizers, alias and lowercased type`() {
        val field = catalogFieldsFrom(schema = schema).single()
        assertEquals(expected = "amount", actual = field.id)
        assertEquals(expected = "decimal", actual = field.type)
        assertEquals(expected = "amt", actual = field.alias)
        assertEquals(expected = listOf("trim"), actual = field.normalizers)
        assertEquals(expected = listOf("equals"), actual = field.operators)
    }

    // ── actions ───────────────────────────────────────────────────────────────

    /**
     * The two action shapes differ on purpose: the inspector describes the action and lists every
     * declared argument type, the builder is filling one argument in and shows only the first.
     */
    @Test
    fun `the inspector lists every argument type, the builder only the first`() {
        assertEquals(expected = "string, integer", actual = catalogActionsFrom(actions = actions).single().argType)
        assertEquals(expected = "string", actual = builderCatalogActionsFrom(actions = actions).single().argType)
    }

    @Test
    fun `an action with no declared arguments defaults to string for the builder`() {
        val none = ActionSchema(actions = mapOf("go" to ActionDefinition(name = "go", argTypes = emptyList())))
        assertEquals(expected = "string", actual = builderCatalogActionsFrom(actions = none).single().argType)
        assertEquals(expected = "", actual = catalogActionsFrom(actions = none).single().argType)
    }

    // ── usage counts ──────────────────────────────────────────────────────────

    /**
     * The usage counts the Inspector shows. They replaced a hardcoded `"0 rules"` placeholder, so the
     * cases that matter are the ones a naive count gets wrong: a field read only through a `set`, and
     * a rule that names the same field or action more than once.
     */
    private val usageRules = rules(
        """
        rule "reads-amount-twice" {
          when
            amount equals 1 and amount equals 2
          then
            flag "x"
        }

        rule "reads-amount-via-set" {
          when
            other equals 1
          then
            set total = amount
            flag "y"
        }

        rule "reads-nothing-of-interest" {
          when
            other equals 3
          then
            flag "z"
          else
            flag "z"
        }
        """.trimIndent(),
    )

    @Test
    fun `a field counts the rules that read it, once each`() {
        val field = catalogFieldsFrom(schema = schema, rules = usageRules).single()

        assertEquals(
            expected = 2,
            actual = field.usages,
            message = "the rule naming `amount` twice counts once, and a read through `set` still counts",
        )
    }

    /**
     * A scoped entry's rules name the member's fields, but the Schema area and its delete guard name
     * them by document path: the readers must be keyed the same way, or a read member looks unread.
     */
    @Test
    fun `a scoped entry's member reads are keyed by document path`() {
        val member = FieldDefinition(id = FieldId(value = "amount"), type = FieldType.DECIMAL)
        val scoped = FieldSchema(
            name = "s",
            fields = mapOf(
                FieldId(value = "loans") to FieldDefinition(
                    id = FieldId(value = "loans"),
                    type = FieldType.COLLECTION,
                    fields = mapOf(member.id to member),
                ),
            ),
        )

        val readers = fieldReadersFrom(rules = usageRules, schema = scoped, scope = "loans")

        assertEquals(expected = listOf("reads-amount-twice", "reads-amount-via-set"), actual = readers["loans.amount"])
        assertFalse(actual = "amount" in readers, message = "no reader is keyed by the member-relative name")
    }

    @Test
    fun `a field no rule reads counts zero`() {
        val unread = FieldSchema(
            name = "s",
            fields = mapOf(
                FieldId(value = "untouched") to FieldDefinition(
                    id = FieldId(value = "untouched"),
                    type = FieldType.TEXT,
                ),
            ),
        )

        assertEquals(expected = 0, actual = catalogFieldsFrom(schema = unread, rules = usageRules).single().usages)
    }

    @Test
    fun `an action counts every branch that emits it, once per rule`() {
        assertEquals(
            expected = 3,
            actual = catalogActionsFrom(actions = actions, rules = usageRules).single().usages,
            message = "all three rules emit `flag`; the one emitting it from then and else counts once",
        )
    }

    private val readsAmount = """
        rule "saved-reader" {
          when
            amount equals 1
          then
            flag "z"
        }
    """.trimIndent()

    @Test
    fun `a file that does not parse counts its last good parse, else its saved text, else is named`() {
        val good = usageRules
        val lastGood = mutableMapOf("a.rule" to good)
        val saved = mapOf("b.rule" to readsAmount)

        val result = readingRulesOf(
            parses = listOf("a.rule" to null, "b.rule" to null, "c.rule" to null),
            lastGood = lastGood,
            savedText = { path -> saved[path] },
        )

        assertEquals(expected = good + rules(readsAmount), actual = result.rules)
        assertEquals(expected = "c.rule", actual = result.unparsableFile)
    }

    /** Passing no rules is a real state — an unparseable buffer — and must read as zero, not throw. */
    @Test
    fun `with no rules parsed every count is zero`() {
        assertEquals(expected = 0, actual = catalogFieldsFrom(schema = schema).single().usages)
        assertEquals(expected = 0, actual = catalogActionsFrom(actions = actions).single().usages)
    }

    // ── diagnostics ───────────────────────────────────────────────────────────

    @Test
    fun `a diagnostic keeps the engine's own severity and its position`() {
        val ui = uiDiagnosticsFrom(
            diagnostics = listOf(
                ValidationDiagnostic(severity = Severity.WARNING, message = "m", line = 3, column = 5),
            ),
        ).single()

        assertEquals(expected = Severity.WARNING, actual = ui.severity)
        assertEquals(expected = 3, actual = ui.line)
        assertEquals(expected = 5, actual = ui.column)
    }

    // ── rule roster ───────────────────────────────────────────────────────────

    private val oneRule = rules(
        """
        rule "r" {
          when
            amount equals 1
          then
            flag "x"
        }
        """.trimIndent(),
    )

    @Test
    fun `any error marks every rule in the roster invalid`() {
        val roster = catalogRulesFrom(
            rules = oneRule, hasErrors = true, diagnosticsEmpty = false, ruleTextNotBlank = true,
        )
        assertEquals(expected = CatalogRuleStatus.INVALID, actual = roster.single().status)
    }

    @Test
    fun `a rule is valid only with no diagnostics at all and text in the buffer`() {
        assertEquals(
            expected = CatalogRuleStatus.VALID,
            actual = catalogRulesFrom(
                rules = oneRule, hasErrors = false, diagnosticsEmpty = true, ruleTextNotBlank = true,
            ).single().status,
        )
    }

    /** Warnings leave `hasErrors` false but `diagnosticsEmpty` false too — so the rule reads as draft. */
    @Test
    fun `a warning-only buffer leaves rules as draft, not valid`() {
        assertEquals(
            expected = CatalogRuleStatus.DRAFT,
            actual = catalogRulesFrom(
                rules = oneRule, hasErrors = false, diagnosticsEmpty = false, ruleTextNotBlank = true,
            ).single().status,
        )
    }

    // ── rule tree ─────────────────────────────────────────────────────────────

    @Test
    fun `with no manifest files the tree shows one synthetic current node`() {
        val tree = ruleTreeFilesFrom(
            parsedFiles = emptyList(),
            fallbackRuleIds = setOf("a", "", "b"),
            currentFile = null,
            diagnostics = emptyList(),
        ).single()

        assertEquals(expected = "current", actual = tree.relativePath)
        assertEquals(expected = listOf("a", "b"), actual = tree.rules.map { it.id }, message = "blank ids are dropped")
    }

    @Test
    fun `each manifest file becomes its own node with per-rule status`() {
        val tree = ruleTreeFilesFrom(
            parsedFiles = listOf(RuleSource(relativePath = "rules/a.rule", rules = oneRule)),
            fallbackRuleIds = emptySet(),
            currentFile = "rules/a.rule",
            diagnostics = listOf(ValidationDiagnostic(severity = Severity.ERROR, message = "boom")),
        ).single()

        assertEquals(expected = "rules/a.rule", actual = tree.relativePath)
        assertEquals(
            expected = CatalogRuleStatus.INVALID,
            actual = tree.rules.single().status,
            message = "an error in the open file invalidates its rules even without naming them",
        )
    }

    @Test
    fun `earlier variables name the first rule that publishes each, before the open rule`() {
        val files = listOf(
            RuleSource(
                relativePath = "first.rule",
                rules = Parser(
                    input = """
                        rule "maker" {
                          when
                            amount > 0
                          then
                            set total = amount
                            set share = 1
                        }
                    """.trimIndent(),
                ).parseRules(),
            ),
            RuleSource(
                relativePath = WHOLE_ENTRY_BUFFER,
                rules = Parser(
                    input = """
                        rule "remaker" {
                          when
                            amount > 1
                          then
                            set total = 2
                            set bonus = 3
                        }

                        rule "reader" {
                          when
                            ${'$'}total > 1
                          then
                            set late = 4
                            add 5 to own
                        }
                    """.trimIndent(),
                ).parseRules(),
            ),
        )

        assertEquals(
            expected = listOf(
                EarlierVariable(name = "${'$'}total", producerRuleId = "maker", producerFile = "first.rule"),
                EarlierVariable(name = "${'$'}share", producerRuleId = "maker", producerFile = "first.rule"),
                EarlierVariable(name = "${'$'}bonus", producerRuleId = "remaker", producerFile = null),
            ),
            actual = earlierVariablesFrom(files = files, uptoRuleId = "reader"),
            message = "the open rule's own add is not earlier",
        )
        assertEquals(
            expected = emptyList(),
            actual = earlierVariablesFrom(files = files, uptoRuleId = null),
            message = "with no rule open nothing is earlier",
        )
    }
}
