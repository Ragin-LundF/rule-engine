package ui.diagrams.render.flow

import androidx.compose.ui.graphics.Color

/** What a [FlowNodeCard] says besides its title. */
internal class FlowNodeText(
    val eyebrow: String? = null,
    val notes: List<Pair<String, Color>> = emptyList(),
    val tags: List<String> = emptyList(),
)
