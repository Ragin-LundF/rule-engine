package ui.components.style

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import ui.PrimaryBlue
import ui.theme.dimens.ShellDimens

/**
 * `box-shadow: inset 3px 0 var(--primary)` of the selected navigator rule, the inline editor and the active
 * code line: a full-height bar on the start edge, behind the content. Place it after the background. A caller
 * with a border applies it inside the border padding (after `padding(border width)`): an inset shadow starts
 * inside the border, and before that padding the bar would paint over the border.
 */
fun Modifier.startAccentBar(): Modifier {
    return drawBehind {
        val width = ShellDimens.SELECTED_BAR.toPx()
        val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
        drawRect(
            color = PrimaryBlue,
            topLeft = Offset(x = left, y = 0f),
            size = Size(width = width, height = size.height),
        )
    }
}
