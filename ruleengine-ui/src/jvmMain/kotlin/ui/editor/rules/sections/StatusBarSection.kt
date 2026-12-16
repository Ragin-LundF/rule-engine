package ui.editor.rules.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Divider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import ui.AccentRed
import ui.BgSurface
import ui.BorderColor
import ui.TextSecondary
import ui.components.WithTooltip
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.editor.rules.RuleEditorState
import ui.editor.rules.model.StatusKind
import ui.project.ProjectWorkspace
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ShellDimens
import ui.workbench.label
import ui.workbench.model.mode.AppArea

/**
 * The footer (C-36): open file · entry · rule count, and the last status message at the end — the place
 * refusal reasons land. The project path is in the tooltip, so "which project am I editing" stays one hover away.
 *
 * In Samples and Settings, which edit no file, the area's name stands where the file name would.
 * [ruleCount] comes from the editor's own parse of the buffer the navigator lists, so the two never disagree.
 */
@Suppress("FunctionNaming")
@Composable
fun StatusBarSection(state: RuleEditorState, workspace: ProjectWorkspace, area: AppArea, ruleCount: Int) {
    val entry = state.selectedManifestEntry.value ?: state.parsedManifest.value?.entries?.firstOrNull()?.id
    val file = when (area) {
        AppArea.SAMPLES, AppArea.SETTINGS -> area.label()
        else -> state.selectedManifestRuleFile.value
            ?.takeUnless { state.showAllRules.value }
            ?.substringAfterLast(delimiter = '/')
            ?: ALL_FILES
    }

    WithTooltip(
        text = projectLocation(workspace = workspace),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth().background(color = BgSurface)) {
            Divider(color = BorderColor, thickness = ControlDimens.BORDER)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ShellDimens.FOOTER_PADDING_H, vertical = ShellDimens.FOOTER_PADDING_V),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
            ) {
                WorkbenchIcon(icon = WorkbenchIcons.File, contentDescription = null, tint = TextSecondary)
                FooterText(text = file)
                FooterText(text = "·")
                FooterText(text = listOfNotNull(entry, rulesLabel(count = ruleCount)).joinToString(separator = " · "))
                Text(
                    text = state.status.value,
                    style = WorkbenchType.footer,
                    color = if (state.statusKind.value == StatusKind.ERROR) AccentRed else TextSecondary,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(weight = 1f),
                )
            }
        }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun FooterText(text: String) {
    Text(text = text, style = WorkbenchType.footer, color = TextSecondary, maxLines = 1, softWrap = false)
}

/** Where the open project lives, for the footer's tooltip and the app bar's project button. */
internal fun projectLocation(workspace: ProjectWorkspace): String {
    val root = workspace.session.value?.root
    return when {
        root != null -> root.toString()
        workspace.buffersFromSample -> "Sample project"
        else -> "Unsaved project — never saved"
    }
}

private fun rulesLabel(count: Int): String {
    return if (count == 1) "1 rule" else "$count rules"
}

private const val ALL_FILES = "All files"
