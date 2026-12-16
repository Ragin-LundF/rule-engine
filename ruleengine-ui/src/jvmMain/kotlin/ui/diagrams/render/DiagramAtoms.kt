package ui.diagrams.render

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import ui.components.style.focusRing
import ui.components.text.SeparatorWrappedText
import ui.diagrams.BorderCondition
import ui.diagrams.DiagramBg
import ui.diagrams.NodeBgCondition
import ui.diagrams.TextDesc
import ui.theme.WorkbenchType
import ui.theme.dimens.ControlDimens
import ui.theme.dimens.DiagramDimens

/**
 * Small pieces shared by the diagram views. Grouped in one file the way [Nodes] groups the node
 * composables, so the views stay about layout rather than about restating the same border-and-pad
 * recipe.
 */

/** A short label above a section: uppercase, tracked out, muted. */
@Composable
internal fun DiagramEyebrow(text: String, color: Color = TextDesc, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = WorkbenchType.cap,
        color = color,
    )
}

/** A bordered pill, used for file names, schema references and outcome values. */
@Composable
internal fun DiagramChip(
    text: String,
    textColor: Color = TextDesc,
    borderColor: Color = BorderCondition,
    background: Color = NodeBgCondition,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(shape = RoundedCornerShape(size = ControlDimens.TAG_RADIUS))
            .background(color = background)
            .border(
                width = ControlDimens.BORDER,
                color = borderColor,
                shape = RoundedCornerShape(size = ControlDimens.TAG_RADIUS),
            )
            .padding(horizontal = ControlDimens.TAG_PADDING_H, vertical = ControlDimens.TAG_PADDING_V),
    ) {
        Text(
            text = text,
            style = WorkbenchType.num,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Rendered DSL of a condition, wrapped between tokens so every character stays on screen. */
@Composable
internal fun DiagramConditionLine(
    text: String,
    color: Color = TextDesc,
    modifier: Modifier = Modifier,
) {
    SeparatorWrappedText(
        text = text,
        modifier = modifier,
        style = WorkbenchType.leaf,
        color = color,
    )
}

/**
 * A monospace identifier: a rule id, a field path, an action name. One elided line, or with [wrap] wrapped
 * between tokens, for paths that must stay readable in full.
 */
@Suppress("LongParameterList")
@Composable
internal fun DiagramIdentifier(
    text: String,
    color: Color,
    fontSize: Int = 12,
    weight: FontWeight = FontWeight.Medium,
    modifier: Modifier = Modifier,
    wrap: Boolean = false,
) {
    val style = TextStyle(
        fontSize = fontSize.sp,
        fontWeight = weight,
        color = color,
        fontFamily = FontFamily.Monospace,
    )
    if (wrap) {
        SeparatorWrappedText(text = text, style = style, modifier = modifier)
        return
    }
    Text(
        text = text,
        modifier = modifier,
        style = style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** An explanatory aside: the notes that keep a view from implying more than the engine does. */
@Composable
internal fun DiagramNote(text: String, color: Color = TextDesc, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = WorkbenchType.small,
        color = color,
    )
}

/**
 * The scrolling dark canvas a diagram sits on.
 *
 * Shared so a diagram embedded outside Diagram mode — the schema and action usage panels — gets the
 * same ground and the same scrolling as the one in the editor, instead of inheriting the surrounding
 * form's background and being clipped.
 *
 * Vertical scrolling only, deliberately. A horizontal scroll leaves children with an unbounded width
 * constraint, under which `Modifier.weight` resolves to zero — the field flow's three columns
 * collapsed to one character per line. Views keep themselves inside the viewport instead, by
 * eliding long labels.
 */
@Composable
internal fun DiagramSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(color = DiagramBg)
            .verticalScroll(state = rememberScrollState()),
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(all = DiagramDimens.STAGE_PADDING)) {
            content()
        }
    }
}

/**
 * Names a diagram node for a screen reader and, with [onClick], makes it a button with the house focus ring.
 * Without it the node is read as one piece of text and cannot take focus.
 */
@Composable
internal fun Modifier.diagramLink(shape: Shape, description: String, onClick: (() -> Unit)?): Modifier {
    val named = semantics(mergeDescendants = true) { contentDescription = description }
    if (onClick == null) {
        return named
    }
    return named.focusRing(shape = shape).clickable(role = Role.Button, onClick = onClick)
}
