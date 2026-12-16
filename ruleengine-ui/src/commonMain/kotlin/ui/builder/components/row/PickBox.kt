package ui.builder.components.row

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.BgSurface
import ui.TextOnPrimary
import ui.TextSecondary
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.components.style.focusRing
import ui.theme.BrandColors
import ui.theme.dimens.ControlDimens

/** A 16 dp checkbox named [label]: a row's pick for "Group N rows", a field picked in the add-source dialog. */
@Suppress("FunctionNaming")
@Composable
internal fun PickBox(checked: Boolean, label: String, onToggle: () -> Unit) {
    val shape = RoundedCornerShape(size = ControlDimens.CHECKBOX_RADIUS)
    Box(
        modifier = Modifier
            .size(size = ControlDimens.CHECKBOX)
            .clip(shape = shape)
            .background(color = if (checked) PICK_BOX_FILL else BgSurface)
            .focusRing(shape = shape)
            .border(width = ControlDimens.BORDER, color = if (checked) PICK_BOX_FILL else TextSecondary, shape = shape)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            WorkbenchIcon(
                icon = WorkbenchIcons.Check,
                contentDescription = null,
                size = ControlDimens.CHECKBOX,
                tint = pickBoxCheck,
            )
        }
    }
}

/**
 * The ticked pick box: the primary button's fill in both themes. Dark `PrimaryBlue` is pale, and a white check on
 * it is under 2:1.
 */
internal val PICK_BOX_FILL: Color = BrandColors.PRIMARY_FILL

/** The tick on [PICK_BOX_FILL]. */
internal val pickBoxCheck: Color get() = TextOnPrimary
