package ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import ui.AccentGreen
import ui.AccentGreenSoft
import ui.AccentOrange
import ui.AccentOrangeSoft
import ui.AccentRed
import ui.AccentRedSoft
import ui.Bg
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.TextSecondary
import ui.components.header.model.BadgeTone
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens

/**
 * C-02 tag (`.tag` plus its tone class): a short status label such as "valid", "invalid" or "draft". The tone
 * only colours it; the label always says what it means, so the colour never carries the meaning alone.
 * [inButton] takes the button's tighter line height, as a tag inside a CSS button does.
 */
@Composable
fun StatusBadge(
    label: String,
    tone: BadgeTone,
    modifier: Modifier = Modifier,
    inButton: Boolean = false,
) {
    val (text, background) = tonePair(tone = tone)
    Text(
        text = label,
        style = if (inButton) WorkbenchType.tagInButton else WorkbenchType.tag,
        color = text,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .background(color = background, shape = RoundedCornerShape(size = ControlDimens.TAG_RADIUS))
            .padding(horizontal = ControlDimens.TAG_PADDING_H, vertical = ControlDimens.TAG_PADDING_V),
    )
}

/**
 * A read-only count or fact for tables and lists: the `gray` tag.
 */
@Composable
fun InfoChip(
    label: String,
    modifier: Modifier = Modifier,
) {
    StatusBadge(label = label, tone = BadgeTone.NEUTRAL, modifier = modifier)
}

/**
 * C-02 cap (`.cap`): a small uppercase heading above a group, e.g. "Earlier variables".
 */
@Composable
fun Cap(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        style = WorkbenchType.cap,
        color = TextSecondary,
        modifier = modifier,
    )
}

/** Text and background of a tone (design-tokens §2.4). */
internal fun tonePair(tone: BadgeTone): Pair<Color, Color> {
    return when (tone) {
        BadgeTone.INFO -> PrimaryBlue to PrimaryGlow
        BadgeTone.SUCCESS -> AccentGreen to AccentGreenSoft
        BadgeTone.NEUTRAL -> TextSecondary to Bg
        BadgeTone.WARNING -> AccentOrange to AccentOrangeSoft
        BadgeTone.ERROR -> AccentRed to AccentRedSoft
    }
}
