package ui.project.manifest

import ui.manifest.model.EditableManifestEntry
import ui.manifest.model.ManifestEditorState
import ui.project.model.ProjectEntry
import ui.project.model.ProjectSession

/**
 * Translates between the session — the project as the workspace holds it — and the manifest editor's
 * own state.
 *
 * The session is the single source of truth: the manifest text and the parsed model shown elsewhere
 * are produced from it, and the Manifest area's edits come back through here rather than being
 * written into a second, competing copy that the saver would then discard.
 */
fun ProjectSession.toEditorState(): ManifestEditorState {
    return ManifestEditorState(
        name = manifestName ?: displayName,
        entries = entries.map { entry ->
            EditableManifestEntry(
                id = entry.id,
                schemaPath = entry.schemaLink.orEmpty(),
                actionsPath = entry.actionsLink.orEmpty(),
                rulePaths = entry.ruleFiles,
                scope = entry.scope.orEmpty(),
                missingCollections = entry.missingCollections,
            )
        },
    )
}

fun ManifestEditorState.toProjectEntries(): List<ProjectEntry> {
    return entries.map { entry ->
        // Trimmed like the YAML bridge trims, so the session and the file on disk never disagree
        // about what a path or a scope is.
        ProjectEntry(
            id = entry.id.trim(),
            schemaLink = entry.schemaPath.trim().takeIf { it.isNotBlank() },
            actionsLink = entry.actionsPath.trim().takeIf { it.isNotBlank() },
            ruleFiles = entry.rulePaths.map { it.trim() }.filter { it.isNotBlank() },
            scope = entry.scope.trim().takeIf { it.isNotBlank() },
            missingCollections = entry.missingCollections,
        )
    }
}

/**
 * This session with the Manifest area's edits applied, or null when the open entry cannot be told apart
 * in them, or shares its id with another — applying would silently drop it, switch to another one, or
 * save into another one's files.
 *
 * A blank id is kept rather than filtered out: it is a manifest issue to show and fix, and dropping it
 * here dropped the entry, files and all, from the manifest.
 */
fun ProjectSession.withManifestEdits(edited: ManifestEditorState): ProjectSession? {
    val edits = edited.toProjectEntries()
    // The session addresses its open entry by id, so a shared one would point saves at the wrong entry.
    val active = openEntryIn(edits = edits)?.takeIf { open -> edits.count { it.id == open.id } == 1 } ?: return null
    return copy(
        entries = edits,
        activeEntryId = active.id,
        manifestName = edited.name.takeIf { it.isNotBlank() },
    )
}

/**
 * The open entry among [edits]: by id when exactly one entry has it, or — only while the entry count is
 * unchanged — by position, because the form edits entries in place and a renamed open entry keeps its
 * place. A shared id (a sibling renamed to it, two cleared ids) names no entry in particular, and once
 * entries were inserted or deleted a position names another entry.
 */
private fun ProjectSession.openEntryIn(edits: List<ProjectEntry>): ProjectEntry? {
    edits.singleOrNull { it.id == activeEntryId }?.let { return it }
    if (edits.size != entries.size) return null
    return edits.getOrNull(index = entries.indexOfFirst { it.id == activeEntryId })
}

/** Only a change to what the active entry points at can invalidate the buffers on screen. */
fun ProjectSession.activePathsDifferFrom(other: ProjectSession): Boolean {
    return active.schemaLink != other.active.schemaLink ||
            active.actionsLink != other.active.actionsLink ||
            active.ruleFiles != other.active.ruleFiles
}
