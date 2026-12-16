package ui.editor.rules.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Divider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import ui.BgSurface
import ui.BorderColor
import ui.TextOnPrimary
import ui.TextPrimary
import ui.TextSecondary
import ui.components.ButtonLabel
import ui.components.StatusBadge
import ui.components.TinyButton
import ui.components.WorkbenchButton
import ui.components.header.HeaderMenu
import ui.components.header.HeaderMenuDivider
import ui.components.header.HeaderMenuItem
import ui.components.header.HeaderMenuSection
import ui.components.header.model.BadgeTone
import ui.components.icons.WorkbenchIcon
import ui.components.icons.WorkbenchIcons
import ui.project.ProjectWorkspace
import ui.project.manifest.ManifestEntrySelection
import ui.theme.BrandColors
import ui.theme.LocalWindowSize
import ui.theme.ThemeController
import ui.theme.ThemePersistence
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.ResponsiveDimens
import ui.theme.dimens.ShellDimens
import ui.workbench.model.mode.AppArea
import ui.workbench.model.mode.RuleMode

/**
 * The app bar (C-05): logo and brand, Back / Forward, the "project / entry" breadcrumb and its status tag,
 * then Save, the Inspector toggle and the theme switch. The brand hides at ≤ 1350; gap and padding tighten
 * at ≤ 1140.
 *
 * @param onBack           The same step Alt+← takes (and [onForward] Alt+→); [canBack] / [canForward] disable
 *                         the buttons when there is nowhere to go.
 * @param entrySelection   What the entry button shows; null hides it and its `/`, because there is no
 *                         manifest at all.
 * @param manifestName     The manifest's `name:`, the project's name until it is saved into a folder.
 * @param onAddEntry       "New entry…" in the entry menu.
 * @param showInspectorToggle False where the Inspector has nothing to show ([showsInspectorToggle]).
 * @param inspectorOpen    Shown as the toggle's `on` state and read as its toggleable state.
 */
@Suppress("FunctionNaming")
@Composable
fun TopBarSection(
    workspace: ProjectWorkspace,
    manifestName: String?,
    canBack: Boolean,
    canForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    entrySelection: ManifestEntrySelection?,
    onSelectEntry: (String) -> Unit,
    onAddEntry: () -> Unit,
    showInspectorToggle: Boolean,
    inspectorOpen: Boolean,
    onToggleInspector: () -> Unit,
) {
    val window = LocalWindowSize.current
    val narrow = ResponsiveDimens.isNarrow(window)
    val projectName = workspace.session.value?.displayName ?: manifestName ?: UNTITLED
    Column(
        modifier = Modifier.fillMaxWidth().height(height = ShellDimens.APP_BAR_HEIGHT).background(color = BgSurface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(weight = 1f)
                .padding(
                    horizontal = if (narrow) ShellDimens.APP_BAR_PADDING_H_NARROW else ShellDimens.APP_BAR_PADDING_H,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(
                space = if (narrow) ShellDimens.APP_BAR_GAP_NARROW else ShellDimens.APP_BAR_GAP,
            ),
        ) {
            val brandShown = !ResponsiveDimens.isCompact(window)
            AppLogo(described = !brandShown)
            if (brandShown) {
                Text(text = BRAND, style = WorkbenchType.brand, color = TextPrimary, maxLines = 1, softWrap = false)
            }
            BarSeparator()
            TinyButton(text = BACK, onClick = onBack, icon = WorkbenchIcons.Back, enabled = canBack)
            TinyButton(
                text = FORWARD,
                onClick = onForward,
                icon = WorkbenchIcons.Next,
                enabled = canForward,
            )
            Breadcrumb(
                workspace = workspace,
                projectName = projectName,
                entrySelection = entrySelection,
                onSelectEntry = onSelectEntry,
                onAddEntry = onAddEntry,
                gap = if (narrow) ShellDimens.APP_BAR_GAP_NARROW else ShellDimens.APP_BAR_GAP,
            )
            SaveSplitButton(workspace = workspace, isDirty = workspace.isDirty)
            if (showInspectorToggle) {
                InspectorToggle(open = inspectorOpen, onClick = onToggleInspector)
            }
            TinyButton(
                text = "Switch theme",
                onClick = {
                    ThemeController.isDark = !ThemeController.isDark
                    ThemePersistence.saveIsDark(isDark = ThemeController.isDark)
                },
                icon = WorkbenchIcons.Moon,
            )
        }
        Divider(color = BorderColor, thickness = ControlDimens.BORDER)
    }
}

/** "project / entry" and the status tag, in the free space: long names shorten instead of pushing Save off. */
@Suppress("FunctionNaming")
@Composable
private fun RowScope.Breadcrumb(
    workspace: ProjectWorkspace,
    projectName: String,
    entrySelection: ManifestEntrySelection?,
    onSelectEntry: (String) -> Unit,
    onAddEntry: () -> Unit,
    gap: Dp,
) {
    Row(
        modifier = Modifier.weight(weight = 1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space = gap),
    ) {
        ProjectMenuButton(
            workspace = workspace,
            projectName = projectName,
            modifier = Modifier.weight(weight = 1f, fill = false),
        )
        entrySelection?.let { selection ->
            Text(text = "/", style = WorkbenchType.body, color = TextSecondary)
            EntryButton(
                selection = selection,
                onSelect = onSelectEntry,
                onAdd = onAddEntry,
                modifier = Modifier.weight(weight = 1f, fill = false),
            )
        }
        StatusTag(dirty = workspace.isDirty, sample = workspace.buffersFromSample)
    }
}

/** The Inspector has nothing to inspect in Test and Diagram, nor in Samples and Settings. */
internal fun showsInspectorToggle(area: AppArea, ruleMode: RuleMode): Boolean {
    return when (area) {
        AppArea.SAMPLES, AppArea.SETTINGS -> false
        AppArea.RULES -> ruleMode != RuleMode.TEST && ruleMode != RuleMode.DIAGRAM
        AppArea.SCHEMA, AppArea.ACTIONS, AppArea.MANIFEST -> true
    }
}

/**
 * `Sample project` wins over `Unsaved changes`: a loaded sample has no file behind it, so it always counts as
 * unsaved, and saying so would hide the more useful fact (Q-582).
 */
@Suppress("FunctionNaming")
@Composable
private fun StatusTag(dirty: Boolean, sample: Boolean) {
    when {
        sample -> StatusBadge(label = "Sample project", tone = BadgeTone.NEUTRAL)
        dirty -> StatusBadge(label = "Unsaved changes", tone = BadgeTone.WARNING)
    }
}

/**
 * Which manifest entry the workbench edits: a flat button, `small` "Entry" + id + chevron, opening the
 * entries and "New entry…". Read-only without a project behind the manifest (a loaded sample): it still names
 * the entry, but has no chevron and does not open, because both operations need a session.
 */
@Suppress("FunctionNaming")
@Composable
private fun EntryButton(
    selection: ManifestEntrySelection,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier,
) {
    if (!selection.editable) {
        Row(
            modifier = modifier.padding(horizontal = ControlDimens.CONTROL_PADDING_H + ControlDimens.BORDER),
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EntryLabel(id = selection.activeEntryId, color = TextPrimary)
        }
        return
    }
    var expanded by remember { mutableStateOf(value = false) }
    Box(modifier = modifier) {
        WorkbenchButton(
            onClick = { expanded = true },
            modifier = Modifier,
            restColor = TextPrimary,
            bordered = false,
        ) { color ->
            EntryLabel(id = selection.activeEntryId, color = color)
            WorkbenchIcon(icon = WorkbenchIcons.Down, contentDescription = "Choose entry", tint = color)
        }
        HeaderMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            HeaderMenuSection(title = "Manifest entry")
            selection.entryIds.forEach { entryId ->
                HeaderMenuItem(
                    label = entryId,
                    selected = entryId == selection.activeEntryId,
                    onClick = {
                        expanded = false
                        onSelect(entryId)
                    },
                )
            }
            HeaderMenuDivider()
            HeaderMenuItem(
                label = "New entry…",
                onClick = {
                    expanded = false
                    onAdd()
                },
            )
        }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun RowScope.EntryLabel(id: String, color: Color) {
    Text(text = "Entry", style = WorkbenchType.small, color = TextSecondary, maxLines = 1, softWrap = false)
    ButtonLabel(
        text = id,
        color = color,
        modifier = Modifier.weight(weight = 1f, fill = false),
        overflow = TextOverflow.Ellipsis,
    )
}

@Suppress("FunctionNaming")
@Composable
private fun InspectorToggle(open: Boolean, onClick: () -> Unit) {
    WorkbenchButton(
        onClick = onClick,
        modifier = Modifier.semantics { toggleableState = ToggleableState(value = open) },
        restColor = TextPrimary,
        bordered = false,
        on = open,
    ) { color ->
        WorkbenchIcon(icon = WorkbenchIcons.Panel, contentDescription = null, tint = color)
        ButtonLabel(text = "Inspector", color = color)
    }
}

/**
 * `.logo`: the rules glyph in white on the brand fill, a 34 dp box. It names the app only when the brand text
 * is hidden ([described]); next to the text it is decorative, so a screen reader does not say the name twice.
 */
@Suppress("FunctionNaming")
@Composable
private fun AppLogo(described: Boolean) {
    Box(
        modifier = Modifier
            .background(color = BrandColors.PRIMARY_FILL, shape = RoundedCornerShape(size = ShellDimens.LOGO_RADIUS))
            .padding(all = ShellDimens.LOGO_PADDING),
    ) {
        WorkbenchIcon(
            icon = WorkbenchIcons.Rules,
            contentDescription = if (described) BRAND else null,
            size = ShellDimens.LOGO_ICON,
            tint = TextOnPrimary,
        )
    }
}

/** `.sep`: a short vertical line between the brand and the history buttons. */
@Suppress("FunctionNaming")
@Composable
private fun BarSeparator() {
    Box(
        modifier = Modifier
            .padding(horizontal = ShellDimens.SEPARATOR_MARGIN_H)
            .size(width = ShellDimens.SEPARATOR_WIDTH, height = ShellDimens.SEPARATOR_HEIGHT)
            .background(color = BorderColor),
    )
}

internal const val BRAND = "Rule Engine"
private const val UNTITLED = "Untitled project"
internal const val BACK = "Back (Alt+←)"
internal const val FORWARD = "Forward (Alt+→)"
