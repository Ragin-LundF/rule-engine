package ui.project

import ui.editor.rules.RuleEditorState
import ui.editor.rules.model.StatusKind
import ui.project.model.ProjectSession

/** Says plainly what opened, including what could not be found, rather than a flat "loaded". */
internal fun RuleEditorState.reportOpened(session: ProjectSession) {
    val missing = session.missingFiles
    if (missing.isEmpty()) {
        setStatus(
            msg = "Opened ${session.displayName} — ${session.ruleFiles.size} rule file(s)",
            kind = StatusKind.SUCCESS,
        )
        return
    }
    setStatus(
        msg = "Opened ${session.displayName} — ${missing.size} referenced file(s) missing: " +
            missing.joinToString(separator = ", ") { it.relativePath },
        kind = StatusKind.ERROR,
    )
}
