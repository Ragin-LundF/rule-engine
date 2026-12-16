package ui.workbench.diagram

import androidx.compose.ui.graphics.layer.GraphicsLayer
import kotlinx.coroutines.CancellationException
import ui.editor.rules.RuleEditorState
import ui.editor.rules.model.StatusKind
import ui.saveDiagramAsPng

internal suspend fun exportDiagramPng(state: RuleEditorState, diagramGraphicsLayer: GraphicsLayer) {
    runCatching {
        val bitmap = diagramGraphicsLayer.toImageBitmap()
        val written = saveDiagramAsPng(bitmap = bitmap)
        if (written == null) {
            state.setStatus(msg = "Export cancelled", kind = StatusKind.IDLE)
        } else {
            state.setStatus(msg = "Diagram exported as PNG to $written", kind = StatusKind.SUCCESS)
        }
    }.onFailure { cause ->
        if (cause is CancellationException) throw cause
        state.setStatus(msg = "Export failed: ${cause.message}", kind = StatusKind.ERROR)
    }
}
