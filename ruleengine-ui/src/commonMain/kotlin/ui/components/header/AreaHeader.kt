package ui.components.header

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Divider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import ui.BgSurface
import ui.BorderColor
import ui.TextPrimary
import ui.components.SecondaryButton
import ui.components.header.model.AreaBarSpacing
import ui.components.header.model.BarDensity
import ui.components.header.model.BindingSpec
import ui.components.header.model.HeaderAction
import ui.theme.LocalWindowSize
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens

/**
 * The one header above every editor area (C-08).
 *
 * One order in all areas: `☰ Rules` while the navigator is hidden, the area name, **what it is bound to**
 * (the file), **how it is being shown** (the mode tabs), a spacer, and **what can be done to it** (the
 * actions, `•••` and the primary verb last). The panel body underneath is the only thing that differs
 * between areas.
 *
 * [tabs] is a slot taking the measured [BarDensity] rather than a list of modes: every area switches
 * over its own enum, and passing the density is what lets the strip drop to icons in step with the rest
 * of the bar instead of guessing at a width of its own. **The area owns the policy**, because the
 * strips are not the same size: a two-tab area can hold its labels down to [BarDensity.MINIMAL], while
 * the five-tab Rules strip has to drop to icons already at [BarDensity.COMPACT]. [fullWidth] and
 * [compactWidth] say how much panel *this* header needs before it can show everything (D-9: labels follow
 * the panel, spacing follows the window breakpoints, see [areaBarSpacing]).
 *
 * The bar stays one line and its height comes from its 32 dp controls, so switching areas does not move
 * the canvas underneath.
 *
 * @param onShowNavigator Non-null while the Rules navigator is folded away: shows the `☰ Rules` toggle that
 *                        unfolds it again (the navigator's own collapse button folds it).
 * @param navigatorToggleFocus Moves keyboard focus to `☰ Rules` once a fold has shown it.
 */
@Composable
fun AreaHeader(
    title: String,
    tabs: @Composable (BarDensity) -> Unit,
    modifier: Modifier = Modifier,
    binding: BindingSpec? = null,
    onBindingItem: (String) -> Unit = {},
    subTabs: (@Composable (BarDensity) -> Unit)? = null,
    actions: List<HeaderAction> = emptyList(),
    onAction: (String) -> Unit = {},
    onShowNavigator: (() -> Unit)? = null,
    navigatorToggleFocus: FocusRequester = remember { FocusRequester() },
    fullWidth: Dp = CanvasDimens.AREA_BAR_FULL_MIN_WIDTH,
    compactWidth: Dp = CanvasDimens.AREA_BAR_COMPACT_MIN_WIDTH,
) {
    val spacing = areaBarSpacing(window = LocalWindowSize.current)
    Column(modifier = modifier.fillMaxWidth().background(color = BgSurface)) {
        BoxWithConstraints {
            val density = densityFor(width = maxWidth, fullWidth = fullWidth, compactWidth = compactWidth)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.paddingH, vertical = CanvasDimens.BAR_PADDING_V),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(space = spacing.gap),
            ) {
                HeaderIdentity(
                    title = title,
                    binding = binding,
                    onBindingItem = onBindingItem,
                    onShowNavigator = onShowNavigator,
                    navigatorToggleFocus = navigatorToggleFocus,
                    density = density,
                    spacing = spacing,
                    tabs = tabs,
                    subTabs = subTabs,
                    modifier = Modifier.weight(weight = 1f),
                )
                HeaderActionRow(
                    actions = actions,
                    density = density,
                    gap = spacing.gap,
                    primaryPaddingH = spacing.primaryPaddingH,
                    onAction = onAction,
                )
            }
        }
        Divider(color = BorderColor, thickness = ControlDimens.BORDER)
    }
}

/**
 * The left-hand cluster: what this area is, what it is bound to, and how it is being shown.
 *
 * Weighted, so that when the bar runs short it is the file name that truncates and not the tabs that
 * fall off the edge.
 */
@Suppress("LongParameterList")
@Composable
private fun HeaderIdentity(
    title: String,
    binding: BindingSpec?,
    onBindingItem: (String) -> Unit,
    onShowNavigator: (() -> Unit)?,
    navigatorToggleFocus: FocusRequester,
    density: BarDensity,
    spacing: AreaBarSpacing,
    tabs: @Composable (BarDensity) -> Unit,
    subTabs: (@Composable (BarDensity) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = spacing.gap),
    ) {
        onShowNavigator?.let { show ->
            SecondaryButton(
                text = "☰ Rules",
                onClick = show,
                modifier = Modifier.focusRequester(focusRequester = navigatorToggleFocus).semantics {
                    contentDescription = "Rules, show rule list (hidden)"
                },
            )
        }
        Text(
            text = title,
            style = WorkbenchType.h2,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        binding?.let { spec ->
            // The elastic slot: measured after the tabs, so a short bar truncates the file name, never a tab.
            BindingChip(spec = spec, onItem = onBindingItem, modifier = Modifier.weight(weight = 1f, fill = false))
        }
        tabs(density)
        subTabs?.invoke(density)
    }
}
