package ui.workbench.inspector

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import ui.AccentCyan
import ui.AccentCyanSoft
import ui.AccentPurple
import ui.AccentPurpleSoft
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.components.icons.WorkbenchIcons

/** What the inspector shows; its colour tints the tile of every section header (T-631). */
internal enum class InspectorKind(val icon: ImageVector) {
    RULE(icon = WorkbenchIcons.Rules),
    FIELD(icon = WorkbenchIcons.Schema),
    ACTION(icon = WorkbenchIcons.Actions),
    ;

    val color: Color
        get() = when (this) {
            RULE -> PrimaryBlue
            FIELD -> AccentCyan
            ACTION -> AccentPurple
        }

    val soft: Color
        get() = when (this) {
            RULE -> PrimaryGlow
            FIELD -> AccentCyanSoft
            ACTION -> AccentPurpleSoft
        }
}
