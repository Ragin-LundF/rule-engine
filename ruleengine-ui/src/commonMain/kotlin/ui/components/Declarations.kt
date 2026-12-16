package ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Divider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import ui.BorderColor
import ui.TextPrimary
import ui.TextSecondary
import ui.components.header.model.BadgeTone
import ui.theme.LocalWindowSize
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ResponsiveDimens

/** C-32 heading: the canvas's `h1` and its `.summary` line, with the summary's margins. */
@Suppress("FunctionNaming")
@Composable
internal fun CanvasHeading(title: String, summary: String) {
    Text(text = title, style = WorkbenchType.h1, color = TextPrimary)
    Text(
        text = summary,
        style = WorkbenchType.body,
        color = TextSecondary,
        modifier = Modifier.padding(top = CanvasDimens.SUMMARY_MARGIN_TOP, bottom = CanvasDimens.SUMMARY_MARGIN_BOTTOM),
    )
}

/**
 * C-32 row (`.divide` + `left fill section`): a 1 dp divider above a full-width button with section padding.
 * [actions] sit beside the button rather than inside it, so a row's own controls are not a button in a button.
 * Selection is `selected` on the button, which the desktop accessibility bridge reads.
 */
@Suppress("FunctionNaming")
@Composable
internal fun DeclarationRow(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Kind colour of the start rail; `null` keeps the row neutral. */
    accent: Color? = null,
    actions: @Composable () -> Unit = {},
    content: @Composable RowScope.() -> Unit,
) {
    val compact = ResponsiveDimens.isCompact(window = LocalWindowSize.current)
    Column(modifier = modifier.fillMaxWidth()) {
        Divider(color = BorderColor, thickness = ControlDimens.BORDER)
        Row(
            modifier = Modifier.accentRail(color = accent, shape = RectangleShape),
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.TAG_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WorkbenchButton(
                onClick = onClick,
                modifier = Modifier.weight(weight = 1f).semantics { this.selected = selected },
                restColor = TextPrimary,
                bordered = false,
                on = selected,
                paddingH = if (compact) CanvasDimens.SECTION_PADDING_COMPACT else CanvasDimens.SECTION_PADDING_H,
                paddingV = if (compact) CanvasDimens.SECTION_PADDING_COMPACT else CanvasDimens.SECTION_PADDING_V,
                alignment = Alignment.Start,
                content = { content() },
            )
            actions()
        }
    }
}

/** The end tag "N rules" (gray); a count of zero is a warning, because nothing uses the declaration. */
@Suppress("FunctionNaming")
@Composable
internal fun UsageChip(count: Int, zeroLabel: String) {
    when (count) {
        0 -> StatusBadge(label = zeroLabel, tone = BadgeTone.WARNING)
        1 -> InfoChip(label = "1 rule")
        else -> InfoChip(label = "$count rules")
    }
}
