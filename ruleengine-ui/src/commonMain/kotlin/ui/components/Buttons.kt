package ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import ui.AccentRed
import ui.BgSurface
import ui.BorderColor
import ui.PrimaryBlue
import ui.PrimaryGlow
import ui.TextOnPrimary
import ui.TextPrimary
import ui.TextSecondary
import ui.components.icons.WorkbenchIcon
import ui.components.style.focusRing
import ui.theme.BrandColors
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens

/**
 * Primary action button (`.primary`): brand fill, white text, brighter fill on hover.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    WorkbenchButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        restColor = TextOnPrimary,
        primary = true,
        // PrimaryBlue would vanish on the light theme's primary fill; the prototype accepts that, we do not.
        ringColor = TextOnPrimary,
    ) { color ->
        ButtonLabel(text = text, color = color)
    }
}

/**
 * Default button: transparent fill and a 1 dp border; [flat] drops the border, [danger] colours the text red.
 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    flat: Boolean = false,
    danger: Boolean = false,
) {
    WorkbenchButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        restColor = if (danger) AccentRed else TextPrimary,
        bordered = !flat,
    ) { color ->
        ButtonLabel(text = text, color = color)
    }
}

/**
 * Toolbar button: [PrimaryButton] when [primary], otherwise [SecondaryButton].
 */
@Composable
fun ToolbarButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
) {
    if (primary) {
        PrimaryButton(
            text = label,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
        )
    } else {
        SecondaryButton(
            text = label,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
        )
    }
}

/**
 * Small inline action: a `link` (primary-coloured text, tight padding), or a flat `icon` button when [icon] is
 * given — then [text] is its tooltip and accessible name. [primary] shows it switched on; a [muted] icon rests in
 * the secondary text colour.
 */
@Composable
fun TinyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    muted: Boolean = false,
) {
    if (icon == null) {
        WorkbenchButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            restColor = PrimaryBlue,
            bordered = false,
            on = primary,
            paddingH = ControlDimens.LINK_PADDING_H,
            paddingV = ControlDimens.LINK_PADDING_V,
        ) { color ->
            ButtonLabel(text = text, color = color)
        }
        return
    }
    WithTooltip(text = text, modifier = modifier) {
        WorkbenchButton(
            onClick = onClick,
            modifier = Modifier,
            enabled = enabled,
            restColor = if (muted) TextSecondary else TextPrimary,
            bordered = false,
            on = primary,
            paddingH = ControlDimens.ICON_BUTTON_PADDING,
            paddingV = ControlDimens.ICON_BUTTON_PADDING,
        ) { color ->
            WorkbenchIcon(icon = icon, contentDescription = text, tint = color)
        }
    }
}

/**
 * C-01 for every variant. Hover and [on] show `PrimaryBlue` on `PrimaryGlow` without a border (a primary
 * button only brightens its fill); disabled fades the whole button and ignores hover. [inside] applies within
 * the border and outside the padding, where an inset `box-shadow` paints (the navigator's selected start bar).
 */
@Suppress("FunctionNaming")
@Composable
internal fun WorkbenchButton(
    onClick: () -> Unit,
    modifier: Modifier,
    restColor: Color,
    enabled: Boolean = true,
    primary: Boolean = false,
    bordered: Boolean = true,
    on: Boolean = false,
    ringColor: Color = PrimaryBlue,
    paddingH: Dp = ControlDimens.CONTROL_PADDING_H,
    paddingV: Dp = ControlDimens.CONTROL_PADDING_V,
    alignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    minHeight: Dp = ControlDimens.CONTROL_MIN_HEIGHT,
    inside: Modifier = Modifier,
    content: @Composable RowScope.(Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val active = enabled && hovered
    val highlighted = !primary && (active || on)
    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)
    val fill = when {
        primary -> if (active) BrandColors.PRIMARY_FILL_HOVER else BrandColors.PRIMARY_FILL
        highlighted -> PrimaryGlow
        else -> Color.Transparent
    }
    val border = when {
        primary -> fill
        bordered && !highlighted -> BorderColor
        else -> Color.Transparent
    }
    Row(
        modifier = modifier
            .alpha(alpha = if (enabled) 1f else ControlDimens.DISABLED_ALPHA)
            .defaultMinSize(minHeight = minHeight)
            .clip(shape = shape)
            .background(color = fill)
            // Before the border: a border paints over what follows it, and would hide half the ring.
            .focusRing(shape = shape, color = ringColor)
            .border(width = ControlDimens.BORDER, color = border, shape = shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            // CSS sizes are border-box; Compose's border draws over the padding, so the padding carries it.
            .padding(all = ControlDimens.BORDER)
            .then(other = inside)
            .padding(horizontal = paddingH, vertical = paddingV),
        horizontalArrangement = Arrangement.spacedBy(
            space = ControlDimens.CONTROL_GAP,
            alignment = alignment,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content(if (highlighted) PrimaryBlue else restColor)
    }
}

/**
 * A button's caption.
 *
 * Single-line and non-wrapping, which is not cosmetic: a `Row` of buttons narrower than their
 * combined width squeezes the last one, and a wrapping caption then renders one letter per line —
 * a column of characters where a button should be. Refusing to wrap keeps the button a button, and
 * the toolbar that holds it scrolls instead.
 */
@Suppress("FunctionNaming")
@Composable
internal fun ButtonLabel(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    overflow: TextOverflow = TextOverflow.Clip,
    style: TextStyle = WorkbenchType.button,
) {
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = overflow,
        modifier = modifier,
    )
}

/** The prototype's `title` tooltip; it has no CSS of its own, so it borrows the control tokens. */
@OptIn(ExperimentalFoundationApi::class)
@Suppress("FunctionNaming")
@Composable
internal fun WithTooltip(text: String, modifier: Modifier, content: @Composable () -> Unit) {
    TooltipArea(
        tooltip = {
            Text(
                text = text,
                style = WorkbenchType.small,
                color = TextPrimary,
                modifier = Modifier
                    .clip(shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS))
                    .background(color = BgSurface)
                    .border(
                        width = ControlDimens.BORDER,
                        color = BorderColor,
                        shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS),
                    )
                    .padding(horizontal = ControlDimens.LINK_PADDING_H, vertical = ControlDimens.LINK_PADDING_V),
            )
        },
        modifier = modifier,
        content = content,
    )
}

/**
 * C-16's NOT toggle: a C-01 button that is `on` while set and reads "✓ NOT". Desktop accessibility reads the
 * toggle state, not a state description. Disabled, it fades and names [disabledReason] in its tooltip and
 * content description. A disabled button cannot take focus, so the caller also shows the reason as visible text.
 */
@Suppress("FunctionNaming")
@Composable
fun ToggleButton(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    disabledReason: String? = null,
    /** The accessible name when [label] alone does not say what the toggle changes (one of several "NOT"s). */
    description: String? = null,
) {
    val reason = disabledReason?.takeIf { !enabled }
    val name = description ?: label
    val button: @Composable () -> Unit = {
        WorkbenchButton(
            onClick = { onCheckedChange(!checked) },
            modifier = Modifier.semantics {
                toggleableState = ToggleableState(value = checked)
                when {
                    reason != null -> contentDescription = "$name. $reason"
                    description != null -> contentDescription = description
                }
            },
            restColor = TextPrimary,
            enabled = enabled,
            on = checked,
        ) { color ->
            ButtonLabel(text = if (checked) "✓ $label" else label, color = color)
        }
    }
    if (reason == null) {
        button()
    } else {
        WithTooltip(text = reason, modifier = Modifier, content = button)
    }
}
