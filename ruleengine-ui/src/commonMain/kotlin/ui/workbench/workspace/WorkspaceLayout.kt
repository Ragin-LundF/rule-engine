package ui.workbench.workspace

/**
 * The tags a test finds each column of the rule workspace by.
 *
 * Three columns, and only the middle one is elastic. The navigator and the context column take their
 * widths from the window (`ResponsiveDimens.navigatorWidth` / `asideWidth`, design-tokens §4.8) and never
 * measure their content; the workspace takes what is left, clips to it and scrolls inside it. That is the
 * whole of the no-overlap guarantee: a `Row` with an intrinsically sized middle child paints over its
 * neighbour. At ≤ 1140 dp the context column overlays the centre on purpose (the shell draws it above,
 * with the overlay shadow). `WorkspaceLayoutTest` checks the widths and the no-overlap rule at 1280 × 720,
 * 1536 × 864 and 1920 × 1080.
 */
object WorkspaceLayout {

    const val NAVIGATOR_TAG: String = "workspace-navigator"
    const val WORKSPACE_TAG: String = "workspace-centre"
    const val CONTEXT_TAG: String = "workspace-context"
}
