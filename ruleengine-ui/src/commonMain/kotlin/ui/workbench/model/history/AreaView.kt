package ui.workbench.model.history

import ui.workbench.model.mode.ActionMode
import ui.workbench.model.mode.ManifestMode
import ui.workbench.model.mode.RuleMode
import ui.workbench.model.mode.SchemaMode

/**
 * The area a location is in, together with that area's mode.
 *
 * One type instead of an area plus four mode fields: a location remembers only the mode of the area it
 * shows, so a mode changed meanwhile in another area is neither restored nor makes two locations differ.
 */
sealed interface AreaView {
    data class Rules(val mode: RuleMode) : AreaView

    data class Schema(val mode: SchemaMode) : AreaView

    data class Actions(val mode: ActionMode) : AreaView

    data class Manifest(val mode: ManifestMode) : AreaView

    data object Samples : AreaView

    data object Settings : AreaView
}
