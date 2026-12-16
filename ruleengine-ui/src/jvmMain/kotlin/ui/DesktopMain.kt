package ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.ragin_lundf.ruleengine_ui.generated.resources.Res
import io.github.ragin_lundf.ruleengine_ui.generated.resources.app
import org.jetbrains.compose.resources.painterResource
import ui.settings.SettingsController
import ui.settings.SettingsPersistence
import ui.theme.ThemeController
import ui.theme.ThemePersistence
import ui.theme.dimens.PanelDimens
import ui.theme.dimens.ShellDimens
import java.awt.Dimension

fun main() = application {
    ThemeController.isDark = ThemePersistence.loadIsDark()
    SettingsController.setAutoCompleteShortcut(shortcut = SettingsPersistence.loadAutoCompleteShortcut())

    val closeController = remember { AppCloseController() }
    closeController.onCloseConfirmed = ::exitApplication

    val saveController = remember { AppSaveController() }
    val historyController = remember { AppHistoryController() }
    val windowState = rememberWindowState(
        size = DpSize(PanelDimens.DEFAULT_WINDOW_WIDTH, PanelDimens.DEFAULT_WINDOW_HEIGHT),
    )

    Window(
        // Routed through the editor so unsaved work gets the same save/discard/cancel question that
        // opening another project does, instead of vanishing with the window.
        onCloseRequest = closeController::requestClose,
        title = "Rule Engine Editor",
        icon = painterResource(Res.drawable.app),
        state = windowState,
        // Preview rather than `onKeyEvent`: the DSL and YAML editors install their own key handlers,
        // and a focused text field would otherwise see the chord first.
        onPreviewKeyEvent = saveController::handleKey,
        // After the content: a focused text field keeps Alt+arrow for moving by word.
        onKeyEvent = historyController::handleKey,
    ) {
        LaunchedEffect(Unit) {
            // Height is left free: the prototype only has `#app { min-width }`.
            // AWT counts the frame, so add its side insets to keep the content itself at the minimum.
            val frame = window.insets.left + window.insets.right
            window.minimumSize = Dimension(ShellDimens.MIN_WINDOW_WIDTH.value.toInt() + frame, 0)
        }
        AppTheme {
            Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                RuleEditor(
                    closeController = closeController,
                    saveController = saveController,
                    historyController = historyController,
                    launchWindowWidth = windowState.size.width,
                )
            }
        }
    }
}
