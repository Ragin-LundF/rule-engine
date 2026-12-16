package ui.workbench.model.history

import ui.workbench.model.InspectorItem

/**
 * Where the author was: a snapshot the location history can restore through the existing writers.
 *
 * It holds addresses only, never document text, so going back can never revert an edit.
 *
 * @property entryId the manifest entry, `null` without a manifest.
 * @property ruleFile the open rule file relative to the manifest, `null` for the whole entry buffer.
 * @property view the area and its mode.
 * @property ruleId the workbench's selected rule at that moment (also recorded outside the Rules area),
 *   `null` when none is selected.
 * @property inspectorItem the selection, including its drill path ([InspectorItem.Condition.steps]).
 * @property canvasScroll the canvas scroll offset in pixels.
 * @property rowAnchor where [inspectorItem]'s row sits in the rule, when it is a row.
 */
data class WorkbenchLocation(
    val entryId: String?,
    val ruleFile: String?,
    val view: AreaView,
    val ruleId: String?,
    val inspectorItem: InspectorItem? = null,
    val canvasScroll: Int = 0,
    val rowAnchor: RowAnchor? = null,
)
