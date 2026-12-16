package ui.diagrams

import androidx.compose.ui.graphics.Color
import ui.diagrams.model.DiagramPalette
import ui.theme.LightPalette

// The diagram-only CSS variables of `.graphCanvas` in workbench.css; everything else is read from [LightPalette].
private val blueBg = Color(0xFFE9F1FF)
private val frame = Color(0xFFA3BDE5)
private val blue = Color(0xFF285AA5)
private val wire = Color(0xFF8E9BB3)

/** Light diagram colours. NOT has no box of its own in the prototype, so it takes the amber tag tone. */
internal val LightDiagramPalette = DiagramPalette(
    diagramBg = LightPalette.bg,
    nodeBgRule = blueBg,
    nodeBgAnd = blueBg,
    nodeBgOr = LightPalette.goodWash,
    nodeBgNot = LightPalette.warnWash,
    nodeBgCondition = LightPalette.bgSurface,
    nodeBgActions = LightPalette.bgSurface,
    borderRule = frame,
    borderAnd = frame,
    borderOr = LightPalette.accentGreen.copy(alpha = 0.38f),
    borderNot = LightPalette.accentOrange,
    borderCondition = LightPalette.borderColor,
    borderActions = LightPalette.borderColor,
    lineColor = wire,
    labelRule = blue,
    labelAnd = blue,
    labelOr = LightPalette.accentGreen,
    labelNot = LightPalette.accentOrange,
    labelActions = LightPalette.accentPurple,
    labelField = blue,
    labelOp = LightPalette.accentOrange,
    operatorBg = LightPalette.warnWash,
    labelValue = LightPalette.accentGreen,
    labelActionName = LightPalette.accentPurple,
    labelArg = LightPalette.textPrimary,
    textDesc = LightPalette.textSecondary,
)
