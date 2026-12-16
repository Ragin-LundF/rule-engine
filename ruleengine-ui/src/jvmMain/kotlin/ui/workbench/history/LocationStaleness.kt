package ui.workbench.history

import ui.editor.rules.RuleEditorState
import ui.findRuleHeader
import ui.workbench.model.history.WorkbenchLocation

/**
 * Whether a recorded location is gone for good: its entry, its file in that entry, or its rule's header in
 * the file's text. Text rather than a parse, so a file that is only half-typed right now does not lose its
 * places. A file of another entry is not read, so its rules count as present.
 */
internal class LocationStaleness(private val state: RuleEditorState) {

    fun isStale(location: WorkbenchLocation): Boolean {
        val manifest = state.parsedManifest.value
        if (manifest != null && location.entryId != null) {
            val entry = manifest.entries.find { candidate -> candidate.id == location.entryId } ?: return true
            if (location.ruleFile != null && location.ruleFile !in entry.rules) {
                return true
            }
        }
        val ruleId = location.ruleId ?: return false
        val text = ruleTextOf(location = location) ?: return false
        return findRuleHeader(fullText = text, ruleId = ruleId) == null
    }

    private fun ruleTextOf(location: WorkbenchLocation): String? {
        if (location.entryId != state.selectedManifestEntry.value) {
            return null
        }
        val shown = state.selectedManifestRuleFile.value.takeUnless { state.showAllRules.value }
        return when (location.ruleFile) {
            shown -> state.ruleValue.value.text
            null -> null
            else -> state.inMemoryRuleFiles.value[location.ruleFile]
        }
    }
}
