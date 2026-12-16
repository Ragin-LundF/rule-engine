package ui.diagrams.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import ui.theme.dimens.DiagramDimens
import kotlin.math.roundToInt

/** The on-screen zoom of the diagram stage: [DiagramDimens.ZOOM_MIN]..[DiagramDimens.ZOOM_MAX] in steps of 10 %. */
class DiagramZoomState {
    var zoom: Float by mutableFloatStateOf(value = 1f)
        private set

    val percentLabel: String get() = "${(zoom * PERCENT).roundToInt()}%"
    val canZoomIn: Boolean get() = zoom < DiagramDimens.ZOOM_MAX
    val canZoomOut: Boolean get() = zoom > DiagramDimens.ZOOM_MIN

    fun zoomIn() {
        change(delta = DiagramDimens.ZOOM_STEP)
    }

    fun zoomOut() {
        change(delta = -DiagramDimens.ZOOM_STEP)
    }

    fun reset() {
        zoom = 1f
    }

    private fun change(delta: Float) {
        val clamped = (zoom + delta).coerceIn(
            minimumValue = DiagramDimens.ZOOM_MIN,
            maximumValue = DiagramDimens.ZOOM_MAX,
        )
        // Whole percent, so repeated steps never drift away from the clamp bounds.
        zoom = (clamped * PERCENT).roundToInt() / PERCENT
    }

    private companion object {
        const val PERCENT = 100f
    }
}
