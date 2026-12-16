package ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import ui.components.icons.WorkbenchIcon
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens

/**
 * Friendly accent (T-631): a thin rail at the start edge that names the *kind* of an element. [color] `null` draws
 * nothing. The rail is clipped to [shape], so it follows the corner radius and never changes the element's size.
 * Always pair it with a label, icon or tag: the colour never carries the meaning alone.
 */
fun Modifier.accentRail(
    color: Color?,
    shape: Shape = RoundedCornerShape(size = CanvasDimens.BOX_RADIUS),
): Modifier {
    if (color == null) {
        return this
    }
    return clip(shape = shape).drawWithContent {
        drawContent()
        drawRect(color = color, size = Size(width = CanvasDimens.ACCENT_RAIL_WIDTH.toPx(), height = size.height))
    }
}

/** A small tile in the kind colour: [soft] background, [color] icon. Decorative, so it has no description. */
@Composable
fun AccentTile(
    icon: ImageVector,
    color: Color,
    soft: Color,
    modifier: Modifier = Modifier,
    size: Dp = ControlDimens.ICON,
) {
    WorkbenchIcon(
        icon = icon,
        contentDescription = null,
        size = size,
        tint = color,
        modifier = modifier
            .background(color = soft, shape = RoundedCornerShape(size = ControlDimens.TAG_RADIUS))
            .padding(all = ControlDimens.TAG_PADDING_H),
    )
}

/** A tag in the kind colour (`.tag` shape): [text] names the kind, [color] only tints it. */
@Composable
fun AccentTag(
    text: String,
    color: Color,
    soft: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = WorkbenchType.tag,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .background(color = soft, shape = RoundedCornerShape(size = ControlDimens.TAG_RADIUS))
            .padding(horizontal = ControlDimens.TAG_PADDING_H, vertical = ControlDimens.TAG_PADDING_V),
    )
}
