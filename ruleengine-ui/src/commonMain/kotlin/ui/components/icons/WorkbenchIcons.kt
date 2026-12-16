package ui.components.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import ui.theme.dimens.ControlDimens

/**
 * The prototype's line icons (`paths` + `I()` in `workbench.js`): one stroked path in a 24-unit viewport.
 * The stroke is plain black only so the vector has a paint; [WorkbenchIcon] tints it with a theme colour.
 * Each [ImageVector.name] is the prototype's key.
 */
object WorkbenchIcons {
    val Rules = workbenchIcon(
        name = "rules",
        pathData = "M5 4v16M5 7h8v4h6M5 17h14 M3 3h4v4H3z M17 9h4v4h-4z M17 15h4v4h-4z",
    )
    val Schema = workbenchIcon(name = "Schema", pathData = "M3 4h18v16H3z M3 10h18 M9 10v10 M3 15h18")
    val Actions = workbenchIcon(name = "Actions", pathData = "M14 2 4 14h7l-1 8 10-13h-7z")
    val Manifest = workbenchIcon(name = "Manifest", pathData = "M4 4h6l2 3h8v13H4z M8 12h8 M8 16h6")
    val Samples = workbenchIcon(name = "Samples", pathData = "M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z")
    val Settings = workbenchIcon(name = "Settings", pathData = "M4 7h6m4 0h6M4 17h10m4 0h2M10 4h4v6h-4zM14 14h4v6h-4z")
    val Back = workbenchIcon(name = "back", pathData = "M14 5l-7 7 7 7")
    val Next = workbenchIcon(name = "next", pathData = "M10 5l7 7-7 7")
    val Down = workbenchIcon(name = "down", pathData = "M6 9l6 6 6-6")
    val Save = workbenchIcon(name = "save", pathData = "M4 3h13l4 4v14H4z M8 3v6h8V3M8 21v-8h9v8")
    val Panel = workbenchIcon(name = "panel", pathData = "M3 4h18v16H3z M15 4v16")
    val Moon = workbenchIcon(name = "moon", pathData = "M20 15A9 9 0 0 1 9 3a9 9 0 1 0 11 12z")
    val Play = workbenchIcon(name = "play", pathData = "M6 3l14 9-14 9z")
    val Check = workbenchIcon(name = "check", pathData = "M4 12l5 5L20 6")
    val Close = workbenchIcon(name = "close", pathData = "M6 6l12 12M6 18 18 6")
    val Edit = workbenchIcon(name = "edit", pathData = "M4 20l5-1L21 7l-4-4L5 15z M14 6l4 4")
    val File = workbenchIcon(name = "file", pathData = "M5 3h9l5 5v13H5z M14 3v5h5 M9 13h6 M9 17h6")
    val Plus = workbenchIcon(name = "plus", pathData = "M5 12h14M12 5v14")
    val Code = workbenchIcon(name = "code", pathData = "M7 6l-6 6 6 6M17 6l6 6-6 6M14 3l-4 18")

    private const val VIEWPORT = 24f

    private fun workbenchIcon(name: String, pathData: String): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = ControlDimens.ICON,
            defaultHeight = ControlDimens.ICON,
            viewportWidth = VIEWPORT,
            viewportHeight = VIEWPORT,
        ).addPath(
            pathData = addPathNodes(pathStr = pathData),
            fill = null,
            stroke = SolidColor(value = Color.Black),
            strokeLineWidth = ControlDimens.ICON_STROKE,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
    }
}
