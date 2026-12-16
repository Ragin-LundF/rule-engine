package ui.project.model.dialog

import ui.manifest.model.ManifestEditorState
import ui.project.model.ProjectFileKind
import java.nio.file.Path

/** What to resume once the unsaved-changes question has been answered. */
sealed interface PendingProjectAction {

    data object OpenProject : PendingProjectAction

    data object NewProject : PendingProjectAction

    data object CloseWindow : PendingProjectAction

    /** Carries the target, so answering the question does not lose which entry was being opened. */
    data class SwitchEntry(val entryId: String) : PendingProjectAction

    /** "New entry…" waits too: nothing is added until the question is answered. */
    data class AddEntry(val entryId: String) : PendingProjectAction

    /** Removing the open entry opens another one, so the removal question waits behind this one. */
    data class RemoveEntry(val entryId: String) : PendingProjectAction

    /**
     * A Manifest-area edit that changes a path of the open entry, which reloads its files.
     *
     * [basis] is the manifest the edit was made on. A save in between can change it (a first save
     * writes new paths, "Copy into project" relinks), and the edit applied over that would undo it.
     */
    data class ApplyManifest(val edited: ManifestEditorState, val basis: ManifestEditorState) : PendingProjectAction

    /** Linking a schema or actions file replaces that buffer with the file's content. */
    data class LinkFile(val kind: ProjectFileKind, val path: Path) : PendingProjectAction

    /** Unlinking empties that buffer. */
    data class UnlinkFile(val kind: ProjectFileKind) : PendingProjectAction
}
