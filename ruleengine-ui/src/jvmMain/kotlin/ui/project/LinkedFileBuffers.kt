package ui.project

import androidx.compose.ui.text.input.TextFieldValue
import ruleengine.manifest.ManifestPathResolver
import ruleengine.schema.ActionSchemaLoader
import ruleengine.schema.FieldSchemaLoader
import ui.editor.rules.RuleEditorState
import ui.project.model.ProjectEntry
import ui.project.model.ProjectFileKind
import ui.project.model.ProjectSession
import java.nio.file.Path

/**
 * Fills the schema or actions buffer from a linked file. Text, parsed model and saved baseline move
 * together: a buffer replaced only in part reads as edited, or parses as the file it no longer holds.
 * Rule files are not linked, so [ProjectFileKind.RULE] changes nothing.
 */
internal fun RuleEditorState.loadLinkedBuffer(
    kind: ProjectFileKind,
    content: String,
    fileName: String,
    dirtyState: ProjectDirtyState,
) {
    when (kind) {
        ProjectFileKind.SCHEMA -> {
            schemaText.value = content
            schemaFieldValue.value = TextFieldValue(text = content)
            parsedSchema.value = runCatching {
                FieldSchemaLoader.loadFromString(content = content, nameHint = fileName)
            }.getOrNull()
            dirtyState.markClean(key = ProjectDirtyState.SCHEMA, content = content)
        }

        ProjectFileKind.ACTIONS -> {
            actionSchemaText.value = content
            actionFieldValue.value = TextFieldValue(text = content)
            parsedActionSchema.value = runCatching { ActionSchemaLoader.loadFromString(content = content) }.getOrNull()
            dirtyState.markClean(key = ProjectDirtyState.ACTIONS, content = content)
        }

        ProjectFileKind.RULE -> Unit
    }
}

/** Empties the schema or actions buffer and forgets its baseline: no file stands behind it any more. */
internal fun RuleEditorState.clearLinkedBuffer(kind: ProjectFileKind, dirtyState: ProjectDirtyState) {
    when (kind) {
        ProjectFileKind.SCHEMA -> {
            schemaText.value = ""
            schemaFieldValue.value = TextFieldValue(text = "")
            parsedSchema.value = null
            dirtyState.forget(key = ProjectDirtyState.SCHEMA)
        }

        ProjectFileKind.ACTIONS -> {
            actionSchemaText.value = ""
            actionFieldValue.value = TextFieldValue(text = "")
            parsedActionSchema.value = null
            dirtyState.forget(key = ProjectDirtyState.ACTIONS)
        }

        ProjectFileKind.RULE -> Unit
    }
}

/** This entry pointing its schema or actions at [link]; null unlinks. */
internal fun ProjectEntry.withLink(kind: ProjectFileKind, link: String?): ProjectEntry {
    return when (kind) {
        ProjectFileKind.SCHEMA -> copy(schemaLink = link)
        ProjectFileKind.ACTIONS -> copy(actionsLink = link)
        ProjectFileKind.RULE -> this
    }
}

/** Where the open entry's schema or actions file lives, or null when it links none. */
internal fun ProjectSession.linkedPath(kind: ProjectFileKind): Path? {
    val link = if (kind == ProjectFileKind.SCHEMA) schemaLink else actionsLink
    return link?.let { ManifestPathResolver.resolveAllowingEscape(baseDir = root, relativePath = it) }
}
