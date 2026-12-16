package ui.project

import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.CoroutineScope
import ui.editor.rules.RuleEditorState
import ui.manifest.model.ManifestPathKind
import ui.project.model.ProjectFileKind
import ui.project.model.dialog.PendingProjectAction
import ui.project.model.dialog.ProjectDialog
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Linking and unlinking replace a buffer, so its unsaved edits are asked about first. */
class ProjectWorkspaceLinkTest {

    private val root: Path = createProject()
    private val shared: Path = Files.createTempDirectory("link-shared").resolve("shared-schema.yaml")
        .also { file -> Files.writeString(file, schemaText(name = "shared")) }
    private val state = RuleEditorState(scope = CoroutineScope(context = EmptyCoroutineContext))
    private val workspace = ProjectWorkspace(
        state = state,
        chooseManifestToOpen = { root.resolve("manifest.yaml") },
        chooseFileOfKind = { kind -> shared.takeIf { kind == ManifestPathKind.SCHEMA } },
    ).also { it.openProject() }

    @Test
    fun `linking over an unsaved schema edit asks, cancel keeps the edit, save writes it before linking`() {
        val edited = schemaText(name = "edited")
        state.schemaText.value = edited

        workspace.linkSchema()
        val asked = assertIs<ProjectDialog.UnsavedChanges>(value = workspace.dialog.value)
        assertEquals(
            expected = PendingProjectAction.LinkFile(kind = ProjectFileKind.SCHEMA, path = shared),
            actual = asked.pending,
        )
        workspace.dismissDialog()

        assertEquals(expected = edited, actual = state.schemaText.value)
        assertEquals(expected = SCHEMA_FILE, actual = workspace.session.value?.schemaLink)

        workspace.linkSchema()
        workspace.onUnsavedChangesSave(pending = asked.pending)

        assertEquals(expected = edited, actual = Files.readString(root.resolve(SCHEMA_FILE)))
        assertEquals(expected = schemaText(name = "shared"), actual = state.schemaText.value)
        assertTrue(actual = workspace.session.value?.schemaLink.orEmpty().endsWith(suffix = "shared-schema.yaml"))
    }

    /** Only the schema buffer is replaced, so an edited rule file is no reason to ask. */
    @Test
    fun `linking a schema with only rule edits links straight away`() {
        state.ruleValue.value = TextFieldValue(text = state.ruleValue.value.text + "\n# edited")

        workspace.linkSchema()

        assertNull(actual = workspace.dialog.value)
        assertEquals(expected = schemaText(name = "shared"), actual = state.schemaText.value)
        assertTrue(actual = state.ruleValue.value.text.endsWith(suffix = "# edited"))
    }

    @Test
    fun `unlinking an edited schema asks, and discard empties it`() {
        state.schemaText.value = schemaText(name = "edited")

        workspace.unlink(kind = ProjectFileKind.SCHEMA)
        val asked = assertIs<ProjectDialog.UnsavedChanges>(value = workspace.dialog.value)
        assertEquals(expected = schemaText(name = "edited"), actual = state.schemaText.value)

        workspace.onUnsavedChangesDiscard(pending = asked.pending)

        assertEquals(expected = "", actual = state.schemaText.value)
        assertNull(actual = workspace.session.value?.schemaLink)
    }

    @Test
    fun `unlinking an edited schema with save writes the edit first`() {
        val edited = schemaText(name = "edited")
        state.schemaText.value = edited

        workspace.unlink(kind = ProjectFileKind.SCHEMA)
        val asked = assertIs<ProjectDialog.UnsavedChanges>(value = workspace.dialog.value)
        workspace.onUnsavedChangesSave(pending = asked.pending)

        assertEquals(expected = edited, actual = Files.readString(root.resolve(SCHEMA_FILE)))
        assertEquals(expected = "", actual = state.schemaText.value)
        assertNull(actual = workspace.session.value?.schemaLink)
    }

    @Test
    fun `unlinking a schema with only rule edits unlinks straight away and keeps them`() {
        state.ruleValue.value = TextFieldValue(text = state.ruleValue.value.text + "\n# edited")

        workspace.unlink(kind = ProjectFileKind.SCHEMA)

        assertNull(actual = workspace.dialog.value)
        assertNull(actual = workspace.session.value?.schemaLink)
        assertTrue(actual = state.ruleValue.value.text.endsWith(suffix = "# edited"))
    }

    private fun createProject(): Path {
        val project = Files.createTempDirectory("link-workspace")
        Files.createDirectories(project.resolve("rules"))
        Files.createDirectories(project.resolve("schemas"))
        Files.writeString(project.resolve(SCHEMA_FILE), schemaText(name = "own"))
        Files.writeString(
            project.resolve("rules/main.rule"),
            """
                rule "main-rule" {
                  when purpose equals "rent"
                  then label "rent"
                }

            """.trimIndent(),
        )
        Files.writeString(
            project.resolve("manifest.yaml"),
            """
                entries:
                  - id: default
                    schema: $SCHEMA_FILE
                    rules:
                      - rules/main.rule

            """.trimIndent(),
        )
        return project
    }

    private fun schemaText(name: String): String {
        return """
            schema: $name
            fields:
              purpose:
                type: text

        """.trimIndent()
    }

    private companion object {
        const val SCHEMA_FILE = "schemas/schema.yaml"
    }
}
