package ui.editor.rules.sections

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import ui.TextPrimary
import ui.components.ButtonLabel
import ui.components.WithTooltip
import ui.components.WorkbenchButton
import ui.components.header.HeaderMenu
import ui.components.header.HeaderMenuItem
import ui.components.header.HeaderMenuSection
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.project.ProjectWorkspace

/**
 * The project's name, and its own actions behind it (C-05): a flat button, name + chevron, that opens the
 * project menu. The first half of the app bar's "project / entry" breadcrumb. Where the project lives is part
 * of its description, the footer's tooltip for keyboard and screen-reader users.
 */
@Suppress("FunctionNaming")
@Composable
fun ProjectMenuButton(workspace: ProjectWorkspace, projectName: String, modifier: Modifier) {
    var expanded by remember { mutableStateOf(value = false) }
    val location = projectLocation(workspace = workspace)

    Box(modifier = modifier) {
        WithTooltip(text = "Project menu", modifier = Modifier) {
            WorkbenchButton(
                onClick = { expanded = true },
                modifier = Modifier,
                restColor = TextPrimary,
                bordered = false,
            ) { color ->
                ButtonLabel(
                    text = projectName,
                    color = color,
                    modifier = Modifier.weight(weight = 1f, fill = false),
                    overflow = TextOverflow.Ellipsis,
                )
                WorkbenchIcon(icon = WorkbenchIcons.Down, contentDescription = "Project menu, $location", tint = color)
            }
        }
        HeaderMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            HeaderMenuSection(title = "Project")
            HeaderMenuItem(
                label = "New Project",
                onClick = {
                    expanded = false
                    workspace.newProject()
                },
            )
            HeaderMenuItem(
                label = "Open Project…",
                onClick = {
                    expanded = false
                    workspace.openProject()
                },
            )
        }
    }
}
