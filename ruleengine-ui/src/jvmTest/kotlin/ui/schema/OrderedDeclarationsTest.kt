package ui.schema

import ruleengine.core.domain.dto.field.FieldType
import ruleengine.schema.ActionSchemaLoader
import ruleengine.schema.FieldSchemaLoader
import ui.actions.ActionIssues
import ui.actions.ActionSchemaYamlBridge
import ui.actions.model.ActionEditorState
import ui.actions.model.EditableAction
import ui.schema.model.EditableField
import ui.schema.model.SchemaEditorState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * The declarations the visual editor used to render as
 * unordered sets of tick-boxes: an action's argument list and a field's normalizer chain.
 *
 * These are the correctness half of the visual-editor rework: not "the chips looked wrong" but "the
 * control could not express what the file means". Every
 * assertion below goes through the real bridge and the real loader, so the round trip is the subject
 * rather than the editor model on its own.
 */
class OrderedDeclarationsTest {

    // ── an action's argTypes: none or one ─────────────────────────────────

    private fun actionsYaml(vararg argTypes: String): String = ActionSchemaYamlBridge.toYaml(
        state = ActionEditorState(actions = listOf(EditableAction(name = "audit", argTypes = argTypes.toList()))),
    )

    private fun loadedArgTypes(yaml: String): List<String> =
        ActionSchemaLoader.loadFromString(content = yaml)
            .actions
            .getValue(key = "audit")
            .argTypes
            .map { type -> type.name.lowercase() }

    @Test
    fun `one argument survives the round trip`() {
        val yaml = actionsYaml("integer")

        assertEquals(expected = listOf("integer"), actual = loadedArgTypes(yaml = yaml))
    }

    /** The schema still loads, so the editor can show the action and its issue instead of going read-only. */
    @Test
    fun `two arguments load into the editable state and are reported as an action issue`() {
        val state = ActionSchemaYamlBridge.fromYaml(yaml = actionsYaml("string", "integer"))

        assertFalse(actual = state.isReadOnly)
        assertEquals(expected = listOf("string", "integer"), actual = state.actions.single().argTypes)
        assertEquals(expected = IssueLevel.ERROR, actual = ActionIssues.of(state = state).single().level)
    }

    @Test
    fun `an action with no arguments stays an action with no arguments`() {
        val yaml = actionsYaml()

        assertTrue(actual = loadedArgTypes(yaml = yaml).isEmpty())
    }

    // ── a field's normalizers: an ordered chain ───────────────────────────────

    private fun schemaYaml(vararg normalizers: String): String = FieldSchemaYamlBridge.toYaml(
        state = SchemaEditorState(
            schemaName = "s",
            fields = listOf(
                EditableField(
                    path = "purpose",
                    type = FieldType.TEXT,
                    normalizers = normalizers.toList(),
                    operators = listOf("equals"),
                ),
            ),
        ),
    )

    private fun loadedNormalizers(yaml: String): List<String> =
        FieldSchemaLoader.loadFromString(content = yaml, nameHint = "s")
            .fields
            .values
            .first()
            .normalizers
            .map { id -> id.value }

    @Test
    fun `the normalizer chain keeps its order through the round trip`() {
        val yaml = schemaYaml("trim", "collapse_whitespace", "lowercase")

        assertEquals(
            expected = listOf("trim", "collapse_whitespace", "lowercase"),
            actual = loadedNormalizers(yaml = yaml),
        )
    }

    /**
     * The counter-example `NormalizerRegistry.applyAll` documents: with `collapse_whitespace` between
     * them, `trim` first and `lowercase` first are not the same chain — so the two orders must be two
     * different files.
     */
    @Test
    fun `reordering the chain changes the file`() {
        val first = schemaYaml("trim", "collapse_whitespace", "lowercase")
        val second = schemaYaml("lowercase", "collapse_whitespace", "trim")

        assertNotEquals(illegal = first, actual = second)
        assertEquals(
            expected = listOf("lowercase", "collapse_whitespace", "trim"),
            actual = loadedNormalizers(yaml = second),
        )
    }

    /** Every id the editor offers is one the registry accepts — otherwise the schema will not load. */
    @Test
    fun `every offered normalizer loads`() {
        val yaml = schemaYaml(*KnownNormalizers.toTypedArray())

        assertEquals(expected = KnownNormalizers, actual = loadedNormalizers(yaml = yaml))
    }
}
