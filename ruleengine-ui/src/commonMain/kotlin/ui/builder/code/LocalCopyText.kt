package ui.builder.code

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import ui.copyToClipboard

/** Where "Copy …" buttons put their text: the system clipboard, or a test's own sink. */
val LocalCopyText: ProvidableCompositionLocal<(String) -> Unit> = staticCompositionLocalOf { ::copyToClipboard }
