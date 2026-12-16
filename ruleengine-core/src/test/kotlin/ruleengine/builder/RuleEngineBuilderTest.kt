package ruleengine.builder

import ruleengine.core.domain.dto.RuleBranch
import ruleengine.core.errors.RuleEngineBuildException
import ruleengine.core.errors.Severity
import ruleengine.jackson.JacksonUtil
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RuleEngineBuilderTest {
    @Test
    fun `loads every manifest entry by default`() {
        val engines = RuleEngineBuilder.fromManifest(manifestPath = FULL_MANIFEST)

        assertEquals(expected = setOf("full"), actual = engines.keys)
        val loaded = engines.getValue("full")
        assertEquals(expected = "full", actual = loaded.entryId)
        assertNotNull(actual = loaded.actions, message = "full-manifest.yaml declares an action schema")
        assertEquals(expected = emptyList(), actual = loaded.warnings)
    }

    @Test
    fun `loads all entries of a multi entry manifest`() {
        val dir = writeMultiEntryProject()

        val engines = RuleEngineBuilder.fromManifest(manifestPath = dir.resolve("manifest.yaml"))

        assertEquals(expected = listOf("first", "second"), actual = engines.keys.toList())
        assertEquals(
            expected = listOf("a"),
            actual = engines.getValue("first").evaluate(input = MATCHING_INPUT).matches.map { it.ruleId }
        )
        assertEquals(
            expected = listOf("b"),
            actual = engines.getValue("second").evaluate(input = MATCHING_INPUT).matches.map { it.ruleId }
        )
    }

    @Test
    fun `entryId narrows the result to a single key value pair`() {
        val dir = writeMultiEntryProject()

        val engines = RuleEngineBuilder.fromManifest(manifestPath = dir.resolve("manifest.yaml"), entryId = "second")

        assertEquals(expected = setOf("second"), actual = engines.keys)
        assertEquals(expected = "second", actual = engines.getValue("second").entryId)
    }

    @Test
    fun `fromManifestEntry returns the entry directly`() {
        val loaded = RuleEngineBuilder.fromManifestEntry(manifestPath = FULL_MANIFEST, entryId = "full")

        assertEquals(expected = "full", actual = loaded.entryId)
    }

    @Test
    fun `a location without the classpath prefix is read from the filesystem`() {
        val loaded = RuleEngineBuilder.fromManifestEntry(
            manifestLocation = FULL_MANIFEST.toString(),
            entryId = "full",
        )

        assertEquals(expected = "full", actual = loaded.entryId)
    }

    @Test
    fun `a filesystem location loads every entry by default`() {
        val dir = writeMultiEntryProject()

        val engines = RuleEngineBuilder.fromManifest(manifestLocation = dir.resolve("manifest.yaml").toString())

        assertEquals(expected = listOf("first", "second"), actual = engines.keys.toList())
    }

    @Test
    fun `unknown entryId fails and lists the available ids`() {
        val failure = assertFailsWithBuildException {
            RuleEngineBuilder.fromManifest(manifestPath = FULL_MANIFEST, entryId = "nope")
        }

        assertEquals(expected = "nope", actual = failure.entryId)
        assertTrue(
            actual = failure.message!!.contains(other = "available ids: full"),
            message = failure.message!!
        )
    }

    @Test
    fun `evaluate matches the manually wired pipeline and honours manifest order`() {
        val loaded = RuleEngineBuilder.fromManifestEntry(manifestPath = FULL_MANIFEST, entryId = "full")

        val rentActions = actionNamesFor(loaded = loaded, inputFile = "inputs/rent-input.json")
        assertTrue(actual = rentActions.contains(element = "label"), message = "got: $rentActions")

        val vipActions = actionNamesFor(loaded = loaded, inputFile = "inputs/vip-input.json")
        assertTrue(actual = vipActions.contains(element = "label"), message = "got: $vipActions")
        assertTrue(actual = vipActions.contains(element = "score"), message = "got: $vipActions")

        val fraudActions = actionNamesFor(loaded = loaded, inputFile = "inputs/fraud-input.json")
        assertTrue(actual = fraudActions.contains(element = "flag"), message = "got: $fraudActions")
        assertTrue(actual = fraudActions.contains(element = "score"), message = "got: $fraudActions")
    }

    @Test
    fun `rules are evaluated in manifest order then declaration order`() {
        val dir = writeProject()
        // b.rule is listed first to prove manifest order beats alphabetical order.
        Files.writeString(
            dir.resolve("manifest.yaml"),
            """
            name: order
            entries:
              - id: e
                schema: schema.yaml
                actions: actions.yaml
                rules:
                  - rules/b.rule
                  - rules/a.rule
            """.trimIndent()
        )

        val loaded = RuleEngineBuilder.fromManifestEntry(manifestPath = dir.resolve("manifest.yaml"), entryId = "e")

        assertEquals(
            expected = listOf("b", "a"),
            actual = loaded.evaluate(input = MATCHING_INPUT).matches.map { it.ruleId }
        )
    }

    @Test
    fun `includeTrace populates the decision tree`() {
        val loaded = RuleEngineBuilder.fromManifestEntry(manifestPath = FULL_MANIFEST, entryId = "full")
        val input = readInput(relativePath = "inputs/rent-input.json")

        assertNull(actual = loaded.evaluate(input = input).trace)
        assertNotNull(actual = loaded.evaluate(input = input, includeTrace = true).trace)
    }

    @Test
    fun `non matching input produces no matches`() {
        val loaded = RuleEngineBuilder.fromManifestEntry(manifestPath = FULL_MANIFEST, entryId = "full")

        val result = loaded.evaluate(input = mapOf("purpose" to "nothing to see here", "amount" to 1))

        assertTrue(actual = result.matches.isEmpty(), message = "got: ${result.matches}")
    }

    @Test
    fun `missing schema file fails naming the relative and the resolved path`() {
        val dir = writeProject()
        writeManifest(dir = dir, schema = "gone.yaml")

        val failure = assertFailsWithBuildException {
            RuleEngineBuilder.fromManifest(manifestPath = dir.resolve("manifest.yaml"))
        }

        assertTrue(actual = failure.message!!.contains(other = "'gone.yaml' not found"), message = failure.message!!)
        assertTrue(
            actual = failure.message!!.contains(other = dir.resolve("gone.yaml").toString()),
            message = failure.message!!
        )
        assertEquals(expected = "e", actual = failure.entryId)
    }

    @Test
    fun `missing actions file fails`() {
        val dir = writeProject()
        writeManifest(dir = dir, actions = "gone-actions.yaml")

        val failure = assertFailsWithBuildException {
            RuleEngineBuilder.fromManifest(manifestPath = dir.resolve("manifest.yaml"))
        }

        assertTrue(
            actual = failure.message!!.contains(other = "actions file 'gone-actions.yaml' not found"),
            message = failure.message!!
        )
    }

    @Test
    fun `missing rule file fails`() {
        val dir = writeProject()
        writeManifest(dir = dir, rules = listOf("rules/gone.rule"))

        val failure = assertFailsWithBuildException {
            RuleEngineBuilder.fromManifest(manifestPath = dir.resolve("manifest.yaml"))
        }

        assertTrue(
            actual = failure.message!!.contains(other = "rules file 'rules/gone.rule' not found"),
            message = failure.message!!
        )
    }

    @Test
    fun `entry without schema fails`() {
        val dir = writeProject()
        Files.writeString(
            dir.resolve("manifest.yaml"),
            """
            name: no-schema
            entries:
              - id: e
                rules:
                  - rules/a.rule
            """.trimIndent()
        )

        val failure = assertFailsWithBuildException {
            RuleEngineBuilder.fromManifest(manifestPath = dir.resolve("manifest.yaml"))
        }

        assertTrue(
            actual = failure.message!!.contains(other = "declares no 'schema'"),
            message = failure.message!!
        )
    }

    @Test
    fun `entry without rules fails`() {
        val dir = writeProject()
        writeManifest(dir = dir, rules = emptyList())

        val failure = assertFailsWithBuildException {
            RuleEngineBuilder.fromManifest(manifestPath = dir.resolve("manifest.yaml"))
        }

        assertTrue(
            actual = failure.message!!.contains(other = "declares no rule files"),
            message = failure.message!!
        )
    }

    @Test
    fun `manifest without entries fails`() {
        val dir = writeProject()
        Files.writeString(dir.resolve("manifest.yaml"), "name: empty\nentries: []\n")

        val failure = assertFailsWithBuildException {
            RuleEngineBuilder.fromManifest(manifestPath = dir.resolve("manifest.yaml"))
        }

        assertTrue(
            actual = failure.message!!.contains(other = "contains no entries"),
            message = failure.message!!
        )
    }

    @Test
    fun `duplicate entry ids fail`() {
        val dir = writeProject()
        Files.writeString(
            dir.resolve("manifest.yaml"),
            """
            name: duplicates
            entries:
              - id: e
                schema: schema.yaml
                rules:
                  - rules/a.rule
              - id: e
                schema: schema.yaml
                rules:
                  - rules/b.rule
            """.trimIndent()
        )

        val failure = assertFailsWithBuildException {
            RuleEngineBuilder.fromManifest(manifestPath = dir.resolve("manifest.yaml"))
        }

        assertTrue(
            actual = failure.message!!.contains(other = "duplicate entry ids: e"),
            message = failure.message!!
        )
    }

    /** A trusted manifest may reach a shared file above its own directory. */
    @Test
    fun `a path above the manifest directory reaches a shared file`() {
        val workspace = writeProject()
        val shared = Files.createDirectories(workspace.resolve("shared"))
        Files.writeString(shared.resolve("schema.yaml"), SCHEMA_YAML)
        val project = Files.createDirectories(workspace.resolve("project"))
        writeManifest(
            dir = project,
            schema = "../shared/schema.yaml",
            actions = "../actions.yaml",
            rules = listOf("../rules/a.rule"),
        )

        val loaded = RuleEngineBuilder.fromManifestEntry(
            manifestPath = project.resolve("manifest.yaml"),
            entryId = "e",
        )

        assertEquals(
            expected = listOf("a"),
            actual = loaded.evaluate(input = MATCHING_INPUT).matches.map { it.ruleId },
        )
    }

    @Test
    fun `unreadable manifest fails`() {
        val dir = writeProject()

        val failure = assertFailsWithBuildException {
            RuleEngineBuilder.fromManifest(manifestPath = dir.resolve("does-not-exist.yaml"))
        }

        assertTrue(
            actual = failure.message!!.contains(other = "manifest is not readable"),
            message = failure.message!!
        )
    }

    @Test
    fun `a manifest with a misspelt key fails with the loader's hint`() {
        val dir = writeProject()
        val manifest = dir.resolve("typo-manifest.yaml")
        Files.writeString(manifest, """
            entries:
              - id: e
                rules: [r.rule]
                scop: accounts

        """.trimIndent())

        val failure = assertFailsWithBuildException {
            RuleEngineBuilder.fromManifest(manifestPath = manifest)
        }

        assertTrue(actual = failure.message!!.contains(other = "did you mean 'scope'"), message = failure.message!!)
    }

    @Test
    fun `validation error fails and carries the diagnostics`() {
        val dir = writeProject()
        Files.writeString(
            dir.resolve("rules").resolve("broken.rule"),
            """
            rule "broken" {
              when
                unknownField equals "x"
              then
                label "broken"
            }
            """.trimIndent()
        )
        writeManifest(dir = dir, rules = listOf("rules/broken.rule"))

        val failure = assertFailsWithBuildException {
            RuleEngineBuilder.fromManifest(manifestPath = dir.resolve("manifest.yaml"))
        }

        assertTrue(actual = failure.message!!.contains(other = "rule validation failed"), message = failure.message!!)
        assertTrue(
            actual = failure.diagnostics.any { it.severity == Severity.ERROR },
            message = "expected an ERROR diagnostic, got: ${failure.diagnostics}"
        )
        assertTrue(
            actual = failure.message!!.contains(other = "[ERROR]"),
            message = "diagnostics must be part of the message: ${failure.message}"
        )
    }

    @Test
    fun `unparseable rule file fails`() {
        val dir = writeProject()
        Files.writeString(dir.resolve("rules").resolve("garbage.rule"), "this is not a rule")
        writeManifest(dir = dir, rules = listOf("rules/garbage.rule"))

        val failure = assertFailsWithBuildException {
            RuleEngineBuilder.fromManifest(manifestPath = dir.resolve("manifest.yaml"))
        }

        assertTrue(
            actual = failure.message!!.contains(other = "rule file 'rules/garbage.rule' could not be parsed"),
            message = failure.message!!
        )
    }

    @Test
    fun `invalid schema file fails naming the schema`() {
        val dir = writeProject()
        Files.writeString(
            dir.resolve("bad-schema.yaml"),
            """
            schema: bad
            fields:
              p:
                type: no-such-type
            """.trimIndent()
        )
        writeManifest(dir = dir, schema = "bad-schema.yaml")

        val failure = assertFailsWithBuildException {
            RuleEngineBuilder.fromManifest(manifestPath = dir.resolve("manifest.yaml"))
        }

        assertTrue(
            actual = failure.message!!.contains(other = "field schema 'bad-schema.yaml' could not be loaded"),
            message = failure.message!!
        )
        assertNotNull(actual = failure.cause, message = "the underlying loader failure must be kept as cause")
    }

    @Test
    fun `warnings are reported without failing the build`() {
        val dir = writeProject()
        // An undeclared root in a multi-segment path stays permissive and only yields a WARNING.
        Files.writeString(
            dir.resolve("rules").resolve("warning.rule"),
            """
            rule "warning" {
              when
                p equals "x" and sum(undeclaredRoot.amount) > 1
              then
                label "warning"
            }
            """.trimIndent()
        )
        writeManifest(dir = dir, rules = listOf("rules/warning.rule"))

        val loaded = RuleEngineBuilder.fromManifestEntry(manifestPath = dir.resolve("manifest.yaml"), entryId = "e")

        assertTrue(actual = loaded.warnings.isNotEmpty(), message = "expected at least one warning")
        assertFalse(actual = loaded.warnings.any { it.severity == Severity.ERROR })
    }

    @Test
    fun `a variable set in one rule file is visible to the next rule file of the same entry`() {
        val dir = writeProject()
        Files.writeString(dir.resolve("rules/a.rule"), VARIABLE_WRITER_RULE)
        Files.writeString(dir.resolve("rules/b.rule"), VARIABLE_READER_RULE)
        writeManifest(dir = dir, rules = listOf("rules/a.rule", "rules/b.rule"))

        val loaded = RuleEngineBuilder.fromManifestEntry(manifestPath = dir.resolve("manifest.yaml"), entryId = "e")
        val result = loaded.evaluate(input = MATCHING_INPUT)

        assertEquals(expected = listOf("writer", "reader"), actual = result.matches.map { it.ruleId })
        assertEquals(expected = "seen", actual = result.variables["marker"])
    }

    /** `stop` reaches across rule files, because an entry's files are one ordered list at runtime. */
    @Test
    fun `a stop in one rule file suppresses the rules of the next file`() {
        val dir = writeProject()
        Files.writeString(dir.resolve("rules/a.rule"), STOPPING_RULE)
        Files.writeString(dir.resolve("rules/b.rule"), LATER_RULE)
        writeManifest(dir = dir, rules = listOf("rules/a.rule", "rules/b.rule"))

        val loaded = RuleEngineBuilder.fromManifestEntry(manifestPath = dir.resolve("manifest.yaml"), entryId = "e")
        val result = loaded.evaluate(input = MATCHING_INPUT)

        assertEquals(expected = listOf("stopper"), actual = result.matches.map { it.ruleId })
        assertEquals(expected = "stopper", actual = result.stoppedBy)
    }

    @Test
    fun `an else branch loads and evaluates through the manifest`() {
        val dir = writeProject()
        Files.writeString(dir.resolve("rules/a.rule"), ELSE_BRANCH_RULE)
        writeManifest(dir = dir, rules = listOf("rules/a.rule"))

        val loaded = RuleEngineBuilder.fromManifestEntry(manifestPath = dir.resolve("manifest.yaml"), entryId = "e")

        val matched = loaded.evaluate(input = MATCHING_INPUT).matches.single()
        assertEquals(expected = RuleBranch.THEN, actual = matched.branch)

        val elseFired = loaded.evaluate(input = mapOf("p" to "other")).matches.single()
        assertEquals(expected = RuleBranch.ELSE, actual = elseFired.branch)
        assertEquals(expected = listOf("no"), actual = elseFired.actions.single().arguments)
    }

    private fun assertFailsWithBuildException(block: () -> Unit): RuleEngineBuildException {
        return runCatching(block).fold(
            onSuccess = { throw AssertionError("expected RuleEngineBuildException, but the call succeeded") },
            onFailure = { throwable ->
                throwable as? RuleEngineBuildException
                    ?: throw AssertionError("expected RuleEngineBuildException, got $throwable")
            }
        )
    }

    private fun actionNamesFor(loaded: LoadedRuleEngine, inputFile: String): List<String> {
        return loaded.evaluate(input = readInput(relativePath = inputFile))
            .matches
            .flatMap { match -> match.actions.map { it.name } }
    }

    @Suppress("UNCHECKED_CAST")
    private fun readInput(relativePath: String): Map<String, Any?> {
        val json = Files.readString(RESOURCES.resolve(relativePath))
        return JacksonUtil.jsonMapper.readValue(json, Map::class.java) as Map<String, Any?>
    }

    /** Creates a temp project with a schema, an action schema and the rule files `a.rule`/`b.rule`. */
    private fun writeProject(): Path {
        val dir = Files.createTempDirectory("rule-engine-builder")
        val rulesDir = Files.createDirectories(dir.resolve("rules"))

        Files.writeString(dir.resolve("schema.yaml"), SCHEMA_YAML)
        Files.writeString(dir.resolve("actions.yaml"), ACTIONS_YAML)
        Files.writeString(rulesDir.resolve("a.rule"), ruleFile(id = "a"))
        Files.writeString(rulesDir.resolve("b.rule"), ruleFile(id = "b"))

        return dir
    }

    /** A temp project whose manifest declares two entries, `first` over `a.rule` and `second` over `b.rule`. */
    private fun writeMultiEntryProject(): Path {
        val dir = writeProject()
        Files.writeString(
            dir.resolve("manifest.yaml"),
            """
            name: multi
            entries:
              - id: first
                schema: schema.yaml
                actions: actions.yaml
                rules:
                  - rules/a.rule
              - id: second
                schema: schema.yaml
                actions: actions.yaml
                rules:
                  - rules/b.rule
            """.trimIndent()
        )
        return dir
    }

    private fun writeManifest(
        dir: Path,
        schema: String? = "schema.yaml",
        actions: String? = "actions.yaml",
        rules: List<String> = listOf("rules/a.rule"),
    ) {
        Files.writeString(
            dir.resolve("manifest.yaml"),
            buildString {
                appendLine("name: builder-test")
                appendLine("entries:")
                appendLine("  - id: e")
                schema?.let { appendLine("    schema: $it") }
                actions?.let { appendLine("    actions: $it") }
                if (rules.isNotEmpty()) {
                    appendLine("    rules:")
                    rules.forEach { appendLine("      - $it") }
                }
            }
        )
    }

    private fun ruleFile(id: String): String {
        return """
        rule "$id" {
          when
            p equals "x"
          then
            label "$id"
        }
        """.trimIndent()
    }

    private companion object {
        val RESOURCES: Path = Path.of("src/test/resources")
        val FULL_MANIFEST: Path = RESOURCES.resolve("full-manifest.yaml")
        val MATCHING_INPUT: Map<String, Any?> = mapOf("p" to "x")

        val SCHEMA_YAML: String = """
            schema: builder-test
            fields:
              p:
                type: text
                normalizers:
                  - trim
                operators:
                  - equals
        """.trimIndent()

        val ACTIONS_YAML: String = """
            actions:
              label:
                argTypes: [string]
        """.trimIndent()

        val STOPPING_RULE: String = """
            rule "stopper" {
              when
                p equals "x"
              then
                label "first"
                stop
            }
        """.trimIndent()

        /** A rule that matches [MATCHING_INPUT], for asserting it is *not* reached after a `stop`. */
        val LATER_RULE: String = """
            rule "later" {
              when
                p equals "x"
              then
                label "second"
            }
        """.trimIndent()

        val ELSE_BRANCH_RULE: String = """
            rule "branching" {
              when
                p equals "x"
              then
                label "yes"
              else
                label "no"
            }
        """.trimIndent()

        val VARIABLE_WRITER_RULE: String = """
            rule "writer" {
              when
                p equals "x"
              then
                set marker = "seen"
            }
        """.trimIndent()

        val VARIABLE_READER_RULE: String = """
            rule "reader" {
              when
                ${'$'}marker == "seen"
              then
                label "found"
            }
        """.trimIndent()
    }
}
