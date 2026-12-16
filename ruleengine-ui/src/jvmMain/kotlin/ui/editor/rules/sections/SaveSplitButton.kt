package ui.editor.rules.sections

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ui.BorderColor
import ui.TextPrimary
import ui.components.ButtonLabel
import ui.components.WithTooltip
import ui.components.WorkbenchButton
import ui.components.header.HeaderMenu
import ui.components.header.HeaderMenuDivider
import ui.components.header.HeaderMenuItem
import ui.components.header.HeaderMenuSection
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.project.ProjectWorkspace
import ui.project.model.ProjectFileKind
import ui.theme.dimens.ControlDimens

/**
 * Saving (C-05): one bordered button that reads "save icon · Save · chevron", split in two targets. The
 * left half saves (disabled while nothing is unsaved, like Ctrl+S); the chevron opens Save As and the
 * shared-file exports, which are rare.
 */
@Suppress("FunctionNaming")
@Composable
fun SaveSplitButton(workspace: ProjectWorkspace, isDirty: Boolean) {
    var expanded by remember { mutableStateOf(value = false) }
    val shape = RoundedCornerShape(size = ControlDimens.CONTROL_RADIUS)

    // The halves are flat and carry a transparent 1 dp border, so this one outline draws over their edges.
    Row(
        modifier = Modifier.border(width = ControlDimens.BORDER, color = BorderColor, shape = shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WorkbenchButton(
            onClick = { workspace.saveProject() },
            modifier = Modifier,
            restColor = TextPrimary,
            enabled = isDirty,
            bordered = false,
        ) { color ->
            WorkbenchIcon(icon = WorkbenchIcons.Save, contentDescription = null, tint = color)
            ButtonLabel(text = "Save", color = color)
        }
        Box {
            WithTooltip(text = SAVE_OPTIONS, modifier = Modifier) {
                WorkbenchButton(
                    onClick = { expanded = true },
                    modifier = Modifier,
                    restColor = TextPrimary,
                    bordered = false,
                    paddingH = ControlDimens.ICON_BUTTON_PADDING,
                ) { color ->
                    WorkbenchIcon(icon = WorkbenchIcons.Down, contentDescription = SAVE_OPTIONS, tint = color)
                }
            }
            SaveMenu(workspace = workspace, isDirty = isDirty, expanded = expanded, onClose = { expanded = false })
        }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun SaveMenu(workspace: ProjectWorkspace, isDirty: Boolean, expanded: Boolean, onClose: () -> Unit) {
    HeaderMenu(expanded = expanded, onDismissRequest = onClose) {
        HeaderMenuSection(title = "Save")
        HeaderMenuItem(
            label = "Save Project",
            enabled = isDirty,
            onClick = {
                onClose()
                workspace.saveProject()
            },
        )
        HeaderMenuItem(
            label = "Save Project As…",
            onClick = {
                onClose()
                workspace.saveProjectAs()
            },
        )
        HeaderMenuDivider()
        // The files another project can read too. They are the *project's* copies here; each
        // area also exports its own from its header, next to the file it is about.
        HeaderMenuSection(title = "Shared files")
        HeaderMenuItem(
            label = "Save Schema As…",
            onClick = {
                onClose()
                workspace.exportShared(kind = ProjectFileKind.SCHEMA)
            },
        )
        HeaderMenuItem(
            label = "Save Actions As…",
            onClick = {
                onClose()
                workspace.exportShared(kind = ProjectFileKind.ACTIONS)
            },
        )
    }
}

private const val SAVE_OPTIONS = "Save options"
