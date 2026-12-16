package ui.components.icons

import androidx.compose.foundation.layout.size
import androidx.compose.material.Icon
import androidx.compose.material.LocalContentAlpha
import androidx.compose.material.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import ui.theme.dimens.ControlDimens

/**
 * One of [WorkbenchIcons], tinted like Material's `Icon` (content colour and alpha) unless [tint] says otherwise.
 * [contentDescription] has no default on purpose: pass the accessible name, or `null` when the icon is
 * decorative (a label beside it already says the same).
 */
@Composable
fun WorkbenchIcon(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = ControlDimens.ICON,
    tint: Color = LocalContentColor.current.copy(alpha = LocalContentAlpha.current),
) {
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        modifier = modifier.size(size = size),
        tint = tint,
    )
}
