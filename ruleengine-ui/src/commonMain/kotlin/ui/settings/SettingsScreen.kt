package ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import ui.TextPrimary
import ui.TextSecondary
import ui.builder.components.dropdown.DropdownSelector
import ui.components.PanelCard
import ui.components.SecondaryButton
import ui.components.input.FieldLabel
import ui.settings.model.AutoCompleteShortcut
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.workbench.workspace.canvasPadding

/**
 * Application preferences that are not part of a project (C-35).
 *
 * Deliberately narrow: only settings that cannot be inferred and that a user has a reason to change.
 */
@Composable
fun SettingsScreen(
    shortcut: AutoCompleteShortcut,
    onShortcutChange: (AutoCompleteShortcut) -> Unit,
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(state = rememberScrollState())
            .padding(paddingValues = canvasPadding()),
    ) {
        Column(modifier = Modifier.widthIn(max = CanvasDimens.CONTENT_MAX_WIDTH).fillMaxWidth()) {
            Text(
                text = "Settings",
                style = WorkbenchType.h1,
                color = TextPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(height = ControlDimens.BLOCK_GAP))
            PanelCard(padded = true, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(space = ControlDimens.COL_GAP)) {
                    Text(
                        text = "Editor",
                        style = WorkbenchType.h2,
                        color = TextPrimary,
                        modifier = Modifier.semantics { heading() },
                    )
                    FieldLabel(text = "Autocomplete shortcut")
                    DropdownSelector(
                        selected = shortcut.label,
                        options = AutoCompleteShortcut.entries.map { entry -> entry.label },
                        onSelected = { label ->
                            AutoCompleteShortcut.entries.firstOrNull { entry -> entry.label == label }
                                ?.let(onShortcutChange)
                        },
                        label = "Autocomplete shortcut: ${shortcut.label}",
                    )
                    Text(
                        text = "Some system shortcuts use Space on macOS. " +
                            "Choose an Enter shortcut if the popup disappears.",
                        style = WorkbenchType.body,
                        color = TextSecondary,
                    )
                    SecondaryButton(text = "Switch light / dark theme", onClick = onToggleTheme)
                    Text(
                        text = if (isDark) "Current theme: Dark" else "Current theme: Light",
                        style = WorkbenchType.small,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}
