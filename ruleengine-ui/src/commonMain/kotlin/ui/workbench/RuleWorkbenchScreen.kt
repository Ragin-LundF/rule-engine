package ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import ui.components.WorkbenchShell
import ui.theme.dimens.ResponsiveDimens

/**
 * Shared workbench screen shell.
 * Wires the [WorkbenchShell] layout with platform-supplied composable slots.
 * All business logic and platform-specific operations live in the caller.
 */
@Composable
fun RuleWorkbenchScreen(
    topBar: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit,
    iconRail: @Composable () -> Unit = {},
    centerContent: @Composable () -> Unit,
    rightPanel: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
    rightPanelWidth: (window: DpSize) -> Dp = { window -> ResponsiveDimens.asideWidth(window = window) },
    /** Whether the open panel may overlay the centre in a narrow window. */
    rightPanelMayOverlay: Boolean = true,
    /** Forwarded to the shell's splitter with the new width; null leaves the panel a fixed width. */
    onRightPanelResize: ((Dp) -> Unit)? = null,
) {
    WorkbenchShell(
        topBar = topBar,
        bottomBar = bottomBar,
        iconRail = iconRail,
        centerContent = centerContent,
        rightPanel = rightPanel,
        modifier = modifier,
        rightPanelWidth = rightPanelWidth,
        rightPanelMayOverlay = rightPanelMayOverlay,
        onRightPanelResize = onRightPanelResize,
    )
}
