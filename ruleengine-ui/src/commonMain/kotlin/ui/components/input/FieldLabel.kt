package ui.components.input

import androidx.compose.foundation.layout.width
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import ui.TextSecondary
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens

/**
 * C-03 label: the `small` style in the secondary text colour. Above its field it wraps like the CSS block
 * label; in the [gutter] beside a field (wide inspector) it is one end-aligned line, ellipsized.
 */
@Composable
fun FieldLabel(
    text: String,
    modifier: Modifier = Modifier,
    gutter: Boolean = false,
) {
    if (!gutter) {
        Text(text = text, style = WorkbenchType.small, color = TextSecondary, modifier = modifier)
        return
    }
    Text(
        text = text,
        style = WorkbenchType.small,
        color = TextSecondary,
        textAlign = TextAlign.End,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.width(width = ControlDimens.LABEL_GUTTER),
    )
}
