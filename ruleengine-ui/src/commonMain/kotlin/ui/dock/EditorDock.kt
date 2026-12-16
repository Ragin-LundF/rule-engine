package ui.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import ui.Bg
import ui.BorderColor
import ui.TextPrimary
import ui.TextSecondary
import ui.components.ButtonLabel
import ui.components.StatusBadge
import ui.components.TinyButton
import ui.components.WithTooltip
import ui.components.WorkbenchButton
import ui.components.header.model.BadgeTone
import ui.dock.model.DockBadge
import ui.dock.model.DockBadgeKind
import ui.dock.model.DockSurface
import ui.dock.model.DockTab
import ui.theme.LocalWindowSize
import ui.theme.WorkbenchType
import ui.theme.dimens.CanvasDimens
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.DockDimens
import ui.theme.dimens.ResponsiveDimens

/**
 * The strip under a canvas: what the file being edited is about to say, and what is wrong with it.
 *
 * Every editor in the workbench generates its file from a model, so what it is *about to write* is the
 * one thing an author most needs to be able to see without leaving the canvas. Switching to the YAML or
 * Code tab shows it, but by then the edit has already happened — and the round trip is what stops
 * people checking at all.
 *
 * Shared by the Builder's two canvases and the Schema, Actions and Manifest areas, so those five
 * surfaces cannot drift into five different preview panels. What a surface supplies is its tabs; the
 * header, the resize, the read-only text surface and the highlighting are the dock's.
 *
 * The header is always visible, even collapsed, because the badge on a tab is a problem count and a
 * count nobody can see until they open a panel arrives too late to be worth having.
 */
@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun EditorDock(
    tabs: List<DockTab>,
    selectedTabId: String,
    onSelectTab: (String) -> Unit,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
    /** The previewed file, named in the bar as "<file> · read only". Null leaves just "read only". */
    fileName: String? = null,
    /** Copies the whole previewed file. Null hides the button. */
    onCopy: (() -> Unit)? = null,
) {
    if (tabs.isEmpty()) return
    val selected = tabs.firstOrNull { tab -> tab.id == selectedTabId } ?: tabs.first()
    var wrap by remember { mutableStateOf(value = false) }

    Column(
        modifier = modifier
            // Never the height of the panel: `CanvasDockScaffold` measures the canvas with whatever the dock
            // leaves, so a dock that filled the height would take the whole centre panel and lay the canvas
            // out at zero height — the area's header, tabs and all. The preview has a height of its own.
            .fillMaxWidth(),
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(height = ControlDimens.BORDER).background(color = BorderColor))
        DockBar(
            tabs = tabs,
            selectedTabId = selected.id,
            expanded = expanded,
            onSelectTab = onSelectTab,
            onToggleExpanded = onToggleExpanded,
            previewFile = if (selected.id == DockSurface.FILE_TAB_ID) fileName.orEmpty() else null,
            wrap = wrap.takeIf { selected.id == DockSurface.FILE_TAB_ID },
            onWrapChange = { wrap = it },
            onCopy = onCopy,
        )
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height = LocalDockPreviewHeight.current)
                    .background(color = Bg)
                    .testTag(tag = DOCK_PREVIEW_TAG),
            ) {
                CompositionLocalProvider(LocalDockWrap provides wrap) {
                    selected.content()
                }
            }
        }
    }
}

/**
 * C-24's bar: the tabs, then "<file> · read only" and the Wrap toggle (Preview only), then the collapse button.
 *
 * Clicking a tab while the dock is shut opens it as well as selecting it: a tab that responds by
 * changing a selection nobody can see reads as a dead control.
 */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("FunctionNaming", "LongParameterList")
@Composable
private fun DockBar(
    tabs: List<DockTab>,
    selectedTabId: String,
    expanded: Boolean,
    onSelectTab: (String) -> Unit,
    onToggleExpanded: () -> Unit,
    /** The file name (blank when unknown) while the Preview tab is selected; null on every other tab. */
    previewFile: String?,
    /** Whether lines wrap; null hides the toggle (only the Preview has lines). */
    wrap: Boolean?,
    onWrapChange: (Boolean) -> Unit,
    onCopy: (() -> Unit)?,
) {
    val compact = ResponsiveDimens.isCompact(window = LocalWindowSize.current)
    // FlowRow rather than Row: the dock is as wide as the centre panel, which shrinks as the Inspector
    // is dragged wider, and a tab strip that overflows would push the collapse button off the edge.
    FlowRow(
        modifier = Modifier.fillMaxWidth().heightIn(min = DockDimens.COLLAPSED_HEIGHT - ControlDimens.BORDER).padding(
            horizontal = DockDimens.DOCK_BAR_PADDING_H,
            vertical = DockDimens.DOCK_BAR_PADDING_V,
        ),
        horizontalArrangement = Arrangement.spacedBy(space = CanvasDimens.TABS_GAP),
        verticalArrangement = Arrangement.spacedBy(space = CanvasDimens.TABS_GAP),
    ) {
        tabs.forEach { tab ->
            DockTabButton(
                tab = tab,
                selected = tab.id == selectedTabId && expanded,
                paddingH = if (compact) CanvasDimens.TAB_PADDING_H_COMPACT else CanvasDimens.TAB_PADDING_H,
                onClick = {
                    if (!expanded) onToggleExpanded()
                    onSelectTab(tab.id)
                },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().weight(weight = 1f),
            horizontalArrangement = Arrangement.spacedBy(space = ControlDimens.CONTROL_GAP, alignment = Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (previewFile != null && expanded) {
                ReadOnlyNote(fileName = previewFile)
            }
            if (wrap != null && expanded) {
                WrapToggle(wrap = wrap, onWrapChange = onWrapChange)
            }
            if (onCopy != null && expanded) {
                WithTooltip(text = "Copy the whole file", modifier = Modifier) {
                    TinyButton(text = "Copy", onClick = onCopy)
                }
            }
            CollapseToggle(expanded = expanded, onClick = onToggleExpanded)
        }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun ReadOnlyNote(fileName: String) {
    Text(
        text = listOf(fileName, "read only").filter { part -> part.isNotBlank() }.joinToString(separator = " · "),
        style = WorkbenchType.small,
        color = TextSecondary,
        maxLines = 1,
        softWrap = false,
    )
}

@Suppress("FunctionNaming")
@Composable
private fun WrapToggle(wrap: Boolean, onWrapChange: (Boolean) -> Unit) {
    WorkbenchButton(
        onClick = { onWrapChange(!wrap) },
        modifier = Modifier.semantics { toggleableState = ToggleableState(value = wrap) },
        restColor = TextPrimary,
        bordered = false,
    ) { color ->
        ButtonLabel(text = if (wrap) "Wrap on" else "Wrap off", color = color)
    }
}

@Suppress("FunctionNaming")
@Composable
private fun CollapseToggle(expanded: Boolean, onClick: () -> Unit) {
    WithTooltip(text = "Toggle dock", modifier = Modifier) {
        WorkbenchButton(
            onClick = onClick,
            modifier = Modifier.semantics {
                contentDescription = "Toggle dock"
                toggleableState = ToggleableState(value = expanded)
            },
            restColor = TextPrimary,
            bordered = false,
        ) { color ->
            ButtonLabel(text = if (expanded) "⌄" else "⌃", color = color)
        }
    }
}

@Suppress("FunctionNaming")
@Composable
private fun DockTabButton(tab: DockTab, selected: Boolean, paddingH: Dp, onClick: () -> Unit) {
    WorkbenchButton(
        onClick = onClick,
        modifier = Modifier.semantics {
            role = Role.Tab
            this.selected = selected
        },
        restColor = TextSecondary,
        bordered = false,
        on = selected,
        paddingH = paddingH,
        paddingV = CanvasDimens.TAB_PADDING_V,
    ) { color ->
        ButtonLabel(text = tab.title, color = color)
        tab.badge?.let { badge ->
            StatusBadge(label = badge.text, tone = badge.kind.tone(), inButton = true)
        }
    }
}

private fun DockBadgeKind.tone(): BadgeTone {
    return when (this) {
        DockBadgeKind.OK -> BadgeTone.SUCCESS
        DockBadgeKind.INFO -> BadgeTone.INFO
        DockBadgeKind.WARNING -> BadgeTone.WARNING
        DockBadgeKind.ERROR -> BadgeTone.ERROR
    }
}

/**
 * The generated-file tab, built the same way for every surface.
 *
 * A function rather than four hand-rolled `DockTab`s, so the preview cannot end up being five slightly
 * different widgets — which is the outcome the whole shared dock exists to prevent.
 */
fun fileDockTab(
    title: String,
    text: String,
    annotate: (String) -> AnnotatedString,
    highlights: List<DockHighlight> = emptyList(),
    badge: DockBadge? = null,
    id: String = DockSurface.FILE_TAB_ID,
): DockTab = DockTab(id = id, title = title, badge = badge) {
    ReadOnlyCodeView(text = text, annotate = annotate, highlights = highlights)
}

/** Tags the preview region, the part [CanvasDockScaffold] gives the dock's height to. */
const val DOCK_PREVIEW_TAG: String = "dock-preview"

