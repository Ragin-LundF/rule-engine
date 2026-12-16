package ui.diagrams

import androidx.compose.ui.graphics.Color
import ui.diagrams.model.DiagramPalette
import ui.theme.DarkPalette

// The diagram-only CSS variables of `.graphCanvas` in workbench.css; everything else is read from [DarkPalette].
private val blueBg = Color(0xFF202F49)
private val frame = Color(0xFF405B84)
private val blue = Color(0xFF88BDFF)
private val wire = Color(0xFF8391AA)

/** Dark diagram colours. NOT has no box of its own in the prototype, so it takes the amber tag tone. */
internal val DarkDiagramPalette = DiagramPalette(
    diagramBg = DarkPalette.bg,
    nodeBgRule = blueBg,
    nodeBgAnd = blueBg,
    nodeBgOr = DarkPalette.goodWash,
    nodeBgNot = DarkPalette.warnWash,
    nodeBgCondition = DarkPalette.bgSurface,
    nodeBgActions = DarkPalette.bgSurface,
    borderRule = frame,
    borderAnd = frame,
    borderOr = DarkPalette.accentGreen.copy(alpha = 0.38f),
    borderNot = DarkPalette.accentOrange,
    borderCondition = DarkPalette.borderColor,
    borderActions = DarkPalette.borderColor,
    lineColor = wire,
    labelRule = blue,
    labelAnd = blue,
    labelOr = DarkPalette.accentGreen,
    labelNot = DarkPalette.accentOrange,
    labelActions = DarkPalette.accentPurple,
    labelField = blue,
    labelOp = DarkPalette.accentOrange,
    operatorBg = DarkPalette.warnWash,
    labelValue = DarkPalette.accentGreen,
    labelActionName = DarkPalette.accentPurple,
    labelArg = DarkPalette.textPrimary,
    textDesc = DarkPalette.textSecondary,
)
