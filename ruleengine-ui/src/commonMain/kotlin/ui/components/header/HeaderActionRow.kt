package ui.components.header

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import ui.TextOnPrimary
import ui.TextPrimary
import ui.components.ButtonLabel
import ui.components.TinyButton
import ui.components.WithTooltip
import ui.components.WorkbenchButton
import ui.components.header.model.ActionEmphasis
import ui.components.header.model.BarDensity
import ui.components.header.model.HeaderAction
import ui.components.icons.WorkbenchIcon

/**
 * The right-hand end of a header: the actions that belong to the area in its current mode.
 *
 * Ranked rather than merely listed. The row this replaces shared one line with the mode tabs, which
 * are fixed-width, so every shortfall came out of the actions and the last button was squeezed until
 * its label wrapped one letter per line. Here the primary verb is never abbreviated, the secondary ones
 * shrink to their icons, and the rare ones were never on the bar to begin with.
 *
 * C-08 order: secondary actions, the `•••` overflow ("More actions"), then the primary action last.
 */
@Composable
internal fun HeaderActionRow(
    actions: List<HeaderAction>,
    density: BarDensity,
    gap: Dp,
    primaryPaddingH: Dp,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // A standard action with no glyph cannot shrink: at anything but full width it moves into the
    // menu instead. The alternative is what the first pass did — hand it a thin arrow glyph nobody can
    // read at 12sp and call that a collapsed button.
    val inline = actions.filter { action -> action.isInline(density = density) }
    val overflow = actions.filterNot { action -> action.isInline(density = density) }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(space = gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        inline.filter { action -> action.emphasis != ActionEmphasis.PRIMARY }.forEach { action ->
            SecondaryAction(action = action, collapsed = density != BarDensity.FULL, onAction = onAction)
        }
        if (overflow.isNotEmpty()) {
            OverflowMenu(actions = overflow, onAction = onAction)
        }
        inline.filter { action -> action.emphasis == ActionEmphasis.PRIMARY }.forEach { action ->
            PrimaryAction(action = action, paddingH = primaryPaddingH, onAction = onAction)
        }
    }
}

/** Whether this action still earns a place on the bar at [density]. */
private fun HeaderAction.isInline(density: BarDensity): Boolean {
    return when (emphasis) {
        ActionEmphasis.PRIMARY -> true
        ActionEmphasis.OVERFLOW -> false
        ActionEmphasis.STANDARD -> density == BarDensity.FULL || icon != null
    }
}

/**
 * A standard action: icon and label, or only the icon when [collapsed]. A collapsed button keeps its label as
 * tooltip and accessible name: the glyph is what is drawn, but the name is what a screen reader has to go on.
 */
@Composable
private fun SecondaryAction(action: HeaderAction, collapsed: Boolean, onAction: (String) -> Unit) {
    val icon = action.icon
    if (collapsed && icon != null) {
        TinyButton(text = action.label, icon = icon, enabled = action.enabled, onClick = { onAction(action.id) })
        return
    }
    WorkbenchButton(
        onClick = { onAction(action.id) },
        modifier = Modifier,
        restColor = TextPrimary,
        enabled = action.enabled,
    ) { color ->
        icon?.let { vector -> WorkbenchIcon(icon = vector, contentDescription = null, tint = color) }
        ButtonLabel(text = action.label, color = color)
    }
}

/**
 * The area's verb: never shrinks, never moves into the menu.
 *
 * A disabled one carries its [HeaderAction.tooltip], the reason, in its name ("+ Field. Switch to Visual…"):
 * it cannot take focus, so a keyboard user never sees the tooltip, and Compose Desktop's accessibility
 * bridge reads the name but not the state description.
 */
@Composable
private fun PrimaryAction(action: HeaderAction, paddingH: Dp, onAction: (String) -> Unit) {
    val button = @Composable {
        WorkbenchButton(
            onClick = { onAction(action.id) },
            modifier = Modifier.semantics {
                val reason = action.tooltip
                contentDescription = when {
                    action.enabled -> reason ?: action.label
                    reason != null -> "${action.label}. $reason"
                    else -> action.label
                }
            },
            restColor = TextOnPrimary,
            enabled = action.enabled,
            primary = true,
            // PrimaryBlue would vanish on the light theme's primary fill.
            ringColor = TextOnPrimary,
            paddingH = paddingH,
        ) { color ->
            action.icon?.let { vector -> WorkbenchIcon(icon = vector, contentDescription = null, tint = color) }
            ButtonLabel(text = action.label, color = color)
        }
    }
    val tooltip = action.tooltip
    if (tooltip == null) {
        button()
    } else {
        WithTooltip(text = tooltip, modifier = Modifier) { button() }
    }
}

/** The `•••` menu: the actions that are worth offering but not worth a place on the bar. */
@Composable
private fun OverflowMenu(actions: List<HeaderAction>, onAction: (String) -> Unit) {
    var expanded by remember { mutableStateOf(value = false) }

    Box {
        WithTooltip(text = MORE_ACTIONS, modifier = Modifier) {
            WorkbenchButton(
                onClick = { expanded = true },
                modifier = Modifier.semantics { contentDescription = "$MORE_ACTIONS, opens menu" },
                restColor = TextPrimary,
                bordered = false,
            ) { color ->
                ButtonLabel(text = "•••", color = color)
            }
        }
        HeaderMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            actions.forEach { action ->
                HeaderMenuItem(
                    label = action.label,
                    enabled = action.enabled,
                    onClick = {
                        expanded = false
                        onAction(action.id)
                    },
                )
            }
        }
    }
}

private const val MORE_ACTIONS = "More actions"
