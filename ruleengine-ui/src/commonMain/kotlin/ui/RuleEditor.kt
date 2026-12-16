package ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

expect suspend fun pickRuleFile(): String?
expect suspend fun pickInputJsonFile(): String?
expect fun copyToClipboard(text: String)

@Composable
expect fun RuleEditor(
    closeController: AppCloseController = AppCloseController(),
    saveController: AppSaveController = AppSaveController(),
    historyController: AppHistoryController = AppHistoryController(),
    /**
     * The window's width at launch, known before the first frame: below 1140 dp the right panel starts closed
     * (`panel = innerWidth >= 1140` in the prototype). Null when unknown; the stored open state then applies.
     */
    launchWindowWidth: Dp? = null,
)

