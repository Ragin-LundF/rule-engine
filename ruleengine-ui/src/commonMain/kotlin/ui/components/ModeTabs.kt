package ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import ui.TextSecondary
import ui.theme.LocalWindowSize
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ResponsiveDimens

/**
 * Tab switcher for an editor area's center-panel modes.
 *
 * Shared by the Manifest, Field Schema and Action Schema areas: three strips that differ only in the
 * enum they switch over, and that had already drifted apart in corner radius, text style and label
 * casing while being nominally the same control.
 *
 * [label] rather than a `toString` on the mode, because the display names are the area's to choose:
 * deriving them from the enum constant is what produced "Yaml" next to the other areas' "YAML".
 *
 * @param icon         Optional glyph before the label, so this can replace the Rules area's own
 *                     icon-led toggle rather than leaving two controls for one job.
 * @param showLabels   False renders the icons alone, which is how the strip survives a narrow panel.
 *                     Ignored when there is no [icon] to fall back on — a wordless, iconless tab would
 *                     be an unlabelled click target.
 * @param showIcons    False drops the glyphs and keeps the words, which is the *middle* step for a
 *                     wide strip: five labelled tabs do not fit a narrow panel, but the words are worth
 *                     more than the glyphs, so the icons go first and the labels only after them.
 * @param subordinate  Marks a switch *within* the current mode (Outline/Board), which lives on the trail
 *                     (OQ-3). C-04 colours, at the trail's size: `.trail button` (24 min height, padding
 *                     3 / 5, 12 px) overrides `.tabs button`, except the padding-inline of 7 at ≤ 1350.
 *                     The mode strip is the area bar's (padding 5 at ≤ 1400).
 *
 * C-04: no container, a row of flat C-01 buttons with `TAB_PADDING`; `TextSecondary`, selected `PrimaryBlue`
 * on `PrimaryGlow` and reported as selected (`aria-pressed`). A tab showing only its glyph has the label as
 * its tooltip.
 */
@Composable
fun <T> ModeTabs(
    modes: List<T>,
    current: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: ((T) -> String)? = null,
    showLabels: Boolean = true,
    showIcons: Boolean = true,
    subordinate: Boolean = false,
) {
    val paddingH = tabPaddingH(window = LocalWindowSize.current, subordinate = subordinate)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(space = CanvasDimens.TABS_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        modes.forEach { mode ->
            val glyph = icon.takeIf { showIcons }
            ModeTab(
                text = tabText(mode = mode, label = label, icon = glyph, showLabels = showLabels),
                // The plain name, whatever is drawn: an icon-only tab is otherwise a click target with
                // no name at all — to a screen reader, and to anything else reading the tree.
                name = label(mode),
                selected = mode == current,
                glyphOnly = glyph != null && !showLabels,
                paddingH = paddingH,
                subordinate = subordinate,
                onClick = { onSelect(mode) },
            )
        }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun ModeTab(
    text: String,
    name: String,
    selected: Boolean,
    glyphOnly: Boolean,
    paddingH: Dp,
    subordinate: Boolean,
    onClick: () -> Unit,
) {
    val tab = @Composable {
        WorkbenchButton(
            onClick = onClick,
            modifier = Modifier.semantics {
                contentDescription = name
                this.selected = selected
            },
            restColor = TextSecondary,
            bordered = false,
            on = selected,
            paddingH = paddingH,
            paddingV = if (subordinate) CanvasDimens.TRAIL_BUTTON_PADDING_V else CanvasDimens.TAB_PADDING_V,
            minHeight = if (subordinate) CanvasDimens.TRAIL_BUTTON_MIN_HEIGHT else ControlDimens.CONTROL_MIN_HEIGHT,
        ) { color ->
            // Never wraps (see ButtonLabel): the strip is the fixed part of a header, so it must reach its
            // width or be given fewer words, never fold.
            ButtonLabel(
                text = text,
                color = color,
                style = if (subordinate) WorkbenchType.trailButton else WorkbenchType.button,
            )
        }
    }
    if (glyphOnly) {
        WithTooltip(text = name, modifier = Modifier) { tab() }
    } else {
        tab()
    }
}

private fun tabPaddingH(window: DpSize, subordinate: Boolean): Dp {
    return when {
        !subordinate && ResponsiveDimens.isWide(window = window) -> CanvasDimens.AREA_TAB_PADDING_H_WIDE
        subordinate && ResponsiveDimens.isCompact(window = window) -> CanvasDimens.TAB_PADDING_H_COMPACT
        subordinate -> CanvasDimens.TRAIL_BUTTON_PADDING_H
        else -> CanvasDimens.TAB_PADDING_H
    }
}

/** What one tab reads, given what the caller supplied and how much room the strip has. */
private fun <T> tabText(mode: T, label: (T) -> String, icon: ((T) -> String)?, showLabels: Boolean): String {
    val glyph = icon?.invoke(mode)
    return when {
        glyph == null -> label(mode)
        showLabels -> "$glyph ${label(mode)}"
        else -> glyph
    }
}
