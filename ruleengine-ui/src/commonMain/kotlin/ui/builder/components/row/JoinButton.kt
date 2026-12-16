package ui.builder.components.row

import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.PrimaryBlue
import ui.components.ButtonLabel
import ui.components.WithTooltip
import ui.components.WorkbenchButton
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens

/**
 * The join to the row before, as the row's own `join` button: one press switches AND and OR.
 *
 * Inside the row rather than a row of its own, so a five-condition rule does not spend half its height on joins.
 * [description] names the button where its label alone would not say which join it switches.
 */
@Suppress("FunctionNaming")
@Composable
internal fun JoinButton(join: String, onToggle: () -> Unit, description: String? = null) {
    val isOr = join == "or"
    WithTooltip(text = if (isOr) "Switch to AND" else "Switch to OR", modifier = Modifier) {
        WorkbenchButton(
            onClick = onToggle,
            modifier = Modifier.widthIn(min = CanvasDimens.JOIN_MIN_WIDTH).semantics {
                if (description != null) contentDescription = description
            },
            restColor = PrimaryBlue,
            bordered = false,
            paddingH = CanvasDimens.ROW_BUTTON_PADDING_H,
            paddingV = CanvasDimens.ROW_BUTTON_PADDING_V,
            minHeight = CanvasDimens.ROW_BUTTON_MIN_HEIGHT,
        ) { color ->
            ButtonLabel(text = if (isOr) "OR" else "AND", color = color, style = WorkbenchType.join)
        }
    }
}
