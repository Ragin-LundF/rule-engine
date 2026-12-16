package ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import ui.BgElevated
import ui.BorderColor
import ui.theme.LocalWindowSize
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ResponsiveDimens

/**
 * A `.box` holding one `.section`: paper, 1 dp line border, 10 dp corners, section padding inside (10 at ≤ 1350).
 */
@Composable
fun PanelCard(
    modifier: Modifier = Modifier,
    /** `.box.pad` (18 dp all round) instead of the section padding. */
    padded: Boolean = false,
    /** Kind colour of the start rail; `null` keeps the card neutral. */
    accent: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(size = CanvasDimens.BOX_RADIUS)
    val compact = ResponsiveDimens.isCompact(window = LocalWindowSize.current)
    val paddingH = when {
        padded -> ControlDimens.PAD
        compact -> CanvasDimens.SECTION_PADDING_COMPACT
        else -> CanvasDimens.SECTION_PADDING_H
    }
    val paddingV = when {
        padded -> ControlDimens.PAD
        compact -> CanvasDimens.SECTION_PADDING_COMPACT
        else -> CanvasDimens.SECTION_PADDING_V
    }
    Surface(
        modifier = modifier
            .clip(shape = shape)
            .border(width = ControlDimens.BORDER, color = BorderColor, shape = shape)
            .accentRail(color = accent),
        color = BgElevated,
        shape = shape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // CSS sizes are border-box; Compose's border draws over the padding, so the padding carries it.
                .padding(
                    horizontal = paddingH + ControlDimens.BORDER,
                    vertical = paddingV + ControlDimens.BORDER,
                ),
            content = content,
        )
    }
}
