package ui.workbench.inspector

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/** Where a rule id named in the Inspector goes; null (no navigator) leaves the id as plain text. */
val LocalOpenRule: ProvidableCompositionLocal<((ruleId: String) -> Unit)?> = staticCompositionLocalOf { null }
