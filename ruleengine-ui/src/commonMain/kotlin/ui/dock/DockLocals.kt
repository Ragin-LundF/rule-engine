package ui.dock

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import ui.theme.dimens.DockDimens

/** Whether the preview wraps long lines (the bar's "Wrap on / Wrap off"). The dock owns it, the code view reads it. */
internal val LocalDockWrap = compositionLocalOf { false }

/** The height [CanvasDockScaffold] gives the preview; the bar is on top of it, so the preview is exactly this tall. */
internal val LocalDockPreviewHeight = compositionLocalOf<Dp> { DockDimens.PREVIEW_DEFAULT_HEIGHT }
