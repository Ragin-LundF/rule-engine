package ui.autocompletion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import ui.BgElevated
import ui.BgHover
import ui.BorderColor
import ui.TextMuted
import ui.TextPrimary
import ui.TextSecondary
import ui.autocompletion.model.CompletionItem
import ui.theme.PanelType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.PanelDimens

/** Floating dropdown showing autocomplete suggestions. */
@Composable
public fun AutoCompleteDropdown(
    suggestions: List<CompletionItem>,
    selectedIndex: Int,
    onSelect: (CompletionItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(PanelDimens.DROPDOWN_WIDTH)
            .shadow(PanelDimens.DROPDOWN_ELEVATION, RoundedCornerShape(PanelDimens.RADIUS_6))
            .clip(RoundedCornerShape(PanelDimens.RADIUS_6))
            .background(BgElevated)
            .border(ControlDimens.BORDER, BorderColor, RoundedCornerShape(PanelDimens.RADIUS_6)),
    ) {
        suggestions.forEachIndexed { idx, item ->
            SuggestionRow(
                item = item,
                selected = idx == selectedIndex,
                onSelect = { onSelect(item) },
            )
        }
    }
}

/**
 * One suggestion: a kind badge, the label, an optional hint, and a `tab` marker on the selected row.
 *
 * The marker only appears on the selection because Tab accepts whatever is highlighted — showing it
 * on every row would suggest each has its own shortcut.
 */
@Suppress("FunctionNaming", "LongMethod")
@Composable
private fun SuggestionRow(item: CompletionItem, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) BgHover else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onSelect)
            .padding(horizontal = PanelDimens.SPACE_10, vertical = PanelDimens.SPACE_5),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PanelDimens.SPACE_6),
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(PanelDimens.RADIUS_3))
                .background(kindColor(item.kind).copy(alpha = 0.15f))
                .padding(horizontal = PanelDimens.SPACE_4, vertical = PanelDimens.SPACE_1),
        ) {
            Text(
                text = kindLabel(item.kind),
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = PanelType.DROPDOWN_BADGE,
                    fontWeight = FontWeight.Medium,
                    color = kindColor(item.kind),
                ),
            )
        }
        Text(
            text = item.label,
            style = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = PanelType.DROPDOWN_LABEL,
                color = if (selected) TextPrimary else TextSecondary,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            ),
            modifier = Modifier.weight(1f),
        )
        if (item.hint.isNotEmpty()) {
            Text(
                text = item.hint,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = PanelType.DROPDOWN_DETAIL,
                    color = TextMuted,
                ),
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(PanelDimens.RADIUS_3))
                    .border(ControlDimens.BORDER, BorderColor, RoundedCornerShape(PanelDimens.RADIUS_3))
                    .padding(horizontal = PanelDimens.SPACE_4, vertical = PanelDimens.SPACE_1),
            ) {
                Text("tab", style = TextStyle(fontSize = PanelType.DROPDOWN_BADGE, color = TextMuted))
            }
        }
    }
}

